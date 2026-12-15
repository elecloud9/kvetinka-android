plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "app.kvetinka"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.kvetinka"
        // Samsung Galaxy S20 shipped with Android 10 (API 29) and tops out at Android 13.
        minSdk = 29
        targetSdk = 35
        // CI passes the run number so every build can install over the previous one.
        versionCode = (System.getenv("KVETINKA_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("KVETINKA_VERSION_NAME") ?: "0.1.9"
    }

    // Release key comes from environment variables (GitHub Actions secrets). It is never committed.
    val keystorePath = System.getenv("KVETINKA_KEYSTORE_PATH")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KVETINKA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KVETINKA_KEY_ALIAS")
                keyPassword = System.getenv("KVETINKA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 shrinks and obfuscates the release APK so the shared app file is much harder to read
            // back into source code. Off until a minified build has been tested on a phone: build with
            // KVETINKA_MINIFY=true (or the repository variable of the same name in CI) to try it.
            isMinifyEnabled = System.getenv("KVETINKA_MINIFY") == "true"
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.jsoup)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.translate)
    implementation(libs.mlkit.language.id)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.process)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
