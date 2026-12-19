package app.securify.core

/** Filled in by each app at startup: the shared core doesn't know which platform it runs on. */
object Platform {
    var appVersion = "0"
    var versionCode = 0
    var deviceId = ""
    var os = ""
    var osVersion = ""
    var model = ""
}

/** What the device actually reports, shown as a hint under the spoof fields. */
object PseudoDevice {
    val currentId get() = Platform.deviceId.ifEmpty { "-" }
    val currentModel get() = Platform.model.ifEmpty { "-" }
    val currentOs get() = Platform.osVersion.ifEmpty { "-" }
}
