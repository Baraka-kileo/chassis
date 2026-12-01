// chassis: the script source. runs a module's JavaScript on the phone (QuickJS), so a module that
// needs a login keeps its token on the phone. plain Kotlin like the bridge, so it's tested on a PC
plugins {
    id("kotlin")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":modules:api"))
    implementation(project(":modules:bridge"))
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    // 1.0.17 and later can stop a stuck script (interrupt support, fixed on 2026-11-06). They are
    // built with Kotlin 2.4; our 2.3 compiler reads one version ahead. 1.1.0 changes its api.
    api("io.github.dokar3:quickjs-kt:1.0.19")
    testImplementation(libs.junit)
}
