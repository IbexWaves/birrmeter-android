plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "io.github.ibexwaves.birrmeter"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.ibexwaves.birrmeter"
        minSdk = 24
        targetSdk = 35
        versionCode = 9
        versionName = "0.3.2"
    }
    // Debug builds are signed with one fixed key kept in the repository. Without it,
    // every CI build is signed with a new random key, and Android refuses to install a
    // build over one signed with another key. Signature schemes v1 and v2 are both
    // enabled so that every supported Android version accepts the APK.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
            enableV1Signing = true
            enableV2Signing = true
        }
    }
    // Release signing uses environment variables set by .github/workflows/release.yml. Without
    // them, a release build is left unsigned instead of being signed with the wrong key.
    val releaseKeystore: String? = System.getenv("BIRRMETER_KEYSTORE_FILE")
    signingConfigs {
        create("release") {
            if (releaseKeystore != null) {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("BIRRMETER_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("BIRRMETER_KEY_ALIAS")
                keyPassword = System.getenv("BIRRMETER_KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (releaseKeystore != null) signingConfigs.getByName("release") else null
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    // The dependency-metadata block is left out of the APK
    // because F-Droid requires it to be absent.
    dependenciesInfo { includeInApk = false; includeInBundle = false }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
