import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
}

// Backend location. Debug defaults to http://localhost:8080, which a physical device reaches through
// `adb reverse tcp:8080 tcp:8080` (and an emulator too). Override per machine without touching the build
// script: `vidchat.debugBaseUrl=http://192.168.1.20:8080` in local.properties, or `-Pvidchat.debugBaseUrl=...`.
// Release has no sensible default and must be HTTPS; set `vidchat.releaseBaseUrl` the same way.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

fun backendProperty(name: String, default: String): String =
    (project.findProperty(name) as String?) ?: localProperties.getProperty(name) ?: default

fun httpToWs(baseUrl: String): String =
    baseUrl.trimEnd('/').replaceFirst(Regex("^http"), "ws") + "/ws/chat"

android {
    namespace = "com.umang.chatapp"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.umang.chatapp"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        debug {
            val baseUrl = backendProperty("vidchat.debugBaseUrl", "http://localhost:8080").trimEnd('/')
            buildConfigField("String", "BASE_URL", "\"$baseUrl/\"")
            buildConfigField("String", "WS_URL", "\"${httpToWs(baseUrl)}\"")
        }
        release {
            val baseUrl = backendProperty("vidchat.releaseBaseUrl", "https://vidchat.invalid").trimEnd('/')
            require(baseUrl.startsWith("https://")) { "vidchat.releaseBaseUrl must be https:// (got $baseUrl)" }
            buildConfigField("String", "BASE_URL", "\"$baseUrl/\"")
            buildConfigField("String", "WS_URL", "\"${httpToWs(baseUrl)}\"")
            isMinifyEnabled = false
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        // android.util.Log in the code under test returns defaults instead of throwing on the JVM.
        unitTests.isReturnDefaultValues = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // Firebase (versions managed by BOM): only Cloud Messaging. Auth/Firestore/Storage/RTDB backed the
    // cut Status and Group chat features and the pre-backend login, and are gone.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.kotlinx.coroutines.play.services)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Coil
    implementation(libs.coil.compose)

    // WebRTC (Google's libwebrtc, packaged by Stream); media is peer-to-peer, signaling is our socket
    implementation(libs.stream.webrtc.android)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Networking (backend integration)
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.converter.moshi)
    implementation(libs.okhttp.core)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.moshi.kotlin)
    implementation(libs.moshi.adapters)
    implementation(libs.androidx.security.crypto)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
