package app.securify.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.UUID

fun parseBody(body: String): List<String> {
    val t = body.trim().removePrefix("﻿")
    if (t.startsWith("[")) return JSONArray(t).let { a -> (0 until a.length()).map { a.getJSONObject(it).toString() } }
        .filter { parseEntry(it) != null }.distinct()
    if (t.startsWith("{")) return listOf(JSONObject(t).toString()).filter { parseEntry(it) != null }
    val text = if ("://" in t) t else runCatching { b64(t) }.getOrDefault(t)
    return text.lineSequence().map { it.trim() }.filter { "://" in it && parseEntry(it) != null }.distinct().toList()
}

fun headerText(v: String?): String? {
    val s = v?.trim() ?: return null
    val text = if (s.startsWith("base64:")) runCatching { b64(s.removePrefix("base64:")) }.getOrNull() else s
    return text?.trim()?.ifEmpty { null }
}

fun parseUserInfo(v: String?): Map<String, Long> = v.orEmpty().split(';').mapNotNull { part ->
    val k = part.substringBefore('=').trim().lowercase()
    part.substringAfter('=', "").trim().toDoubleOrNull()?.let { k to it.toLong() }
}.toMap()

fun subName(title: String?, disposition: String?, url: String): String {
    headerText(title)?.let { return it }
    disposition?.let { d ->
        val star = Regex("filename\\*=(?:UTF-8'')?\"?([^\";]+)", RegexOption.IGNORE_CASE).find(d)?.groupValues?.get(1)
        val plain = Regex("filename=\"?([^\";]+)", RegexOption.IGNORE_CASE).find(d)?.groupValues?.get(1)
        (star ?: plain)?.let { java.net.URLDecoder.decode(it, "UTF-8").trim() }?.ifEmpty { null }?.let { return it }
    }
    return runCatching { URI(url).host }.getOrNull() ?: url
}

/** Per-provider HWID in UUID form, so two panels can't match the same device by its id. */
fun hwidFor(deviceId: String, url: String): String {
    val host = runCatching { URI(url).host }.getOrNull() ?: url
    val hex = MessageDigest.getInstance("SHA-256").digest("$deviceId|$host".toByteArray())
        .joinToString("") { "%02x".format(it) }.take(32).uppercase()
    return "${hex.take(8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20, 32)}"
}

/** Spoofed identity sent with the HWID headers; an empty override falls back to the device's real value. */
class DeviceIdentity(val id: String, val model: String, val osVersion: String) {
    companion object {
        fun of(prefs: Prefs) = DeviceIdentity(
            prefs.deviceId.trim().ifEmpty { Platform.deviceId },
            prefs.deviceModel.trim().ifEmpty { Platform.model },
            prefs.osVersion.trim().ifEmpty { Platform.osVersion },
        )
    }
}

object Subs {
    fun hwid(url: String, prefs: Prefs = Store.state.value.prefs): String {
        if (prefs.customHwid.isNotBlank()) return prefs.customHwid.trim()
        return hwidFor(DeviceIdentity.of(prefs).id, url)
    }

    /** The User-Agent each preset's official APK sends, versions taken from its latest stable release. */
    fun userAgent(agent: SubAgent): String = when (agent) {
        SubAgent.SECURIFY -> "Securify/${Platform.appVersion}"
        SubAgent.V2RAYNG -> "v2rayNG/2.3.15"
        SubAgent.HAPP -> "Happ/4.13.0/Android/17957588301671773647"
        SubAgent.INCY -> "INCY/4.0.7/android Dalvik/${System.getProperty("java.vm.version") ?: "2.1.0"}"
    }

    /** [settings] carries the stored sub for [url] when importing; by default the stored one is used. */
    fun fetch(url: String, id: String = UUID.randomUUID().toString(), settings: Sub? = null): Sub {
        val prefs = Store.state.value.prefs
        val local = settings ?: Store.state.value.subs.find { it.url == url }
        val dev = DeviceIdentity.of(prefs)
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", userAgent(prefs.agent))
            c.setRequestProperty("Accept", "*/*")
            if (prefs.agent == SubAgent.INCY) {
                c.setRequestProperty("x-client", "INCY")
                c.setRequestProperty("x-app-version", "4.0.7")
            }
            if (prefs.hwid) {
                c.setRequestProperty("x-hwid", hwid(url, prefs))
                c.setRequestProperty("x-device-os", Platform.os)
                c.setRequestProperty("x-ver-os", dev.osVersion)
                c.setRequestProperty("x-device-model", dev.model)
            }
            val code = c.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            val body = c.inputStream.bufferedReader().use { it.readText() }
            val ui = parseUserInfo(c.getHeaderField("subscription-userinfo"))
            val info = SubInfo(
                upload = ui["upload"] ?: 0, download = ui["download"] ?: 0,
                total = ui["total"] ?: 0, expire = ui["expire"] ?: 0,
                intervalHours = c.getHeaderField("profile-update-interval")?.trim()?.toIntOrNull() ?: 0,
                announce = headerText(c.getHeaderField("announce")),
                supportUrl = headerText(c.getHeaderField("support-url")),
                webPageUrl = headerText(c.getHeaderField("profile-web-page-url")),
            )
            val name = subName(c.getHeaderField("profile-title"), c.getHeaderField("content-disposition"), url)
            return Sub(
                id, url, name, parseBody(body), info, System.currentTimeMillis(),
                customName = local?.customName ?: "",
            )
        } finally {
            c.disconnect()
        }
    }

    fun refresh(sub: Sub) = Store.putSub(fetch(sub.url, sub.id, sub))

    fun refreshDue() {
        val now = System.currentTimeMillis()
        Store.state.value.subs.filter { it.url.isNotEmpty() }.forEach { sub ->
            val every = (sub.info.intervalHours.takeIf { it > 0 } ?: 24) * 3_600_000L
            if (now - sub.updatedAt >= every) runCatching { refresh(sub) }
        }
    }

    sealed interface Imported {
        data class Subscription(val id: String, val name: String, val servers: Int) : Imported
        data class Servers(val count: Int) : Imported
        data object Nothing : Imported
    }

    fun subscriptionUrls(text: String): List<String> =
        text.trim().lines().map { it.trim() }.filter { it.startsWith("http://") || it.startsWith("https://") }

    fun import(text: String): Imported {
        val t = text.trim()
        val urls = subscriptionUrls(t)
        if (urls.isNotEmpty()) {
            val existing = Store.state.value.subs.associateBy { it.url }
            val subs = urls.map { u ->
                val ex = existing[u]
                val id = ex?.id ?: UUID.randomUUID().toString()
                fetch(u, id, Sub(id, u, "", emptyList(), customName = ex?.customName ?: ""))
            }
            subs.forEach(Store::putSub)
            return Imported.Subscription(subs.first().id, subs.first().title, subs.sumOf { it.servers.size })
        }
        val entries = parseBody(t)
        if (entries.isEmpty()) return Imported.Nothing
        val manual = Store.state.value.subs.firstOrNull { it.id == MANUAL_ID } ?: Sub(MANUAL_ID, "", "", emptyList())
        Store.putSub(manual.copy(entries = (manual.entries + entries).distinct(), updatedAt = System.currentTimeMillis()))
        return Imported.Servers(entries.size)
    }
}
