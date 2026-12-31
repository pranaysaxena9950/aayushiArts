package com.aayushiarts.data

import android.app.Activity

@Suppress("UNUSED_PARAMETER") // Only debug builds can test without Razorpay.
fun testPayment(activity: Activity, onResult: (paymentId: String?) -> Unit) = false
