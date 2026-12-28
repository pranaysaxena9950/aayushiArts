package com.aayushiarts

import android.app.Application
import com.aayushiarts.data.Backend
import com.aayushiarts.data.createAnalytics
import com.aayushiarts.data.createBackend

class AayushiArtsApp : Application() {
    val backend: Backend by lazy { createBackend(this) }

    override fun onCreate() {
        super.onCreate()
        createAnalytics(this)?.let(Events::start)
    }
}
