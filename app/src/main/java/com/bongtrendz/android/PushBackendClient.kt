package com.bongtrendz.android

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Talks to the Firebase Cloud Function backend (see /functions) that maps a logged-in
 * Shopify customer to their device's FCM token, so order-status pushes can be targeted.
 * No-ops if PUSH_BACKEND_URL hasn't been configured yet (see local.properties / README).
 */
object PushBackendClient {

    suspend fun registerDevice(customerId: String, email: String, fcmToken: String) {
        val baseUrl = BuildConfig.PUSH_BACKEND_URL
        if (baseUrl.isBlank()) return

        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put("customerId", customerId)
                put("email", email)
                put("fcmToken", fcmToken)
            }
            val connection = (URL("$baseUrl/registerDevice").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Content-Type", "application/json")
            }
            try {
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
                connection.responseCode // triggers the request; ignore the result, best-effort
            } finally {
                connection.disconnect()
            }
        }
    }
}
