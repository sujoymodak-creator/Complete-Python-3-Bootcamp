package com.bongtrendz.android

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging

class BongTrendzApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        if (BuildConfig.HAS_FIREBASE) {
            FirebaseApp.initializeApp(this)
            // Every install gets marketing/broadcast pushes by default; these can be
            // sent for free at any time from the Firebase console, no backend needed.
            FirebaseMessaging.getInstance().subscribeToTopic(BROADCAST_TOPIC)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                getString(R.string.notification_channel_id),
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.notification_channel_description)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val BROADCAST_TOPIC = "all_users"
    }
}
