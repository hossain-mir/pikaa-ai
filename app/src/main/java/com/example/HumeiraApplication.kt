package com.example

import android.app.Application
import android.util.Log

class HumeiraApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        try {
            com.google.firebase.FirebaseApp.initializeApp(this)
            android.util.Log.d("HumeiraAI", "FirebaseApp initialized successfully")
        } catch (e: Exception) {
            android.util.Log.e("HumeiraAI", "Failed to initialize FirebaseApp", e)
        }

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("HumeiraAI", "Uncaught exception on thread ${thread.name}: ${throwable.message}", throwable)
            try {
                // If it's a critical fatal error, delegate safely or log gracefully
                defaultHandler?.uncaughtException(thread, throwable)
            } catch (e: Exception) {
                Log.e("HumeiraAI", "Error in uncaught exception handler", e)
            }
        }
    }
}
