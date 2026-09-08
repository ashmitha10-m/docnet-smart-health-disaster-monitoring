plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.docnet.healthmonitor"
    compileSdk {
        version = release(37)
    }
    // ...
    androidResources {
        noCompress += listOf("tflite", "onnx")
    }

    defaultConfig {
        applicationId = "com.docnet.healthmonitor"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    // 1. Compose BOM & Core UI
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.runtime:runtime")

    // 2. TensorFlow Lite Core & Hardware Delegates (No Support Lib Collision)
    implementation("org.tensorflow:tensorflow-lite:2.17.0")
    implementation("org.tensorflow:tensorflow-lite-gpu:2.17.0")

    // 3. Android Health Connect
    implementation("androidx.health.connect:connect-client:1.1.0")

    // 4. Kotlin Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // 5. Testing & Debug
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    //6. Java-Websocket
    implementation("org.java-websocket:Java-WebSocket:1.6.0")

    //7. Microsoft ONNX Runtime for Android
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.29.0")
    //8. for NDMA broadcast light weight fetching
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Jetpack Health Connect Client
    implementation("androidx.health.connect:connect-client:1.1.0")
    // ... existing dependencies
}