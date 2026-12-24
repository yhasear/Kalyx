package com.kalyx.app

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.database.FirebaseDatabase

class KalyxApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        // Enable offline persistence for Realtime Database (Spark-friendly)
        runCatching {
            FirebaseDatabase.getInstance().setPersistenceEnabled(true)
        }
    }
}
