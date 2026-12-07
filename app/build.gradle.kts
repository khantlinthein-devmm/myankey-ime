plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("kotlin-kapt")
}

android {
    namespace = "com.myankey.ime"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.myankey.ime"
        minSdk = 24
        targetSdk = 34
        versionCode = 3
        versionName = "1.2.0"
    }

    val ciKeystorePath = System.getenv("MYANKEY_KEYSTORE_PATH")
    if (!ciKeystorePath.isNullOrBlank() && file(ciKeystorePath).exists()) {
        signingConfigs {
            create("ci") {
                storeFile = file(ciKeystorePath)
                storePassword = System.getenv("MYANKEY_STORE_PASSWORD") ?: ""
                keyAlias = System.getenv("MYANKEY_KEY_ALIAS") ?: ""
                keyPassword = System.getenv("MYANKEY_KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        debug {
            if (signingConfigs.findByName("ci") != null) {
                signingConfig = signingConfigs.getByName("ci")
            }
        }
        release {
            isMinifyEnabled = false
            if (signingConfigs.findByName("ci") != null) {
                signingConfig = signingConfigs.getByName("ci")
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
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    kapt("androidx.room:room-compiler:$roomVersion")

    testImplementation("junit:junit:4.13.2")
}
