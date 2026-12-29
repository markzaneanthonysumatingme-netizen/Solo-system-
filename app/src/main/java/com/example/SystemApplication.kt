package com.example

import android.app.Application
import com.google.firebase.FirebaseApp

/**
 * Application entry point ensuring Firebase is initialized from app/google-services.json.
 * Authentication flows and cloud backup are intentionally not wired yet.
 */
class SystemApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isEmpty()) {
            FirebaseApp.initializeApp(this)
        }
    }
}
