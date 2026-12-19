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
}
