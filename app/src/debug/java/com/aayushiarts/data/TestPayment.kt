package com.aayushiarts.data

import android.app.Activity
import android.app.AlertDialog
import com.aayushiarts.BuildConfig
import com.google.firebase.FirebaseApp

/** Stands in for Razorpay in demo and emulator builds without a key. Never for the real database. */
fun testPayment(activity: Activity, onResult: (paymentId: String?) -> Unit): Boolean {
    if (!BuildConfig.FIREBASE_EMULATOR && FirebaseApp.getApps(activity).isNotEmpty()) return false
    AlertDialog.Builder(activity).setTitle("Test payment").setCancelable(false)
        .setPositiveButton("Paid") { _, _ -> onResult("pay_TEST" + System.currentTimeMillis()) }
        .setNegativeButton("Not paid") { _, _ -> onResult(null) }
        .show()
    return true
}
