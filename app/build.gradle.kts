plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.parcelize)
}

// The file from the Firebase console. Without it, debug builds use a demo login
// and release builds are refused (see the end of this file).
val hasFirebaseConfig = file("google-services.json").exists()
if (hasFirebaseConfig) apply(plugin = "com.google.gms.google-services")

android {
    namespace = "com.aayushiarts"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.aayushiarts"
        minSdk = 28
        targetSdk = 34
        // For every upload to Google Play: versionCode goes up by 1, versionName is what customers see.
        versionCode = 2
        versionName = "1.0"

        // The key ID from the Razorpay dashboard, set in gradle.properties. Never put the key secret in the app.
        val razorpayKey = providers.gradleProperty("RAZORPAY_KEY_ID").getOrElse("").trim()
        buildConfigField("String", "RAZORPAY_KEY_ID", "String.valueOf(\"$razorpayKey\")")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // Run with -PfirebaseEmulator to test against the Firebase emulators on this computer.
            // parseBoolean keeps Kotlin from copying an old value into already compiled files.
            val emulator = project.hasProperty("firebaseEmulator")
            buildConfigField("boolean", "FIREBASE_EMULATOR", "Boolean.parseBoolean(\"$emulator\")")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.lottie.compose)
    implementation(libs.razorpay.checkout)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)
    implementation(libs.kotlinx.coroutines.play.services)
    testImplementation("org.json:json:20240303") // Android only has an empty copy for tests.
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    val ready = hasFirebaseConfig
    doFirst {
        check(ready) { "Add app/google-services.json from the Firebase console before a release build." }
    }
}


// Real payments need a server that creates a Razorpay order and checks each payment.
// Razorpay refunds payments without it, so nothing may go to Google Play until that is built.
tasks.matching { it.name in setOf("assembleRelease", "bundleRelease", "packageRelease") }.configureEach {
    doFirst { error("Payments are for testing only. Build the Razorpay server part before a release build.") }
}
