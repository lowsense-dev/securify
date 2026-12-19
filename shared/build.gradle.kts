plugins {
    id("org.jetbrains.kotlin.jvm")
}

// D8 takes Java 17 bytecode
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    // Android ships org.json in the platform, tests add the library themselves
    compileOnly("org.json:json:20260814")
    testImplementation(kotlin("test"))
    testImplementation("org.json:json:20260814")
}
