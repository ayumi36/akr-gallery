plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.akirou.akrgallery"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.akirou.akrgallery"
        minSdk = 29
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        // ML Kit ships native code per CPU; keeping one keeps the APK small.
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        getByName("debug") {
            // Written by CI from the KEYSTORE_B64 / KEYSTORE_PASSWORD secrets; never committed.
            val pass = System.getenv("KEYSTORE_PASSWORD") ?: "android"
            storeFile = file("release.keystore")
            storeType = "pkcs12"
            storePassword = pass
            keyAlias = "androiddebugkey"
            keyPassword = pass
        }
    }

    buildTypes {
        release {
            // R8 strips the unused part of material-icons-extended and the rest of the libraries.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro", "proguard-clip.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    androidResources {
        noCompress += "onnx"
    }

    lint {
        // The release build runs lintVital on every CI push; it only adds build time here.
        checkReleaseBuilds = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-video:2.7.0")
    // Bundled models: run offline on the phone.
    implementation("com.google.mlkit:image-labeling:17.0.9")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.19.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
