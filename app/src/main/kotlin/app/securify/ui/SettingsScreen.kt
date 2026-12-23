package app.securify.ui

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.Rule
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.securify.BuildConfig
import app.securify.R
import app.securify.core.AppMode
import app.securify.core.ColorStyle
import app.securify.core.Geo
import app.securify.core.GeoSource
import app.securify.core.PingMethod
import app.securify.core.PseudoDevice
import app.securify.core.Store
import app.securify.core.SubAgent
import app.securify.core.SubUpdateJob
import app.securify.core.ThemeMode
import app.securify.core.UpdateState
import app.securify.core.Updater
import app.securify.core.readBackupZip
import app.securify.core.writeBackupZip
import app.securify.vpn.SecurifyVpn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import libv2ray.Libv2ray
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    modifier: Modifier,
    onAppearance: () -> Unit,
    onApps: () -> Unit,
    onRules: () -> Unit,
    onLogs: () -> Unit,
) {
    val ctx = LocalContext.current
    val p = Store.state.collectAsState().value.prefs
    val scope = rememberCoroutineScope()
    var editUrl by rememberSaveable { mutableStateOf(false) }
    var editDns by rememberSaveable { mutableStateOf(false) }
    var editHwid by rememberSaveable { mutableStateOf(false) }
    var editDeviceId by rememberSaveable { mutableStateOf(false) }
    var editModel by rememberSaveable { mutableStateOf(false) }
    var editOs by rememberSaveable { mutableStateOf(false) }
    var notifExpanded by rememberSaveable { mutableStateOf(false) }
    var spoofExpanded by rememberSaveable { mutableStateOf(false) }
    var geoBusy by remember { mutableStateOf(false) }
    var backupBusy by remember { mutableStateOf(false) }
    val restart = { SecurifyVpn.restartIfOn(ctx) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null || backupBusy) return@rememberLauncherForActivityResult
        backupBusy = true
        scope.launch {
            runCatching {
                val snapshot = Store.state.value
                val wpBytes = WallpaperStore.readRawBytes(ctx, snapshot.prefs.wallpaperPath)
                withContext(Dispatchers.IO + NonCancellable) {
                    val out = ctx.contentResolver.openOutputStream(uri) ?: error("Unable to open destination file")
                    out.use { writeBackupZip(it, snapshot, wpBytes, appVersion = BuildConfig.VERSION_NAME) }
                }
            }.onSuccess {
                Toast.makeText(ctx, R.string.backup_export_ok, Toast.LENGTH_SHORT).show()
            }.onFailure {
                if (it !is CancellationException) {
                    Toast.makeText(ctx, ctx.getString(R.string.backup_export_failed, it.message ?: it.toString()), Toast.LENGTH_LONG).show()
                }
            }
            backupBusy = false
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || backupBusy) return@rememberLauncherForActivityResult
        backupBusy = true
        scope.launch {
            runCatching {
                val payload = withContext(Dispatchers.IO + NonCancellable) {
                    val input = ctx.contentResolver.openInputStream(uri) ?: error("Unable to read backup file")
                    input.use { readBackupZip(it) }
                }
                val oldWpPath = Store.state.value.prefs.wallpaperPath
                val restoredWpPath = if (payload.wallpaperBytes != null) {
                    WallpaperStore.importFromBytes(ctx, payload.wallpaperBytes!!, oldWpPath)
                } else {
                    WallpaperStore.clear(ctx, oldWpPath)
                    null
                }
                val finalState = payload.state.copy(
                    prefs = payload.state.prefs.copy(
                        wallpaperPath = restoredWpPath.orEmpty(),
                        wallpaperEnabled = payload.state.prefs.wallpaperEnabled && restoredWpPath != null,
                    ),
                )
                Store.update { finalState }
                Store.pings.value = emptyMap()
                SubUpdateJob.schedule(ctx, finalState.prefs.autoUpdate)
                restart()
                finalState.subs.size
            }.onSuccess { subCount ->
                Toast.makeText(ctx, ctx.getString(R.string.backup_import_ok, subCount), Toast.LENGTH_SHORT).show()
            }.onFailure {
                if (it !is CancellationException) {
                    Toast.makeText(ctx, ctx.getString(R.string.backup_import_failed, it.message ?: it.toString()), Toast.LENGTH_LONG).show()
                }
            }
            backupBusy = false
        }
    }
    fun updateGeo(src: GeoSource) {
        if (geoBusy) return
        geoBusy = true
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO + NonCancellable) {
                    Geo.update(ctx.filesDir, src, BuildConfig.VERSION_CODE.toString()) { ctx.assets.open(it) }
                    restart()
                }
            }.onFailure {
                if (it !is CancellationException) {
                    Toast.makeText(ctx, ctx.getString(R.string.geo_failed, it.message ?: it.toString()), Toast.LENGTH_LONG).show()
                }
            }
            geoBusy = false
        }
    }
    val xray = remember { runCatching { Libv2ray.checkVersionX() }.getOrDefault("") }
    val rules = listOf(p.proxyRules, p.directRules, p.blockRules).map(::ruleCount)
    val c = MaterialTheme.colorScheme

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = c.onBackground,
        contentWindowInsets = WindowInsets(0),
        topBar = { ScreenTopBar(stringResource(R.string.tab_settings)) },
    ) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            modifier = Modifier.padding(pad).centeredContent(),
        ) {
            // Hero Appearance & Custom Wallpaper Studio Card
            item {
                val themeLabel = stringResource(
                    when (p.themeMode) {
                        ThemeMode.SYSTEM -> R.string.theme_system
                        ThemeMode.LIGHT -> R.string.theme_light
                        ThemeMode.DARK -> R.string.theme_dark
                    },
                )
                val styleLabel = stringResource(
                    when (p.colorStyle) {
                        ColorStyle.TONAL_SPOT -> R.string.palette_tonal
                        ColorStyle.EXPRESSIVE -> R.string.palette_expressive
                        ColorStyle.VIBRANT -> R.string.palette_vibrant
                        ColorStyle.NEUTRAL -> R.string.palette_neutral
                    },
                )
                val summary = if (p.wallpaperEnabled && p.wallpaperPath.isNotBlank()) {
                    stringResource(
                        R.string.appearance_summary_wallpaper,
                        themeLabel,
                        p.containerBlur.roundToInt(),
                        (p.containerAlpha * 100f).roundToInt(),
                    )
                } else {
                    stringResource(R.string.appearance_summary_colors, themeLabel, styleLabel)
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .glassSurface(RoundedCornerShape(28.dp), c.primaryContainer, alphaMultiplier = 1.06f)
                        .clickable(onClick = onAppearance)
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(MaterialShapes.Cookie12Sided.toShape())
                            .background(c.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (p.wallpaperEnabled && p.wallpaperPath.isNotBlank()) Icons.Rounded.Wallpaper else Icons.Rounded.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                            tint = c.onPrimary,
                        )
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                        Text(
                            stringResource(R.string.appearance_studio_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = c.onPrimaryContainer,
                        )
                        Text(
                            summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onPrimaryContainer.copy(alpha = 0.82f),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = c.onPrimaryContainer,
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.sec_routing)) }
            item {
                SegmentedGroup {
                    ExpressiveDropdownRow(
                        title = stringResource(R.string.routing),
                        summary = stringResource(R.string.routing_hint),
                        icon = Icons.AutoMirrored.Rounded.AltRoute,
                        items = listOf(stringResource(R.string.routing_all), stringResource(R.string.routing_ru)),
                        selectedIndex = if (p.ruDirect) 1 else 0,
                        onSelectedIndexChange = { i ->
                            Store.prefs { it.copy(ruDirect = i == 1) }
                            restart()
                        },
                        first = true,
                        last = false,
                    )
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.lan_bypass),
                        summary = stringResource(R.string.lan_bypass_hint),
                        icon = Icons.Rounded.Lan,
                        checked = p.lanBypass,
                        onCheckedChange = { v -> Store.prefs { it.copy(lanBypass = v) }; restart() },
                        first = false,
                        last = false,
                    )
                    ExpressiveActionRow(
                        title = stringResource(R.string.rules),
                        summary = if (rules.sum() == 0) stringResource(R.string.rules_none)
                        else stringResource(R.string.rules_summary, rules[0], rules[1], rules[2]),
                        icon = Icons.AutoMirrored.Rounded.Rule,
                        first = false,
                        last = false,
                        onClick = onRules,
                    )
                    ExpressiveDropdownRow(
                        title = stringResource(R.string.geo),
                        summary = if (p.geo == GeoSource.BUNDLED) stringResource(R.string.geo_bundled_hint)
                        else stringResource(R.string.geo_updated, DateUtils.getRelativeTimeSpanString(p.geoUpdated)),
                        icon = Icons.Rounded.Public,
                        items = listOf(stringResource(R.string.geo_bundled), "Loyalsoldier", "runetfreedom"),
                        selectedIndex = p.geo.ordinal,
                        onSelectedIndexChange = { i -> if (i != p.geo.ordinal) updateGeo(GeoSource.entries[i]) },
                        first = false,
                        last = false,
                    )
                    if (p.geo != GeoSource.BUNDLED) {
                        ExpressiveActionRow(
                            title = stringResource(R.string.refresh),
                            summary = stringResource(R.string.geo_updated, DateUtils.getRelativeTimeSpanString(p.geoUpdated)),
                            icon = Icons.Rounded.Refresh,
                            enabled = !geoBusy,
                            first = false,
                            last = false,
                            trailing = if (geoBusy) {
                                { LoadingIndicator(Modifier.size(24.dp)) }
                            } else null,
                            onClick = { updateGeo(p.geo) },
                        )
                    }
                    ExpressiveActionRow(
                        title = stringResource(R.string.apps),
                        summary = when (p.appMode) {
                            AppMode.OFF -> stringResource(R.string.apps_off)
                            AppMode.ONLY -> stringResource(R.string.apps_only_n, p.apps.size)
                            AppMode.BYPASS -> stringResource(R.string.apps_bypass_n, p.apps.size)
                        },
                        icon = Icons.Rounded.Apps,
                        first = false,
                        last = true,
                        onClick = onApps,
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.sec_network)) }
            item {
                SegmentedGroup {
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.fragment),
                        summary = stringResource(R.string.fragment_hint),
                        icon = Icons.Rounded.Security,
                        checked = p.fragment,
                        onCheckedChange = { v -> Store.prefs { it.copy(fragment = v) }; restart() },
                        first = true,
                        last = false,
                    )
                    ExpressiveActionRow(
                        title = stringResource(R.string.dns),
                        summary = p.dns.ifEmpty { stringResource(R.string.dns_default) },
                        icon = Icons.Rounded.Dns,
                        first = false,
                        last = false,
                        onClick = { editDns = true },
                    )
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.fakedns),
                        summary = stringResource(R.string.fakedns_hint),
                        icon = Icons.Rounded.AutoAwesome,
                        checked = p.fakeDns,
                        onCheckedChange = { v -> Store.prefs { it.copy(fakeDns = v) }; restart() },
                        first = false,
                        last = false,
                    )
                    ExpressiveActionRow(
                        title = stringResource(R.string.always_on),
                        summary = stringResource(R.string.always_on_hint),
                        icon = Icons.Rounded.VpnKey,
                        first = false,
                        last = true,
                        onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_VPN_SETTINGS)) } },
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.sec_notification)) }
            item {
                val activeNotifCount = listOf(p.notifServer, p.notifSub, p.notifSpeed, p.notifTraffic, p.notifTime).count { it }
                ExpressiveSubmenuSection(
                    title = stringResource(R.string.sec_notification),
                    summary = stringResource(R.string.notif_submenu_summary, activeNotifCount, 5),
                    icon = Icons.Rounded.NotificationsActive,
                    expanded = notifExpanded,
                    onToggle = { notifExpanded = !notifExpanded },
                ) {
                    val hasLive = Build.VERSION.SDK_INT >= 36
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.notif_server),
                        checked = p.notifServer,
                        onCheckedChange = { v -> Store.prefs { it.copy(notifServer = v) } },
                        first = false,
                        last = false,
                    )
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.notif_sub),
                        checked = p.notifSub,
                        onCheckedChange = { v -> Store.prefs { it.copy(notifSub = v) } },
                        first = false,
                        last = false,
                    )
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.notif_speed),
                        checked = p.notifSpeed,
                        onCheckedChange = { v -> Store.prefs { it.copy(notifSpeed = v) } },
                        first = false,
                        last = false,
                    )
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.notif_traffic),
                        checked = p.notifTraffic,
                        onCheckedChange = { v -> Store.prefs { it.copy(notifTraffic = v) } },
                        first = false,
                        last = false,
                    )
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.notif_time),
                        checked = p.notifTime,
                        onCheckedChange = { v -> Store.prefs { it.copy(notifTime = v) } },
                        first = false,
                        last = !hasLive,
                    )
                    if (hasLive) {
                        LiveUpdatesRow()
                    }
                }
            }

            item { SectionTitle(stringResource(R.string.sec_ping)) }
            item {
                val showUrl = p.ping == PingMethod.REAL
                SegmentedGroup {
                    ExpressiveDropdownRow(
                        title = stringResource(R.string.ping_method),
                        summary = stringResource(
                            when (p.ping) {
                                PingMethod.TCP -> R.string.ping_tcp_hint
                                PingMethod.ICMP -> R.string.ping_icmp_hint
                                PingMethod.REAL -> R.string.ping_real_hint
                            },
                        ),
                        icon = Icons.Rounded.Speed,
                        items = listOf("TCP", "ICMP", stringResource(R.string.ping_real)),
                        selectedIndex = p.ping.ordinal,
                        onSelectedIndexChange = { i ->
                            Store.prefs { it.copy(ping = PingMethod.entries[i]) }
                            Store.pings.value = emptyMap()
                        },
                        first = true,
                        last = !showUrl,
                    )
                    if (showUrl) {
                        ExpressiveActionRow(
                            title = stringResource(R.string.ping_url),
                            summary = p.pingUrl,
                            icon = Icons.Rounded.Link,
                            first = false,
                            last = true,
                            onClick = { editUrl = true },
                        )
                    }
                }
            }

            item { SectionTitle(stringResource(R.string.sec_subs)) }
            item {
                SegmentedGroup {
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.auto_update),
                        summary = stringResource(R.string.auto_update_hint),
                        icon = Icons.Rounded.Sync,
                        checked = p.autoUpdate,
                        onCheckedChange = { toggleAuto(ctx, it) },
                        first = true,
                        last = false,
                    )
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.hwid),
                        summary = stringResource(R.string.hwid_hint),
                        icon = Icons.Rounded.Fingerprint,
                        checked = p.hwid,
                        onCheckedChange = { v -> Store.prefs { it.copy(hwid = v) } },
                        first = false,
                        last = false,
                    )
                    ExpressiveDropdownRow(
                        title = stringResource(R.string.agent),
                        summary = stringResource(R.string.agent_hint),
                        icon = Icons.Rounded.Tune,
                        items = SubAgent.entries.map { it.label },
                        selectedIndex = p.agent.ordinal,
                        onSelectedIndexChange = { i -> Store.prefs { it.copy(agent = SubAgent.entries[i]) } },
                        first = false,
                        last = true,
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.sec_spoof)) }
            item {
                val spoofCount = listOf(p.customHwid, p.deviceId, p.deviceModel, p.osVersion).count { it.isNotBlank() }
                ExpressiveSubmenuSection(
                    title = stringResource(R.string.sec_spoof),
                    summary = if (spoofCount == 0) stringResource(R.string.spoof_submenu_default)
                    else stringResource(R.string.spoof_submenu_active, spoofCount),
                    icon = Icons.Rounded.PhoneAndroid,
                    expanded = spoofExpanded,
                    onToggle = { spoofExpanded = !spoofExpanded },
                ) {
                    ExpressiveActionRow(
                        title = stringResource(R.string.custom_hwid),
                        summary = p.customHwid.ifEmpty { stringResource(R.string.custom_hwid_hint) },
                        first = false,
                        last = false,
                        onClick = { editHwid = true },
                    )
                    ExpressiveActionRow(
                        title = stringResource(R.string.device_id),
                        summary = p.deviceId.ifEmpty { PseudoDevice.currentId },
                        first = false,
                        last = false,
                        onClick = { editDeviceId = true },
                    )
                    ExpressiveActionRow(
                        title = stringResource(R.string.device_model),
                        summary = p.deviceModel.ifEmpty { PseudoDevice.currentModel },
                        first = false,
                        last = false,
                        onClick = { editModel = true },
                    )
                    ExpressiveActionRow(
                        title = stringResource(R.string.os_version),
                        summary = p.osVersion.ifEmpty { PseudoDevice.currentOs },
                        first = false,
                        last = true,
                        onClick = { editOs = true },
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.sec_backup)) }
            item {
                SegmentedGroup {
                    ExpressiveActionRow(
                        title = stringResource(R.string.backup_export),
                        summary = stringResource(R.string.backup_export_hint),
                        icon = Icons.Rounded.Archive,
                        enabled = !backupBusy,
                        first = true,
                        last = false,
                        trailing = if (backupBusy) {
                            { LoadingIndicator(Modifier.size(22.dp)) }
                        } else null,
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                            exportLauncher.launch("securify-backup-$stamp.zip")
                        },
                    )
                    ExpressiveActionRow(
                        title = stringResource(R.string.backup_import),
                        summary = stringResource(R.string.backup_import_hint),
                        icon = Icons.Rounded.Unarchive,
                        enabled = !backupBusy,
                        first = false,
                        last = true,
                        onClick = {
                            importLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"))
                        },
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.sec_about)) }
            item {
                SegmentedGroup {
                    ExpressiveActionRow(
                        title = "Securify ${BuildConfig.VERSION_NAME}",
                        summary = xray,
                        icon = Icons.Rounded.Info,
                        showChevron = false,
                        first = true,
                        last = false,
                    )
                    UpdateItem()
                    ExpressiveActionRow(
                        title = stringResource(R.string.logs),
                        summary = stringResource(R.string.logs_hint),
                        icon = Icons.Rounded.Terminal,
                        first = false,
                        last = true,
                        onClick = onLogs,
                    )
                }
            }
        }
    }

    if (editDns) DnsDialog(p.dns, onDismiss = { editDns = false }) { v ->
        editDns = false
        if (v != p.dns) { Store.prefs { it.copy(dns = v) }; restart() }
    }

    if (editHwid) EditFieldDialog(
        title = R.string.custom_hwid, hint = R.string.custom_hwid_hint, value = p.customHwid,
        onDismiss = { editHwid = false },
        onSave = { v -> Store.prefs { it.copy(customHwid = v) }; editHwid = false },
    )
    if (editDeviceId) EditFieldDialog(
        title = R.string.device_id, hint = R.string.device_id_hint, value = p.deviceId,
        onDismiss = { editDeviceId = false },
        onSave = { v -> Store.prefs { it.copy(deviceId = v) }; editDeviceId = false },
    )
    if (editModel) EditFieldDialog(
        title = R.string.device_model, hint = R.string.device_model_hint, value = p.deviceModel,
        onDismiss = { editModel = false },
        onSave = { v -> Store.prefs { it.copy(deviceModel = v) }; editModel = false },
    )
    if (editOs) EditFieldDialog(
        title = R.string.os_version, hint = R.string.os_version_hint, value = p.osVersion,
        onDismiss = { editOs = false },
        onSave = { v -> Store.prefs { it.copy(osVersion = v) }; editOs = false },
    )

    if (editUrl) {
        var url by rememberSaveable { mutableStateOf(p.pingUrl) }
        AppDialog(title = stringResource(R.string.ping_url), onDismiss = { editUrl = false }) {
            ExpressiveTextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.ping_url),
                singleLine = true,
            )
            DialogButtons(
                confirm = stringResource(R.string.save),
                enabled = url.startsWith("http://") || url.startsWith("https://"),
                onConfirm = { Store.prefs { it.copy(pingUrl = url.trim()) }; editUrl = false },
                onDismiss = { editUrl = false },
            )
        }
    }
}

