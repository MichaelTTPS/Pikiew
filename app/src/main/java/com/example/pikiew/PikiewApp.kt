package com.example.pikiew

import android.app.Application
import com.google.firebase.FirebaseApp

class PikiewApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
    }
}