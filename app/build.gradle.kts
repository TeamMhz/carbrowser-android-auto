plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.taem.carbrowser"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.taem.carbrowser"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    // Fixed personal key (sideload only, private repo) so every build can update the installed app.
    signingConfigs {
        create("sideload") {
            storeFile = file("carbrowser.jks")
            storePassword = "carbrowser"
            keyAlias = "carbrowser"
            keyPassword = "carbrowser"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("sideload")
        }
        debug {
            signingConfig = signingConfigs.getByName("sideload")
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
    implementation("androidx.car.app:app:1.4.0")
    // Needed for CarHardwareManager (speed) on phone-projected Android Auto
    implementation("androidx.car.app:app-projected:1.4.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
