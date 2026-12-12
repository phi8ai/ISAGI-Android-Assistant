plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ai.isagi.assistant"
    compileSdk = 35

    defaultConfig {
        applicationId = "ai.isagi.assistant"
        minSdk = 29
        targetSdk = 35
        versionCode = 3
        versionName = "0.3.0"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            val storePath = System.getenv("ISAGI_KEYSTORE_PATH")
            val storePass = System.getenv("ISAGI_STORE_PASSWORD")
            val keyAliasValue = System.getenv("ISAGI_KEY_ALIAS")
            val keyPass = System.getenv("ISAGI_KEY_PASSWORD")
            if (!storePath.isNullOrBlank()) {
                storeFile = file(storePath)
                storeType = "PKCS12"
            }
            if (!storePass.isNullOrBlank()) storePassword = storePass
            if (!keyAliasValue.isNullOrBlank()) keyAlias = keyAliasValue
            if (!keyPass.isNullOrBlank()) keyPassword = keyPass
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("dev.ffmpegkit-maintained:llama-android:0.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
