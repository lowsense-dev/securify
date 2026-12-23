package app.securify.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubTest {
    @Test
    fun customNameSurvivesEncodeDecodeAndWinsOverPanelName() {
        val sub = Sub("id", "https://ex/sub", "panel", emptyList(), customName = "mine")
        val back = decode(encode(AppState(subs = listOf(sub)))).subs.single()
        assertEquals("mine", back.customName)
        assertEquals("mine", back.title)
        assertEquals("panel", back.name)
    }

    @Test
    fun titleFallsBackToPanelNameAndIsEmptyForManualGroup() {
        assertEquals("panel", Sub("id", "https://ex/sub", "panel", emptyList()).title)
        assertEquals("", Sub(MANUAL_ID, "", "", emptyList()).title)
    }

    @Test
    fun stateWrittenBeforeCustomNameLoadsWithEmptyOne() {
        val old = JSONObject().put(
            "subs",
            JSONArray().put(
                JSONObject().put("id", "id").put("url", "https://ex/sub").put("name", "panel")
                    .put("entries", JSONArray()),
            ),
        )
        val sub = decode(old).subs.single()
        assertEquals("", sub.customName)
        assertEquals("panel", sub.title)
    }

    @Test
    fun spoofPrefsSurviveRoundtripAndDefaultWhenMissing() {
        val prefs = Prefs(hwid = false, customHwid = "abc", deviceId = "dev", deviceModel = "Pixel 8", osVersion = "15", agent = SubAgent.INCY)
        val back = decode(encode(AppState(prefs = prefs))).prefs
        assertEquals(prefs, back)
        assertEquals("", decode(JSONObject()).prefs.customHwid)
        assertEquals("", decode(JSONObject()).prefs.deviceId)
    }

    @Test
    fun hwidIsPerProviderUuidAndCustomWins() {
        val a = hwidFor("device", "https://a.example/sub")
        assertEquals(a, hwidFor("device", "https://a.example/sub"))
        assertEquals(36, a.length)
        assertEquals(4, a.count { it == '-' })
        assertNotEquals(a, hwidFor("device", "https://b.example/sub"))
        assertNotEquals(a, hwidFor("other", "https://a.example/sub"))
        val prefs = Prefs(customHwid = "  my-id  ")
        assertEquals("my-id", Subs.hwid("https://a.example/sub", prefs))
    }

    @Test
    fun deviceIdentityFallsBackToRealValues() {
        assertEquals("dev", DeviceIdentity.of(Prefs(deviceId = "dev")).id)
    }

    @Test
    fun userAgentsMatchOfficialApks() {
        assertEquals("v2rayNG/2.3.15", Subs.userAgent(SubAgent.V2RAYNG))
        assertEquals("Happ/4.13.0/Android/17957588301671773647", Subs.userAgent(SubAgent.HAPP))
        assertTrue(Subs.userAgent(SubAgent.INCY).startsWith("INCY/4.0.7/android Dalvik/"))
    }

    @Test
    fun notificationPrefsSurviveRoundtripAndDefaultWhenMissing() {
        val prefs = Prefs(notifServer = false, notifSub = true, notifSpeed = false, notifTraffic = true, notifTime = false)
        val back = decode(encode(AppState(prefs = prefs))).prefs
        assertEquals(prefs, back)
        assertEquals(Prefs(), decode(JSONObject()).prefs)
    }

    @Test
    fun appearanceAndWallpaperPrefsSurviveRoundtripAndClampInvalidValues() {
        val prefs = Prefs(
            themeMode = ThemeMode.DARK,
            colorStyle = ColorStyle.EXPRESSIVE,
            accentSeed = 0xFF1A73E8.toInt(),
            wallpaperDynamicColor = false,
            wallpaperEnabled = true,
            wallpaperPath = "wallpaper_123.jpg",
            wallpaperScale = 2.4f,
            wallpaperOffsetX = -0.35f,
            wallpaperOffsetY = 0.42f,
            wallpaperBlur = 14f,
            wallpaperDim = 0.4f,
            containerBlur = 24f,
            containerAlpha = 0.55f,
        )
        val back = decode(encode(AppState(prefs = prefs))).prefs
        assertEquals(prefs, back)

        val outOfBounds = JSONObject().put(
            "prefs",
            JSONObject()
                .put("wallpaperScale", 99.0)
                .put("wallpaperOffsetX", -10.0)
                .put("wallpaperOffsetY", 10.0)
                .put("wallpaperBlur", 120.0)
                .put("wallpaperDim", 5.0)
                .put("containerBlur", -20.0)
                .put("containerAlpha", 0.01),
        )
        val clamped = decode(outOfBounds).prefs
        assertEquals(4f, clamped.wallpaperScale)
        assertEquals(-1.5f, clamped.wallpaperOffsetX)
        assertEquals(1.5f, clamped.wallpaperOffsetY)
        assertEquals(36f, clamped.wallpaperBlur)
        assertEquals(0.75f, clamped.wallpaperDim)
        assertEquals(0f, clamped.containerBlur)
        assertEquals(0.12f, clamped.containerAlpha)
    }

    @Test
    fun lanBypassRoundtripsAndControlsPrivateIpRule() {
        assertTrue(decode(JSONObject()).prefs.lanBypass)
        val disabled = Prefs(lanBypass = false)
        assertEquals(false, decode(encode(AppState(prefs = disabled))).prefs.lanBypass)

        val server = parseEntry("vless://a1b2c3d4-e5f6-7890-abcd-ef1234567890@example.com:443?security=tls#DE")!!
        val withLan = buildConfig(server, Prefs(lanBypass = true))
        val withoutLan = buildConfig(server, Prefs(lanBypass = false))
        assertTrue(withLan.contains("geoip:private"))
        assertTrue(!withoutLan.contains("geoip:private"))
    }

    @Test
    fun renameEntryUpdatesUriVmessAndJsonRemarks() {
        val vless = "vless://a1b2c3d4-e5f6-7890-abcd-ef1234567890@example.com:443?security=tls#Old"
        val vlessRenamed = renameEntry(vless, "My Server")
        assertEquals("My Server", parseEntry(vlessRenamed)?.name)
        assertTrue(vlessRenamed.endsWith("#My%20Server"))

        val vmessJson = JSONObject()
            .put("v", "2").put("ps", "Old VMess").put("add", "example.com").put("port", "443")
            .put("id", "a1b2c3d4-e5f6-7890-abcd-ef1234567890").put("net", "tcp").put("tls", "tls")
        val vmessRaw = "vmess://" + java.util.Base64.getEncoder().encodeToString(vmessJson.toString().toByteArray())
        val vmessRenamed = renameEntry(vmessRaw, "New VMess")
        assertEquals("New VMess", parseEntry(vmessRenamed)?.name)

        val jsonCfg = JSONObject()
            .put("remarks", "Old JSON")
            .put("outbounds", JSONArray().put(
                JSONObject().put("protocol", "vless").put("tag", "proxy")
                    .put("settings", JSONObject().put("vnext", JSONArray().put(
                        JSONObject().put("address", "example.com").put("port", 443)
                    )))
            )).toString()
        val jsonRenamed = renameEntry(jsonCfg, "New JSON")
        assertEquals("New JSON", parseEntry(jsonRenamed)?.name)
    }
}
