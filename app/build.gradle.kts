plugins {
    id("com.android.application") version "8.5.2"
    id("org.jetbrains.kotlin.android") version "1.9.24"
}

android {
    namespace = "com.orbi.pet"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.orbi.pet"
        minSdk = 24
        targetSdk = 34
        versionCode = 9
        versionName = "4.3.0"
    }

    signingConfigs {
        create("orbiSign") {
            storeFile = file("orbi-release.jks")
            storePassword = "OrbiStudio2026!"
            keyAlias = "orbi_key"
            keyPassword = "OrbiStudio2026!"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("orbiSign")
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("orbiSign")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
}
