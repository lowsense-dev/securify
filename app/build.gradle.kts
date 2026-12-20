import java.security.MessageDigest
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val libv2ray = file("libs/libv2ray.aar")
val libv2raySha = "228e169a49c44a7f49474c8eff900201c035f2e1abe16088dfeeaee491544d20"
fun File.sha256(): String = MessageDigest.getInstance("SHA-256").digest(readBytes()).joinToString("") { "%02x".format(it) }
if (!libv2ray.exists() || libv2ray.sha256() != libv2raySha) {
    val url = "https://github.com/2dust/AndroidLibXrayLite/releases/download/v26.12.11/libv2ray.aar"
    val part = file("libs/libv2ray.aar.part").apply { parentFile.mkdirs() }
    uri(url).toURL().openStream().use { input -> part.outputStream().use { input.copyTo(it) } }
    val sha = part.sha256()
    check(sha == libv2raySha) { "libv2ray.aar checksum mismatch: $sha" }
    libv2ray.delete()
    part.renameTo(libv2ray)
}

val keystore = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}
fun secret(key: String, env: String): String? = keystore.getProperty(key) ?: System.getenv(env)

android {
    namespace = "app.securify"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "app.securify"
        minSdk = 26
        targetSdk = 37
        versionCode = (findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = findProperty("versionName") as String? ?: "1.0.0"
    }

    signingConfigs {
        create("release") {
            secret("storeFile", "SIGNING_STORE_FILE")?.let { storeFile = rootProject.file(it) }
            storePassword = secret("storePassword", "SIGNING_STORE_PASSWORD")
            keyAlias = secret("keyAlias", "SIGNING_KEY_ALIAS")
            keyPassword = secret("keyPassword", "SIGNING_KEY_PASSWORD")
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val release = signingConfigs.getByName("release")
            signingConfig = if (release.storeFile != null) release else signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    packaging {
        jniLibs.useLegacyPackaging = true
    }
}

dependencies {
    implementation(files("libs/libv2ray.aar"))

    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.graphics:graphics-shapes:1.1.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("com.materialkolor:material-kolor-material3:6.1.0")
    implementation("dev.chrisbanes.haze:haze:2.3.0")
    implementation("dev.chrisbanes.haze:haze-blur:2.3.0")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("sh.calvin.reorderable:reorderable:3.1.0")
    implementation(project(":shared"))
}