@Composable
private fun EditFieldDialog(title: Int, hint: Int, value: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(value) }
    AppDialog(title = stringResource(title), summary = stringResource(hint), onDismiss = onDismiss) {
        ExpressiveTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(title),
            singleLine = true,
        )
        DialogButtons(
            confirm = stringResource(R.string.save),
            onConfirm = { onSave(text.trim()) },
            onDismiss = onDismiss,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UpdateItem() {
    val ctx = LocalContext.current
    val u by Updater.state.collectAsState()
    ExpressiveActionRow(
        title = stringResource(R.string.update),
        summary = when (val s = u) {
            UpdateState.Idle -> stringResource(R.string.update_check)
            UpdateState.Checking -> stringResource(R.string.update_checking)
            UpdateState.Latest -> stringResource(R.string.update_latest)
            is UpdateState.Available -> stringResource(R.string.update_available, s.release.version)
            is UpdateState.Downloading -> stringResource(R.string.update_downloading, s.release.version, s.percent)
            is UpdateState.Failed -> stringResource(R.string.update_failed, s.message)
        },
        icon = Icons.Rounded.SystemUpdate,
        first = false,
        last = false,
        trailing = if (u is UpdateState.Checking) {
            { LoadingIndicator(Modifier.size(24.dp)) }
        } else null,
        bottom = (u as? UpdateState.Downloading)?.let { d ->
            {
                LinearWavyProgressIndicator(
                    progress = { (d.percent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        onClick = {
            when (val s = u) {
                is UpdateState.Available -> if (ctx.packageManager.canRequestPackageInstalls()) Updater.install(s.release)
                else {
                    Toast.makeText(ctx, R.string.update_allow, Toast.LENGTH_LONG).show()
                    runCatching {
                        ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
                    }
                }
                is UpdateState.Downloading, UpdateState.Checking -> {}
                else -> Updater.check()
            }
        },
    )
}

@Composable
private fun DnsDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var dns by rememberSaveable { mutableStateOf(current) }
    AppDialog(
        title = stringResource(R.string.dns),
        summary = stringResource(R.string.dns_hint),
        onDismiss = onDismiss,
    ) {
        ExpressiveTextField(
            value = dns,
            onValueChange = { dns = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.dns),
            singleLine = true,
        )
        DialogButtons(
            confirm = stringResource(R.string.save),
            enabled = dns.trim().none { it.isWhitespace() },
            onConfirm = { onSave(dns.trim()) },
            onDismiss = onDismiss,
        )
    }
}

private fun toggleAuto(ctx: android.content.Context, on: Boolean) {
    Store.prefs { it.copy(autoUpdate = on) }
    SubUpdateJob.schedule(ctx, on)
}

@Composable
private fun LiveUpdatesRow() {
    if (Build.VERSION.SDK_INT < 36) return
    val ctx = LocalContext.current
    val nm = remember(ctx) { ctx.getSystemService(NotificationManager::class.java) }
    var allowed by remember { mutableStateOf(nm.canPostPromotedNotifications()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, nm) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) allowed = nm.canPostPromotedNotifications()
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    ExpressiveActionRow(
        title = stringResource(R.string.live_updates),
        summary = stringResource(if (allowed) R.string.live_updates_on else R.string.live_updates_off),
        first = false,
        last = true,
        onClick = {
            val promo = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            val appNotif = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            runCatching { ctx.startActivity(promo) }.onFailure { runCatching { ctx.startActivity(appNotif) } }
        },
    )
}
