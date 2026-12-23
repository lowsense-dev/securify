package app.securify.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.util.concurrent.Executors

data class SubInfo(
    val upload: Long = 0,
    val download: Long = 0,
    val total: Long = 0,
    val expire: Long = 0,
    val intervalHours: Int = 0,
    val announce: String? = null,
    val supportUrl: String? = null,
    val webPageUrl: String? = null,
)

data class Sub(
    val id: String,
    val url: String,
    val name: String,
    val entries: List<String>,
    val info: SubInfo = SubInfo(),
    val updatedAt: Long = 0,
    /** Kept apart from [name], so a refresh can replace the panel's title without losing the operator's one. */
    val customName: String = "",
) {
    /** What the UI shows: the operator's name if set, otherwise the panel's or the link's. */
    val title: String get() = customName.ifBlank { name }

    /** Entering the panel's own title (or nothing) drops the custom name, so the panel keeps control of it. */
    fun renamed(input: String): Sub {
        val entered = input.trim()
        return copy(customName = if (entered == name) "" else entered)
    }

    val servers: List<Server> by lazy { entries.mapNotNull(::parseEntry) }

    /** Balances between the subscription's link servers; JSON configs can't be merged into one config. */
    val auto: Server? by lazy {
        servers.filter { it.config == null && !it.needsPin }.takeIf { it.size > 1 }?.let { g ->
            Server(AUTO_PREFIX + id, listOf(autoLabel, title).filter { it.isNotEmpty() }.joinToString(" · "),
                "auto", "", 0, "", "", JSONObject(), group = g)
        }
    }
}

const val AUTO_PREFIX = "auto:"

/** Set from resources at startup, the core has no Context. */
var autoLabel = "Auto"

enum class PingMethod { TCP, ICMP, REAL }
enum class SortMode { ORIGIN, NAME, PING }
enum class AppMode { OFF, ONLY, BYPASS }
enum class SubAgent(val label: String) { SECURIFY("Securify"), V2RAYNG("v2rayNG"), HAPP("Happ"), INCY("INCY") }
enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class ColorStyle { TONAL_SPOT, EXPRESSIVE, VIBRANT, NEUTRAL }
enum class NavBarStyle { FLOATING, DOCKED }
enum class NavBarLabels { ALWAYS, SELECTED, HIDDEN }
enum class NavBarLayout { VERTICAL, HORIZONTAL }

data class Prefs(
    val selected: String? = null,
    val ruDirect: Boolean = false,
    val lanBypass: Boolean = true,
    val appMode: AppMode = AppMode.OFF,
    val apps: Set<String> = emptySet(),
    val ping: PingMethod = PingMethod.TCP,
    val pingUrl: String = "https://www.gstatic.com/generate_204",
    val sort: SortMode = SortMode.ORIGIN,
    val hwid: Boolean = true,
    /** Replaces the generated HWID for every subscription when set. */
    val customHwid: String = "",
    /** Replaces the real device id the HWID is derived from; empty uses the system one. */
    val deviceId: String = "",
    /** Spoofed device model in the HWID headers; empty sends the real one. */
    val deviceModel: String = "",
    /** Spoofed OS version in the HWID headers; empty sends the real one. */
    val osVersion: String = "",
    val autoUpdate: Boolean = true,
    val fragment: Boolean = false,
    val proxyRules: String = "",
    val directRules: String = "",
    val blockRules: String = "",
    val dns: String = "",
    val fakeDns: Boolean = false,
    val agent: SubAgent = SubAgent.SECURIFY,
    val geo: GeoSource = GeoSource.BUNDLED,
    val geoUpdated: Long = 0,
    val notifServer: Boolean = true,
    val notifSub: Boolean = true,
    val notifSpeed: Boolean = true,
    val notifTraffic: Boolean = true,
    val notifTime: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorStyle: ColorStyle = ColorStyle.TONAL_SPOT,
    /** 0 means dynamic (wallpaper or system Monet, falling back to brand); non-zero is an explicit ARGB seed. */
    val accentSeed: Int = 0,
    val wallpaperDynamicColor: Boolean = true,
    val wallpaperEnabled: Boolean = false,
    val wallpaperPath: String = "",
    val wallpaperScale: Float = 1f,
    /** Normalized viewport fraction offset so positioning stays consistent across screen sizes. */
    val wallpaperOffsetX: Float = 0f,
    val wallpaperOffsetY: Float = 0f,
    /** Background blur radius in dp applied to the custom wallpaper itself. */
    val wallpaperBlur: Float = 0f,
    val wallpaperDim: Float = 0.25f,
    /** Frosted backdrop blur radius in dp for containers over wallpaper. */
    val containerBlur: Float = 18f,
    /** Container fill opacity (0.12..1.0) over wallpaper. */
    val containerAlpha: Float = 0.72f,
    val navBarStyle: NavBarStyle = NavBarStyle.FLOATING,
    val navBarLabels: NavBarLabels = NavBarLabels.ALWAYS,
    val navBarLayout: NavBarLayout = NavBarLayout.VERTICAL,
    val navBarIndicator: Boolean = true,
)

