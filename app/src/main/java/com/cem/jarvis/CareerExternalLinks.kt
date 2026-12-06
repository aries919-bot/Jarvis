package com.cem.jarvis

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent

/**
 * Opens approved HTTPS source pages in a browser. Pages are never handed to a
 * site's own app (for example kariyer.net), so the user checks the real source page.
 */
object CareerExternalLinks {
    fun open(
        activity: Activity,
        rawUrl: String,
        onFailure: (String) -> Unit = {}
    ) {
        val validationError = CareerNewsVerificationPolicy.validateHttpsUrl(rawUrl)
        if (validationError != null) {
            onFailure(validationError)
            return
        }
        val uri = Uri.parse(rawUrl.trim())

        // 1) Custom Tab pinned to a browser package, so an installed site app cannot take over.
        val browserPackage = runCatching { CustomTabsClient.getPackageName(activity, null) }.getOrNull()
        if (browserPackage != null) {
            try {
                val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
                tab.intent.setPackage(browserPackage)
                tab.launchUrl(activity, uri)
                return
            } catch (_: Exception) {
                // fall through to the browser-only intent below
            }
        }

        // 2) Plain browser intent restricted to browser apps.
        try {
            val view = Intent(Intent.ACTION_VIEW, uri)
            view.selector = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
            activity.startActivity(view)
            return
        } catch (_: Exception) {
            // fall through to the unrestricted intent
        }

        // 3) Last resort: any app that can open the link.
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (error: Exception) {
            onFailure(error.message ?: "Kaynak açılamadı.")
        }
    }
}
