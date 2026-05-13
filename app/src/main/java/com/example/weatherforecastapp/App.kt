package com.example.weatherforecastapp

import android.app.Application
import com.example.weatherforecastapp.NotificationHelper

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannel(this)
    }
}