data class AppState(val subs: List<Sub> = emptyList(), val prefs: Prefs = Prefs()) {
    val servers get() = subs.flatMap { it.servers }

    val selected: Server? get() = prefs.selected.let { k ->
        if (k?.startsWith(AUTO_PREFIX) == true) subs.firstOrNull { AUTO_PREFIX + it.id == k }?.auto
        else servers.firstOrNull { it.key == k }
    } ?: servers.firstOrNull()
}

const val MANUAL_ID = "manual"

object Store {
    val state = MutableStateFlow(AppState())

    val pings = MutableStateFlow<Map<String, Long>>(emptyMap())

    private lateinit var file: File
    private val io = Executors.newSingleThreadExecutor()

    fun init(dir: File) {
        file = File(dir, "state.json")
        if (file.exists()) runCatching { state.value = decode(JSONObject(file.readText())) }
    }

    fun update(f: (AppState) -> AppState) {
        val s = state.updateAndGet(f)
        io.execute {
            val tmp = File(file.path + ".tmp")
            FileOutputStream(tmp).use { fos ->
                fos.write(encode(s).toString().toByteArray())
                fos.fd.sync()
            }
            Files.move(tmp.toPath(), file.toPath(), ATOMIC_MOVE)
        }
    }

    fun prefs(f: (Prefs) -> Prefs) = update { it.copy(prefs = f(it.prefs)) }

    fun putSub(sub: Sub) = update { s ->
        val i = s.subs.indexOfFirst { it.id == sub.id }
        s.copy(subs = if (i < 0) s.subs + sub else s.subs.toMutableList().also { it[i] = sub })
    }

    fun removeSub(id: String) = update { s -> s.copy(subs = s.subs.filter { it.id != id }) }

    fun removeManualEntry(key: String) = update { s ->
        val nextSubs = s.subs.mapNotNull { sub ->
            if (sub.id != MANUAL_ID) sub
            else {
                val remaining = sub.entries.filterNot { it == key }
                if (remaining.isEmpty()) null else sub.copy(entries = remaining, updatedAt = System.currentTimeMillis())
            }
        }
        val nextSelected = if (s.prefs.selected == key) null else s.prefs.selected
        s.copy(subs = nextSubs, prefs = s.prefs.copy(selected = nextSelected))
    }

    fun renameManualEntry(oldKey: String, newName: String): String? {
        val renamed = renameEntry(oldKey, newName)
        if (renamed == oldKey) return oldKey
        var found = false
        update { s ->
            val nextSubs = s.subs.map { sub ->
                if (sub.id != MANUAL_ID || oldKey !in sub.entries) sub
                else {
                    found = true
                    val nextEntries = sub.entries.map { if (it == oldKey) renamed else it }.distinct()
                    sub.copy(entries = nextEntries, updatedAt = System.currentTimeMillis())
                }
            }
            val nextSelected = if (s.prefs.selected == oldKey) renamed else s.prefs.selected
            s.copy(subs = nextSubs, prefs = s.prefs.copy(selected = nextSelected))
        }
        if (found) {
            pings.value[oldKey]?.let { p ->
                pings.value = pings.value - oldKey + (renamed to p)
            }
            return renamed
        }
        return null
    }

    fun reorderSubs(ids: List<String>) = update { s ->
        s.copy(subs = ids.mapNotNull { id -> s.subs.find { it.id == id } } + s.subs.filter { it.id !in ids })
    }
}

