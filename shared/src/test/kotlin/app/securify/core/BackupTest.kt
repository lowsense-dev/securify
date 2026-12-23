package app.securify.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupTest {
    @Test
    fun backupZipRoundtripsSubsSpoofThemeAndWallpaper() {
        val sub = Sub(
            id = "sub-1",
            url = "https://panel.example/sub",
            name = "Panel",
            entries = listOf("vless://a1b2c3d4-e5f6-7890-abcd-ef1234567890@example.com:443?security=tls#DE"),
            info = SubInfo(upload = 100, download = 200, total = 1000, expire = 1900000000L, announce = "Hi"),
            updatedAt = 123456789L,
            customName = "My Sub",
        )
        val prefs = Prefs(
            selected = sub.entries.first(),
            ruDirect = true,
            lanBypass = false,
            appMode = AppMode.BYPASS,
            apps = setOf("com.example.one", "com.example.two"),
            ping = PingMethod.REAL,
            pingUrl = "https://cp.cloudflare.com/generate_204",
            sort = SortMode.PING,
            hwid = true,
            customHwid = "CUSTOM-HWID-1234",
            deviceId = "spoof-device-id",
            deviceModel = "Pixel 9 Pro",
            osVersion = "16",
            autoUpdate = false,
            fragment = true,
            proxyRules = "example.org",
            directRules = "local.lan",
            blockRules = "ads.example",
            dns = "https://1.1.1.1/dns-query",
            fakeDns = true,
            agent = SubAgent.INCY,
            geo = GeoSource.LOYALSOLDIER,
            notifServer = false,
            notifSpeed = false,
            themeMode = ThemeMode.DARK,
            colorStyle = ColorStyle.EXPRESSIVE,
            accentSeed = 0xFF5B5BD6.toInt(),
            wallpaperDynamicColor = false,
            wallpaperEnabled = true,
            wallpaperPath = "wallpaper_old.jpg",
            wallpaperScale = 2.15f,
            wallpaperOffsetX = -0.25f,
            wallpaperOffsetY = 0.3f,
            wallpaperBlur = 12f,
            wallpaperDim = 0.35f,
            containerBlur = 22f,
            containerAlpha = 0.64f,
            navBarStyle = NavBarStyle.DOCKED,
            navBarLabels = NavBarLabels.HIDDEN,
            navBarLayout = NavBarLayout.HORIZONTAL,
            navBarIndicator = false,
        )
        val original = AppState(subs = listOf(sub), prefs = prefs)
        val fakeJpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3, 4, 5)

        val baos = ByteArrayOutputStream()
        writeBackupZip(baos, original, fakeJpg, appVersion = "2.0.0-nightly", exportedAt = 999L)

        val restored = readBackupZip(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(original.subs, restored.state.subs)
        assertEquals(original.prefs.copy(wallpaperPath = "wallpaper.jpg"), restored.state.prefs)
        assertContentEquals(fakeJpg, restored.wallpaperBytes)
    }

    @Test
    fun backupZipWithoutWallpaperDisablesWallpaperFlagCleanly() {
        val state = AppState(
            prefs = Prefs(
                customHwid = "HWID-ONLY",
                themeMode = ThemeMode.LIGHT,
                wallpaperEnabled = true,
                wallpaperPath = "missing.jpg",
            ),
        )
        val baos = ByteArrayOutputStream()
        writeBackupZip(baos, state, wallpaperBytes = null)

        val restored = readBackupZip(ByteArrayInputStream(baos.toByteArray()))
        assertEquals("HWID-ONLY", restored.state.prefs.customHwid)
        assertEquals(ThemeMode.LIGHT, restored.state.prefs.themeMode)
        assertFalse(restored.state.prefs.wallpaperEnabled)
        assertEquals("", restored.state.prefs.wallpaperPath)
        assertNull(restored.wallpaperBytes)
    }

    @Test
    fun backupZipRejectsArchiveWithoutStateJson() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("unrelated.txt"))
            zip.write("hello".toByteArray())
            zip.closeEntry()
        }
        val err = assertFailsWith<IllegalStateException> {
            readBackupZip(ByteArrayInputStream(baos.toByteArray()))
        }
        assertTrue(err.message.orEmpty().contains("state.json"))
    }
}
