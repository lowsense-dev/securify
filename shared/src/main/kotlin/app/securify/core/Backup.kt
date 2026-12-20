package app.securify.core

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val ENTRY_META = "backup-meta.json"
private const val ENTRY_STATE = "state.json"
private const val ENTRY_WALLPAPER = "wallpaper.jpg"
private const val MAX_STATE_BYTES = 16 * 1024 * 1024
private const val MAX_WALLPAPER_BYTES = 32 * 1024 * 1024

data class BackupPayload(
    val state: AppState,
    val wallpaperBytes: ByteArray?,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BackupPayload) return false
        return state == other.state && wallpaperBytes.contentEquals(other.wallpaperBytes)
    }

    override fun hashCode(): Int = 31 * state.hashCode() + (wallpaperBytes?.contentHashCode() ?: 0)
}

/**
 * Exports full app state (subscriptions, spoof settings, routing/rules, notification prefs,
 * Material 3 Expressive theme & wallpaper settings) plus the custom wallpaper image into a .zip archive.
 */
fun writeBackupZip(
    out: OutputStream,
    state: AppState,
    wallpaperBytes: ByteArray?,
    appVersion: String = Platform.appVersion,
    exportedAt: Long = System.currentTimeMillis(),
) {
    val hasWallpaper = wallpaperBytes != null && wallpaperBytes.isNotEmpty()
    val meta = JSONObject()
        .put("formatVersion", 1)
        .put("appVersion", appVersion)
        .put("exportedAt", exportedAt)
        .put("hasWallpaper", hasWallpaper)
        .put("wallpaperEntry", if (hasWallpaper) ENTRY_WALLPAPER else JSONObject.NULL)

    // Store clean portable state (wallpaper path points to the zip entry when present).
    val portableState = if (hasWallpaper) {
        state.copy(prefs = state.prefs.copy(wallpaperPath = ENTRY_WALLPAPER))
    } else {
        state.copy(prefs = state.prefs.copy(wallpaperPath = "", wallpaperEnabled = false))
    }

    ZipOutputStream(out).use { zip ->
        zip.putNextEntry(ZipEntry(ENTRY_META))
        zip.write(meta.toString(2).toByteArray(Charsets.UTF_8))
        zip.closeEntry()

        zip.putNextEntry(ZipEntry(ENTRY_STATE))
        zip.write(encode(portableState).toString(2).toByteArray(Charsets.UTF_8))
        zip.closeEntry()

        if (wallpaperBytes != null && wallpaperBytes.isNotEmpty()) {
            zip.putNextEntry(ZipEntry(ENTRY_WALLPAPER))
            zip.write(wallpaperBytes)
            zip.closeEntry()
        }
    }
}

/**
 * Reads a Securify backup .zip archive and returns the decoded [AppState] and optional wallpaper bytes.
 */
fun readBackupZip(input: InputStream): BackupPayload {
    var stateJson: String? = null
    var wallpaperEntryName = ENTRY_WALLPAPER
    val files = mutableMapOf<String, ByteArray>()

    ZipInputStream(input).use { zip ->
        var entry = zip.nextEntry
        while (entry != null) {
            if (!entry.isDirectory) {
                val cleanName = entry.name.trimStart('/')
                if (!cleanName.contains("..")) {
                    when (cleanName) {
                        ENTRY_META -> {
                            val bytes = readBounded(zip, 64 * 1024)
                            runCatching {
                                val meta = JSONObject(bytes.toString(Charsets.UTF_8))
                                val custom = meta.optString("wallpaperEntry", "").trim()
                                if (custom.isNotEmpty() && !custom.contains("..")) {
                                    wallpaperEntryName = custom.trimStart('/')
                                }
                            }
                        }
                        ENTRY_STATE -> {
                            stateJson = readBounded(zip, MAX_STATE_BYTES).toString(Charsets.UTF_8)
                        }
                        else -> {
                            if (cleanName == ENTRY_WALLPAPER || cleanName == wallpaperEntryName || cleanName.startsWith("wallpaper")) {
                                files[cleanName] = readBounded(zip, MAX_WALLPAPER_BYTES)
                            }
                        }
                    }
                }
            }
            zip.closeEntry()
            entry = zip.nextEntry
        }
    }

    val rawState = stateJson ?: error("Backup archive does not contain $ENTRY_STATE")
    val decoded = decode(JSONObject(rawState))
    val wpBytes = files[wallpaperEntryName]
        ?: files[decoded.prefs.wallpaperPath.trimStart('/')]
        ?: files[ENTRY_WALLPAPER]
        ?: files.values.firstOrNull()

    val normalizedState = if (wpBytes != null && wpBytes.isNotEmpty()) {
        decoded
    } else {
        decoded.copy(prefs = decoded.prefs.copy(wallpaperPath = "", wallpaperEnabled = false))
    }
    return BackupPayload(state = normalizedState, wallpaperBytes = wpBytes?.takeIf { it.isNotEmpty() })
}

private fun readBounded(input: InputStream, maxBytes: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
        val n = input.read(buf)
        if (n < 0) break
        total += n
        check(total <= maxBytes) { "Backup entry exceeds size limit ($maxBytes bytes)" }
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}
