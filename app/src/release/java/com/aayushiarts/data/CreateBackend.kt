package com.aayushiarts.data

import android.content.Context
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

@Suppress("UNUSED_PARAMETER") // The debug version needs it.
fun createBackend(context: Context): Backend =
    FirebaseBackend(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance(), FirebaseStorage.getInstance())

fun createAnalytics(context: Context): FirebaseAnalytics? = FirebaseAnalytics.getInstance(context)
