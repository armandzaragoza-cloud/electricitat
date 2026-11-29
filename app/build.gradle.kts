plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "cat.armand.electricitat"
    compileSdk = 35

    defaultConfig {
        applicationId = "cat.armand.electricitat"
        minSdk = 26
        targetSdk = 34
        // Cada compilació a GitHub puja el número de versió, així l'APK nova s'instal·la damunt de l'anterior
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
    }

    signingConfigs {
        create("propia") {
            storeFile = file("electricitat.keystore")
            storePassword = "electricitat"
            keyAlias = "electricitat"
            keyPassword = "electricitat"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("propia")
        }
        debug {
            signingConfig = signingConfigs.getByName("propia")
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
        checkReleaseBuilds = false
    }
}
