plugins {
    id("com.android.application")
}

android {
    namespace = "com.novabrowser.rust"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.novabrowser.rust"
        minSdk = 24
        targetSdk = 36
        versionCode = 200
        versionName = "2.0.0-rust"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }
}
