package app.securify.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.IpPrefix
import android.net.LocalSocket
import android.net.Network
import android.net.LocalSocketAddress
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import java.net.InetAddress
import app.securify.BuildConfig
import app.securify.R
import app.securify.core.AppMode
import app.securify.core.Geo
import app.securify.core.Prefs
import app.securify.core.Store
import app.securify.core.TUN_MTU
import app.securify.core.Traffic
import app.securify.core.VpnState
import app.securify.core.buildConfig
import app.securify.ui.MainActivity
import app.securify.ui.bytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import org.json.JSONObject
import java.io.File
import java.util.Locale

class SecurifyVpn : VpnService() {
    companion object {
        val state = MutableStateFlow<VpnState>(VpnState.Off)
        val traffic = MutableStateFlow(Traffic())

        val exit = MutableStateFlow<String?>(null)

        /** False when the periodic check through the running core fails. */
        val online = MutableStateFlow(true)

        private const val ACTION_START = "start"
        private const val ACTION_STOP = "stop"
        private const val NOTIF_ID = 1
        private const val CHANNEL = "vpn_live"
        private const val LEGACY_CHANNEL = "vpn"
        private const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"

        private val LAN_BYPASS_CIDRS = listOf(
            "10.0.0.0" to 8,
            "127.0.0.0" to 8,
            "169.254.0.0" to 16,
            "172.16.0.0" to 12,
            "192.168.0.0" to 16,
            "224.0.0.0" to 4,
            "255.255.255.255" to 32,
            "::1" to 128,
            "fc00::" to 7,
            "fe80::" to 10,
            "ff00::" to 8,
        )

        val isActive get() = state.value.let { it is VpnState.On || it is VpnState.Connecting }

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, SecurifyVpn::class.java).setAction(ACTION_START))
        }

        fun stop(ctx: Context) {
            if (isActive) ctx.startService(Intent(ctx, SecurifyVpn::class.java).setAction(ACTION_STOP))
        }

        fun restartIfOn(ctx: Context) {
            if (isActive) start(ctx)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var session: Job? = null
    private var tun: ParcelFileDescriptor? = null
    private var core: CoreController? = null
    private var lastAutoRestart = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> scope.launch { session?.cancelAndJoin(); teardown(); finish(VpnState.Off) }
            else -> {
                foreground(getString(R.string.status_connecting))
                val prev = session
                session = scope.launch { prev?.cancelAndJoin(); run() }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun run() {
        state.value = VpnState.Connecting
        exit.value = null
        var newTun: ParcelFileDescriptor? = null
        var newCore: CoreController? = null
        try {
            val st = Store.state.value
            val server = st.selected ?: error(getString(R.string.error_no_server))
            check(!server.needsPin) { getString(R.string.error_insecure) }
            val sock = File(filesDir, "ipcheck-${System.currentTimeMillis()}.sock")
            val config = buildConfig(server, st.prefs, sock.path, Store.pings.value)
            Geo.ensure(filesDir, BuildConfig.VERSION_CODE.toString()) { assets.open(it) }
            val b = Builder()
                .setSession(server.name)
                .setMtu(TUN_MTU)
                .addAddress("172.19.0.1", 30)
                .addAddress("fdfe:dcba:9876::1", 126)
                .addRoute("0.0.0.0", 0)
                .addRoute("::", 0)
                .addDnsServer("1.1.1.1")
                .addDnsServer("8.8.8.8")
                .setConfigureIntent(openApp())
            if (Build.VERSION.SDK_INT >= 29) b.setMetered(false)
            if (st.prefs.lanBypass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                LAN_BYPASS_CIDRS.forEach { (addr, prefix) ->
                    runCatching { b.excludeRoute(IpPrefix(InetAddress.getByName(addr), prefix)) }
                }
            }
            // our own traffic (Xray's outbound sockets, pings, subscription fetches) must bypass the tunnel or it loops
            val apps = st.prefs.apps - packageName
            when {
                st.prefs.appMode == AppMode.ONLY && apps.isNotEmpty() ->
                    apps.forEach { runCatching { b.addAllowedApplication(it) } }
                st.prefs.appMode == AppMode.BYPASS -> (apps + packageName).forEach { runCatching { b.addDisallowedApplication(it) } }
                else -> b.addDisallowedApplication(packageName)
            }
            // a second establish() takes over from the old interface without a gap, so switching servers never leaks
            val fd = b.establish() ?: error(getString(R.string.error_vpn_permission))
            newTun = fd
            val c = Libv2ray.newCoreController(object : CoreCallbackHandler {
                override fun startup() = 0L
                override fun shutdown() = 0L
                override fun onEmitStatus(p0: Long, p1: String?) = 0L
            })
            newCore = c
            c.startLoop(config, fd.fd)
            teardown()
            core = c
            tun = fd
            filesDir.listFiles { f -> f.name.startsWith("ipcheck") && !f.name.startsWith(sock.name) }?.forEach { it.delete() }
            val sub = st.subs.firstOrNull { s -> s.auto?.key == server.key || s.servers.any { it.key == server.key } }
            val subName = sub?.title?.ifEmpty { getString(R.string.manual_group) }.orEmpty()
            val since = System.currentTimeMillis()
            state.value = VpnState.On(server.name, since)
            startForegroundCompat(connectedNotification(server.name, subName, since, Traffic(), st.prefs))
            coroutineScope {
                launch { exit.value = lookupExit(sock) ?: getString(R.string.exit_unknown) }
                launch { watchLink(c, st.prefs.pingUrl) }
                launch { watchNetwork() }
                launch {
                    Store.state.map { listOf(it.prefs.notifServer, it.prefs.notifSub, it.prefs.notifSpeed, it.prefs.notifTraffic, it.prefs.notifTime) }
                        .distinctUntilChanged()
                        .collect {
                            if (state.value is VpnState.On) {
                                notifyConnected(server.name, subName, since, traffic.value, Store.state.value.prefs)
                            }
                        }
                }
                pollTraffic(c, server.name, subName, since)
            }
        } catch (e: Exception) {
            if (core !== newCore) {
                runCatching { newCore?.stopLoop() }
                runCatching { newTun?.close() }
            }
            if (e is kotlinx.coroutines.CancellationException) throw e
            e.printStackTrace()
            teardown()
            finish(VpnState.Failed(e.message ?: e.toString()))
        }
    }

    /** JNI and socket calls can't be cancelled, so they run outside the session and a stop doesn't wait for them. */
    private suspend fun <T> detached(block: () -> T): T = scope.async { block() }.await()

    /** Every minute, and right after the device wakes, checks the link and reconnects once with a fresh core if it died. */
    private suspend fun watchLink(c: CoreController, url: String) {
        var last = SystemClock.elapsedRealtime()
        // after a reconnect for a dead link, look again soon instead of in a minute
        var checked = if (online.value) last else last - 60_000
        while (true) {
            delay(10_000)
            val now = SystemClock.elapsedRealtime()
            // the delay doesn't count deep sleep, elapsedRealtime does: a big jump means we just woke up
            val woke = now - last > 30_000
            last = now
            if (!woke && now - checked < 60_000) continue
            checked = now
            val ok = detached { runCatching { c.measureDelay(url) >= 0 }.getOrDefault(false) }
            val was = online.value
            online.value = ok
            // one reconnect per outage: if a fresh core can't reach the server either, retrying in a loop won't help
            if (!ok && was) autoRestart()
        }
    }

    /** Connections pooled on the old network are dead after Wi-Fi/mobile switches, so a new default network means a restart. */
    private suspend fun watchNetwork() {
        val cm = getSystemService(ConnectivityManager::class.java)
        val changes = Channel<Unit>(Channel.CONFLATED)
        val cb = object : ConnectivityManager.NetworkCallback() {
            var current: Network? = null
            override fun onAvailable(network: Network) {
                // the first call reports the network we're already on; activeNetwork can't be the baseline, it is null while the app is restricted
                if (current != null && network != current) changes.trySend(Unit)
                current = network
            }
        }
        cm.registerDefaultNetworkCallback(cb)
        try {
            for (c in changes) autoRestart()
        } finally {
            cm.unregisterNetworkCallback(cb)
        }
    }

    /** At most one automatic reconnect a minute, so no trigger can put the tunnel into a reconnect loop. */
    private fun autoRestart() {
        val now = SystemClock.elapsedRealtime()
        if (lastAutoRestart != 0L && now - lastAutoRestart < 60_000) return
        lastAutoRestart = now
        start(this)
    }

    private suspend fun pollTraffic(c: CoreController, serverName: String, subName: String, since: Long) {
        var t = Traffic()
        traffic.value = t
        while (true) {
            delay(1000)
            var up = 0L
            var down = 0L
            c.queryAllOutboundTrafficStats().split(';').forEach { row ->
                val p = row.split(',')
                if (p.size == 3 && p[0] != "direct" && p[0] != "block") {
                    val v = p[2].toLongOrNull() ?: 0
                    if (p[1] == "uplink") up += v else down += v
                }
            }
            t = Traffic(up, down, t.upTotal + up, t.downTotal + down)
            traffic.value = t
            val p = Store.state.value.prefs
            if (p.notifSpeed || p.notifTraffic) notifyConnected(serverName, subName, since, t, p)
        }
    }

    private suspend fun lookupExit(sock: File): String? {
        val lang = if (Locale.getDefault().language == "ru") "ru" else "en"
        repeat(3) { attempt ->
            if (attempt > 0) delay(1500)
            detached { runCatching { queryExit(sock, lang) }.getOrNull() }?.let { return it }
        }
        return null
    }

    private fun queryExit(sock: File, lang: String): String? = LocalSocket().use { s ->
        s.connect(LocalSocketAddress(sock.path, LocalSocketAddress.Namespace.FILESYSTEM))
        s.soTimeout = 10_000
        s.outputStream.write(
            ("GET http://ip-api.com/json/?fields=status,country,countryCode,query&lang=$lang HTTP/1.0\r\n" +
                "Host: ip-api.com\r\n\r\n").toByteArray(),
        )
        val resp = s.inputStream.readBytes().decodeToString().substringAfter("\r\n\r\n")
        val j = runCatching { JSONObject(resp) }.getOrNull() ?: return null
        if (j.optString("status") != "success") return null
        listOf(flag(j.optString("countryCode")) + " " + j.optString("country"), j.getString("query"))
            .map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" · ")
    }

    private fun flag(code: String) =
        if (code.length == 2 && code.all { it in 'A'..'Z' }) code.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("") else ""

    private fun teardown() {
        runCatching { core?.stopLoop() }
        core = null
        runCatching { tun?.close() }
        tun = null
    }

    private fun finish(s: VpnState) {
        state.value = s
        traffic.value = Traffic()
        exit.value = null
        online.value = true
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        scope.launch { session?.cancelAndJoin(); teardown(); finish(VpnState.Off) }
    }

    override fun onDestroy() {
        scope.cancel()
        teardown()
        if (isActive) state.value = VpnState.Off
        super.onDestroy()
    }

    private fun openApp() = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun ensureChannel(): NotificationManager {
        val nm = getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(LEGACY_CHANNEL)
        // DEFAULT importance with sound/vibration disabled lets Android 16 Live Updates and
        // OxygenOS/ColorOS Live Alerts surface the pill without buzzing on connect.
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        return nm
    }

    private fun baseBuilder(title: String, text: String): Notification.Builder {
        val stop = PendingIntent.getService(
            this, 1, Intent(this, SecurifyVpn::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val nb = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openApp())
            .addAction(Notification.Action.Builder(null, getString(R.string.action_disconnect), stop).build())
        if (Build.VERSION.SDK_INT >= 36) {
            nb.addExtras(Bundle().apply { putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true) })
        }
        return nb
    }

    private fun connectedNotification(serverName: String, subName: String, since: Long, t: Traffic, p: Prefs): Notification {
        val title = if (p.notifServer) serverName else getString(R.string.app_name)
        val speed = if (p.notifSpeed) "↑ ${getString(R.string.speed, bytes(t.up))}  ↓ ${getString(R.string.speed, bytes(t.down))}" else null
        val used = if (p.notifTraffic) "${getString(R.string.traffic_used)} ↑ ${bytes(t.upTotal)}  ↓ ${bytes(t.downTotal)}" else null
        val lines = listOfNotNull(speed, used)
        val nb = baseBuilder(title, lines.firstOrNull() ?: getString(R.string.status_on))
        if (p.notifSub && subName.isNotEmpty()) nb.setSubText(subName)
        if (lines.size > 1) nb.setStyle(Notification.BigTextStyle().bigText(lines.joinToString("\n")))
        if (p.notifTime) {
            nb.setWhen(since).setShowWhen(true).setUsesChronometer(true)
        } else {
            nb.setShowWhen(false)
            if (Build.VERSION.SDK_INT >= 36) nb.setShortCriticalText(getString(R.string.notif_short_on))
        }
        return nb.build()
    }

    private fun notifyConnected(serverName: String, subName: String, since: Long, t: Traffic, p: Prefs) {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, connectedNotification(serverName, subName, since, t, p))
    }

    private fun startForegroundCompat(n: Notification) {
        ensureChannel()
        if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(NOTIF_ID, n)
    }

    private fun foreground(text: String) {
        val nb = baseBuilder(getString(R.string.app_name), text).setShowWhen(false)
        if (Build.VERSION.SDK_INT >= 36) nb.setShortCriticalText(getString(R.string.notif_short_connecting))
        startForegroundCompat(nb.build())
    }
}
