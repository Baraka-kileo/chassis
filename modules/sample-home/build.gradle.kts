// Chassis sample Home module: a separate small app that fills Home, opens its own page and plays its
// own songs, with no change to the app. It proves a module from outside works, and it is the copy-me
// example in the builder wiki (docs/wiki, "Home shelves"). Chassis is a fork of Mochy Music by realidkroo.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
}

android {
    namespace = "com.chassis.samplehome"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.chassis.samplehome"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlin {
        jvmToolchain(21)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }
}

dependencies {
    // the app already has the module api; the module only compiles against it
    compileOnly(project(":modules:api"))
}