fun encode(s: AppState): JSONObject = JSONObject()
    .put("subs", JSONArray(s.subs.map { sub ->
        JSONObject().put("id", sub.id).put("url", sub.url).put("name", sub.name)
            .put("entries", JSONArray(sub.entries)).put("updatedAt", sub.updatedAt)
            .put("customName", sub.customName)
            .put("info", sub.info.let {
                JSONObject().put("upload", it.upload).put("download", it.download).put("total", it.total)
                    .put("expire", it.expire).put("interval", it.intervalHours).put("announce", it.announce)
                    .put("support", it.supportUrl).put("web", it.webPageUrl)
            })
    }))
    .put("prefs", s.prefs.let {
        JSONObject().put("selected", it.selected).put("ruDirect", it.ruDirect).put("lanBypass", it.lanBypass).put("appMode", it.appMode.name)
            .put("apps", JSONArray(it.apps.toList())).put("ping", it.ping.name).put("pingUrl", it.pingUrl)
            .put("sort", it.sort.name).put("hwid", it.hwid).put("autoUpdate", it.autoUpdate)
            .put("customHwid", it.customHwid).put("deviceId", it.deviceId)
            .put("deviceModel", it.deviceModel).put("osVersion", it.osVersion)
            .put("fragment", it.fragment).put("proxyRules", it.proxyRules).put("directRules", it.directRules)
            .put("blockRules", it.blockRules).put("dns", it.dns).put("fakeDns", it.fakeDns).put("agent", it.agent.name)
            .put("geo", it.geo.name).put("geoUpdated", it.geoUpdated)
            .put("notifServer", it.notifServer).put("notifSub", it.notifSub)
            .put("notifSpeed", it.notifSpeed).put("notifTraffic", it.notifTraffic)
            .put("notifTime", it.notifTime)
            .put("themeMode", it.themeMode.name).put("colorStyle", it.colorStyle.name)
            .put("accentSeed", it.accentSeed).put("wallpaperDynamicColor", it.wallpaperDynamicColor)
            .put("wallpaperEnabled", it.wallpaperEnabled).put("wallpaperPath", it.wallpaperPath)
            .put("wallpaperScale", it.wallpaperScale.toDouble())
            .put("wallpaperOffsetX", it.wallpaperOffsetX.toDouble())
            .put("wallpaperOffsetY", it.wallpaperOffsetY.toDouble())
            .put("wallpaperBlur", it.wallpaperBlur.toDouble())
            .put("wallpaperDim", it.wallpaperDim.toDouble())
            .put("containerBlur", it.containerBlur.toDouble())
            .put("containerAlpha", it.containerAlpha.toDouble())
            .put("navBarStyle", it.navBarStyle.name)
            .put("navBarLabels", it.navBarLabels.name)
            .put("navBarLayout", it.navBarLayout.name)
            .put("navBarIndicator", it.navBarIndicator)
    })

