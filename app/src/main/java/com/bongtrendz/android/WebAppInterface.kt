package com.bongtrendz.android

import android.webkit.JavascriptInterface
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Bridge exposed to the WebView as `window.AndroidBridge`. The Shopify theme calls
 * registerCustomer() once per page load when a customer is logged in (see the
 * theme.liquid snippet in README.md) so order-status pushes can be targeted at this device.
 */
class WebAppInterface(private val scope: CoroutineScope) {

    @JavascriptInterface
    fun registerCustomer(customerId: String, email: String) {
        if (!BuildConfig.HAS_FIREBASE || customerId.isBlank()) return
        scope.launch {
            try {
                val token = FirebaseMessaging.getInstance().token.await()
                PushBackendClient.registerDevice(customerId, email, token)
            } catch (_: Exception) {
                // Best-effort: a failed registration just means this device won't get
                // order-status pushes until the next page load tries again.
            }
        }
    }
}
