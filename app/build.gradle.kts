plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.boctv.gamepadfix"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.boctv.gamepadfix"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "0.2-better-xcloud"
    }

    // Chave fixa (de teste) versionada no repo: assim cada APK novo instala
    // por cima do anterior, mesmo compilado em máquinas diferentes.
    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("keystore/boctv-debug.jks")
            storePassword = "boctv-debug"
            keyAlias = "boctv"
            keyPassword = "boctv-debug"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        abortOnError = false
    }
}