fun decode(j: JSONObject): AppState {
    fun JSONObject.str(k: String) = if (isNull(k)) null else optString(k)
    fun JSONArray.strings() = (0 until length()).map { getString(it) }
    val subs = j.optJSONArray("subs")?.let { a ->
        (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            val i = o.optJSONObject("info") ?: JSONObject()
            Sub(
                o.getString("id"), o.getString("url"), o.getString("name"), o.getJSONArray("entries").strings(),
                SubInfo(
                    i.optLong("upload"), i.optLong("download"), i.optLong("total"), i.optLong("expire"),
                    i.optInt("interval"), i.str("announce"), i.str("support"), i.str("web"),
                ),
                o.optLong("updatedAt"),
                o.optString("customName", ""),
            )
        }
    }.orEmpty()
    val p = j.optJSONObject("prefs") ?: JSONObject()
    val d = Prefs()
    val prefs = Prefs(
        selected = p.str("selected"),
        ruDirect = p.optBoolean("ruDirect", d.ruDirect),
        lanBypass = p.optBoolean("lanBypass", d.lanBypass),
        appMode = runCatching { AppMode.valueOf(p.getString("appMode")) }.getOrDefault(d.appMode),
        apps = p.optJSONArray("apps")?.strings()?.toSet() ?: d.apps,
        ping = runCatching { PingMethod.valueOf(p.getString("ping")) }.getOrDefault(d.ping),
        pingUrl = p.optString("pingUrl", d.pingUrl),
        sort = runCatching { SortMode.valueOf(p.getString("sort")) }.getOrDefault(d.sort),
        hwid = p.optBoolean("hwid", d.hwid),
        customHwid = p.optString("customHwid", d.customHwid),
        deviceId = p.optString("deviceId", d.deviceId),
        deviceModel = p.optString("deviceModel", d.deviceModel),
        osVersion = p.optString("osVersion", d.osVersion),
        autoUpdate = p.optBoolean("autoUpdate", d.autoUpdate),
        fragment = p.optBoolean("fragment", d.fragment),
        proxyRules = p.optString("proxyRules", d.proxyRules),
        directRules = p.optString("directRules", d.directRules),
        blockRules = p.optString("blockRules", d.blockRules),
        dns = p.optString("dns", d.dns),
        fakeDns = p.optBoolean("fakeDns", d.fakeDns),
        agent = runCatching { SubAgent.valueOf(p.getString("agent")) }.getOrDefault(d.agent),
        geo = runCatching { GeoSource.valueOf(p.getString("geo")) }.getOrDefault(d.geo),
        geoUpdated = p.optLong("geoUpdated", d.geoUpdated),
        notifServer = p.optBoolean("notifServer", d.notifServer),
        notifSub = p.optBoolean("notifSub", d.notifSub),
        notifSpeed = p.optBoolean("notifSpeed", d.notifSpeed),
        notifTraffic = p.optBoolean("notifTraffic", d.notifTraffic),
        notifTime = p.optBoolean("notifTime", d.notifTime),
        themeMode = runCatching { ThemeMode.valueOf(p.getString("themeMode")) }.getOrDefault(d.themeMode),
        colorStyle = runCatching { ColorStyle.valueOf(p.getString("colorStyle")) }.getOrDefault(d.colorStyle),
        accentSeed = p.optInt("accentSeed", d.accentSeed),
        wallpaperDynamicColor = p.optBoolean("wallpaperDynamicColor", d.wallpaperDynamicColor),
        wallpaperEnabled = p.optBoolean("wallpaperEnabled", d.wallpaperEnabled),
        wallpaperPath = p.optString("wallpaperPath", d.wallpaperPath),
        wallpaperScale = p.optDouble("wallpaperScale", d.wallpaperScale.toDouble()).toFloat()
            .takeIf { it.isFinite() }?.coerceIn(1f, 4f) ?: d.wallpaperScale,
        wallpaperOffsetX = p.optDouble("wallpaperOffsetX", d.wallpaperOffsetX.toDouble()).toFloat()
            .takeIf { it.isFinite() }?.coerceIn(-1.5f, 1.5f) ?: d.wallpaperOffsetX,
        wallpaperOffsetY = p.optDouble("wallpaperOffsetY", d.wallpaperOffsetY.toDouble()).toFloat()
            .takeIf { it.isFinite() }?.coerceIn(-1.5f, 1.5f) ?: d.wallpaperOffsetY,
        wallpaperBlur = p.optDouble("wallpaperBlur", d.wallpaperBlur.toDouble()).toFloat()
            .takeIf { it.isFinite() }?.coerceIn(0f, 36f) ?: d.wallpaperBlur,
        wallpaperDim = p.optDouble("wallpaperDim", d.wallpaperDim.toDouble()).toFloat()
            .takeIf { it.isFinite() }?.coerceIn(0f, 0.75f) ?: d.wallpaperDim,
        containerBlur = p.optDouble("containerBlur", d.containerBlur.toDouble()).toFloat()
            .takeIf { it.isFinite() }?.coerceIn(0f, 36f) ?: d.containerBlur,
        containerAlpha = p.optDouble("containerAlpha", d.containerAlpha.toDouble()).toFloat()
            .takeIf { it.isFinite() }?.coerceIn(0.12f, 1f) ?: d.containerAlpha,
        navBarStyle = runCatching { NavBarStyle.valueOf(p.getString("navBarStyle")) }.getOrDefault(d.navBarStyle),
        navBarLabels = runCatching { NavBarLabels.valueOf(p.getString("navBarLabels")) }.getOrDefault(d.navBarLabels),
        navBarLayout = runCatching { NavBarLayout.valueOf(p.getString("navBarLayout")) }.getOrDefault(d.navBarLayout),
        navBarIndicator = p.optBoolean("navBarIndicator", d.navBarIndicator),
    )
    return AppState(subs, prefs)
}
