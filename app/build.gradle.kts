plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Forward-compatible: defaults to API 36 (Android 16), easily bumped to API 37 (Android 17+)
// using -PorbiCompileSdk=37 -PorbiTargetSdk=37 in GitHub Actions without code changes!
val orbiCompileSdk = (findProperty("orbiCompileSdk")?.toString()?.toIntOrNull()) ?: 36
val orbiTargetSdk = (findProperty("orbiTargetSdk")?.toString()?.toIntOrNull()) ?: 36

android {
    namespace = "com.orbi.pet"
    compileSdk = orbiCompileSdk

    defaultConfig {
        applicationId = "com.orbi.pet"
        // Mandatory Android 10+ (API 29) PLUS lightweight Eco-tuned Android 8.0/8.1/9 (API 26–28)!
        minSdk = 26
        targetSdk = orbiTargetSdk
        versionCode = 21
        versionName = "5.1.0"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("orbiSign") {
            val ksFile = file("orbi-release.jks")
            val storePass = System.getenv("ORBI_KEYSTORE_PASSWORD") ?: ""
            val alias = System.getenv("ORBI_KEY_ALIAS") ?: ""
            val keyPass = System.getenv("ORBI_KEY_PASSWORD") ?: ""
            if (ksFile.exists() && storePass.isNotEmpty() && alias.isNotEmpty()) {
                storeFile = ksFile
                storePassword = storePass
                keyAlias = alias
                keyPassword = if (keyPass.isNotEmpty()) keyPass else storePass
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (file("orbi-release.jks").exists() && !System.getenv("ORBI_KEYSTORE_PASSWORD").isNullOrEmpty()) {
                signingConfig = signingConfigs.getByName("orbiSign")
            }
        }
        getByName("release") {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (file("orbi-release.jks").exists() && !System.getenv("ORBI_KEYSTORE_PASSWORD").isNullOrEmpty()) {
                signingConfig = signingConfigs.getByName("orbiSign")
            }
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

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.0")
}
