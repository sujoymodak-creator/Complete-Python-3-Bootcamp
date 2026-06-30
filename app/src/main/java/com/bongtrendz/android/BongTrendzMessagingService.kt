package com.bongtrendz.android

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Handles both broadcast/marketing pushes (sent manually from the Firebase console to the
 * "all_users" topic) and targeted order-status pushes (sent by the /functions backend).
 * A "deep_link" data field, if present, is opened inside the WebView when the user taps it.
 */
class BongTrendzMessagingService : FirebaseMessagingService() {

    @SuppressLint("MissingPermission") // POST_NOTIFICATIONS is requested at launch in MainActivity
    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: getString(R.string.app_name)
        val body = message.notification?.body ?: return
        val deepLink = message.data["deep_link"]

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!deepLink.isNullOrBlank()) putExtra(MainActivity.EXTRA_DEEP_LINK, deepLink)
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, getString(R.string.notification_channel_id))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(this).notify(System.currentTimeMillis().toInt(), notification)
    }

    // A new token is picked up automatically on the next page load, when the theme.liquid
    // bridge call re-registers the (customerId, token) pair — see WebAppInterface.
    override fun onNewToken(token: String) = Unit
}
