package com.example.weatherforecastapp.services

import com.example.weatherforecastapp.NotificationHelper
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class MyFirebaseMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: "Weather alert"
        val body = message.notification?.body ?: message.data["body"] ?: return
        NotificationHelper.showNotification(this, title, body)
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Send this token to an app server when Firebase push delivery is configured.
    }
}
