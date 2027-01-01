import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.aevonex.pursio"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.aevonex.pursio"
        minSdk = 26
        targetSdk = 35
        versionCode = 23
        versionName = "0.10.0"
    }
    // "full" adds the optional on-device model runtime (a prebuilt Google library). "foss" leaves it out entirely
    // and is the build F-Droid makes: nothing prebuilt except SQLCipher.
    flavorDimensions += "edition"
    productFlavors {
        create("full") { dimension = "edition" }
        create("foss") { dimension = "edition" }
    }
    // Release signing reads keystore.properties (never committed). Without it the release build stays unsigned,
    // which is what F-Droid and anyone building from source get.
    val signingProps = Properties().apply { rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }
    signingConfigs {
        if (signingProps.isNotEmpty()) create("release") {
            storeFile = file(signingProps.getProperty("storeFile")); storePassword = signingProps.getProperty("storePassword")
            keyAlias = signingProps.getProperty("keyAlias"); keyPassword = signingProps.getProperty("keyPassword")
        }
    }
    buildTypes {
        release { isMinifyEnabled = true; isShrinkResources = true
            if (signingProps.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") }
    }
    // One APK per chip type: the on-phone AI runtime is large, and a phone only needs its own native code.
    splits { abi { isEnable = true; reset(); include("arm64-v8a", "armeabi-v7a", "x86_64"); isUniversalApk = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    dependenciesInfo { includeInApk = false; includeInBundle = false }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    testOptions { unitTests.isReturnDefaultValues = true }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.navigation)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons.ext)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.sqlcipher)
    implementation(libs.androidx.sqlite)
    implementation(libs.androidx.biometric)
    implementation(libs.coroutines.android)
    // On-device language model runtime (optional feature, downloads a model only when the user asks).
    "fullImplementation"("com.google.mediapipe:tasks-genai:0.10.35")
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
}
