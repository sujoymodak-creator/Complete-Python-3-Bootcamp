package com.bongtrendz.android

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent

/**
 * Keeps the storefront + Shopify checkout/account flows inside the WebView, and hands off
 * everything else (tel/mailto links, WhatsApp chat, UPI payment app redirects, any other
 * external domain) to the OS or a Chrome Custom Tab instead of trying to render it as a page.
 */
class BongTrendzWebViewClient(
    private val context: Context,
    private val onMainFrameLoadStarted: () -> Unit,
    private val onLoadFinished: () -> Unit,
    private val onMainFrameError: () -> Unit,
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url

        return when (uri.scheme?.lowercase()) {
            "http", "https" -> {
                val host = uri.host.orEmpty()
                when {
                    isAllowedHost(host) -> false
                    isWhatsAppHost(host) -> { launchExternal(uri); true }
                    else -> { openInCustomTab(uri); true }
                }
            }
            "tel", "mailto", "whatsapp" -> { launchExternal(uri); true }
            "upi" -> { launchExternal(uri, isPayment = true); true }
            "intent" -> { launchIntentUri(uri); true }
            else -> { launchExternal(uri); true }
        }
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
        val host = url?.let { Uri.parse(it).host }.orEmpty()
        if (isAllowedHost(host)) onMainFrameLoadStarted()
    }

    override fun onPageFinished(view: WebView, url: String?) {
        onLoadFinished()
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (request.isForMainFrame) onMainFrameError()
    }

    private fun isAllowedHost(host: String): Boolean =
        ALLOWED_HOST_SUFFIXES.any { host == it || host.endsWith(".$it") }

    private fun isWhatsAppHost(host: String): Boolean =
        host == "wa.me" || host.endsWith(".wa.me") || host == "api.whatsapp.com"

    private fun launchExternal(uri: Uri, isPayment: Boolean = false) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            if (isPayment) {
                Toast.makeText(context, R.string.no_upi_app, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun launchIntentUri(uri: Uri) {
        try {
            val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                val fallbackUrl = intent.getStringExtra("browser_fallback_url")
                if (fallbackUrl != null) openInCustomTab(Uri.parse(fallbackUrl))
                else Toast.makeText(context, R.string.no_upi_app, Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, R.string.no_upi_app, Toast.LENGTH_LONG).show()
        }
    }

    private fun openInCustomTab(uri: Uri) {
        CustomTabsIntent.Builder().build().launchUrl(context, uri)
    }

    companion object {
        private val ALLOWED_HOST_SUFFIXES = listOf(
            "bongtrendz.in",
            "myshopify.com",
            "shopify.com",
            "shopifycs.com",
            "shop.app",
        )
    }
}
