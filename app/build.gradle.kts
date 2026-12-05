plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.kapt")
    id("com.google.dagger.hilt.android")
}

// v2.0.0 build fix: llama-kotlin 6.0.0 pulls kotlinx-coroutines 1.11.0
// (Kotlin metadata 2.2.0 — verified with javap: mv=[2,2,0]), which Room
// 2.6.1's bundled metadata reader cannot read (max 2.0.0), so kapt fails
// while processing DAOs. Pin coroutines to 1.8.1 (metadata 1.9.0),
// matching the Compose BOM. A plain direct dependency would NOT downgrade
// (Gradle keeps the highest version), so this force is required.
configurations.all {
    resolutionStrategy {
        force("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
        force("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    }
}

android {
    namespace = "com.gyan.agentx"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.gyan.agentx"
        // Phase 7: minSdk 28 — the llama-android AAR (on-device llama.cpp)
        // declares minSdk 28 and AGP enforces it at manifest merge time.
        minSdk = 28
        targetSdk = 34
        versionCode = 3
        versionName = "2.0.0"
    }

    buildTypes {
        release {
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // Core Android + lifecycle
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Compose
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // Navigation + Hilt
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("com.google.dagger:hilt-android:2.51.1")
    kapt("com.google.dagger:hilt-android-compiler:2.51.1")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // Local persistence (Phase 1: DataStore live; Phase 2: Room live — entities/DAOs + Agent Builder)
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")

    // Networking (Phase 3: live — Gemini + OpenAI-compatible providers)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // On-device inference (Phase 7: live — llama.cpp via published AAR).
    // net.ladenthin:llama-android ships prebuilt arm64-v8a + x86_64 native
    // libraries from Maven Central; llama-kotlin adds the Flow/suspend facade.
    // Verified on Maven Central before adding; minSdk 28 is required by the AAR.
    implementation("net.ladenthin:llama-android:6.0.0")
    implementation("net.ladenthin:llama-kotlin:6.0.0")
    // Background work (dependency only in Phase 1)
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // Unit tests (Phase 9) — JUnit 4 for pure-logic tests. org.json is the
    // real implementation: it shadows the android.jar stub on the unit-test
    // classpath so the Room Converters round-trip tests run for real.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
