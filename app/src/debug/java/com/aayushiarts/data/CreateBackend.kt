package com.aayushiarts.data

import android.content.Context
import android.widget.Toast
import com.aayushiarts.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

/** This computer. Works on a phone or Android emulator after: adb reverse tcp:9099 tcp:9099 (also for 8080 and 9199). */
private const val HOST = "127.0.0.1"

fun createBackend(context: Context): Backend = when {
    BuildConfig.FIREBASE_EMULATOR -> {
        val options = FirebaseOptions.Builder()
            .setProjectId("demo-aayushi-arts").setApplicationId("1:1:android:1").setApiKey("demo")
            .setStorageBucket("demo-aayushi-arts.appspot.com").build()
        val app = FirebaseApp.initializeApp(context, options, "emulator")
        val auth = FirebaseAuth.getInstance(app)
        auth.useEmulator(HOST, 9099)
        auth.firebaseAuthSettings.setAppVerificationDisabledForTesting(true)
        FirebaseBackend(
            auth, FirebaseFirestore.getInstance(app).apply { useEmulator(HOST, 8080) },
            FirebaseStorage.getInstance(app).apply { useEmulator(HOST, 9199) },
        )
    }
    FirebaseApp.getApps(context).isNotEmpty() ->
        FirebaseBackend(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance(), FirebaseStorage.getInstance())
    else -> {
        Toast.makeText(context, "Demo mode: log in with any number and code $DEMO_CODE", Toast.LENGTH_LONG).show()
        DemoBackend()
    }
}

/** Demo and emulator builds send no events. */
fun createAnalytics(context: Context): FirebaseAnalytics? =
    if (BuildConfig.FIREBASE_EMULATOR || FirebaseApp.getApps(context).isEmpty()) null
    else FirebaseAnalytics.getInstance(context)
