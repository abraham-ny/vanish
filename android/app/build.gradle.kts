plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// One version for both apps: manifest.json.in of the Ubuntu Touch app is the single source of truth.
val vanishVersion: String = Regex("\"version\"\\s*:\\s*\"([^\"]+)\"")
    .find(rootProject.file("../manifest.json.in").readText())!!.groupValues[1]
val versionParts = vanishVersion.split(".").map { it.toIntOrNull() ?: 0 }
val computedCode = versionParts.getOrElse(0) { 0 } * 10000 + versionParts.getOrElse(1) { 0 } * 100 + versionParts.getOrElse(2) { 0 }

// Backend URL: -PVANISH_API_URL=... or the VANISH_API_URL environment variable (CI secret). Empty is fine:
// the URL can still be entered in Settings (dev mode).
val apiUrl: String = (project.findProperty("VANISH_API_URL") as String?) ?: System.getenv("VANISH_API_URL") ?: ""

android {
    namespace = "com.vitalsoft.vanish"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.vitalsoft.vanish"
        minSdk = 24
        targetSdk = 35
        versionCode = computedCode
        versionName = vanishVersion
        buildConfigField("String", "API_URL", "\"" + apiUrl.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
    }

    // Release signing comes from environment variables (CI secrets). Without them the APK is signed with the
    // auto-generated debug key so it still installs, but a different key per build means updates need an uninstall.
    val ksPath = System.getenv("VANISH_KEYSTORE_FILE")
    signingConfigs {
        if (!ksPath.isNullOrEmpty()) {
            create("release") {
                storeFile = file(ksPath)
                storePassword = System.getenv("VANISH_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("VANISH_KEY_ALIAS")
                keyPassword = System.getenv("VANISH_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (!ksPath.isNullOrEmpty()) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
}
