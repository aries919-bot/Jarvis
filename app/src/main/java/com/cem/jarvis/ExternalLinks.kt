package com.cem.jarvis

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Dışarı açılan tüm web URL'lerini UrlSafety kapısından geçirir.
 * Boş, bozuk veya HTTPS dışı adreslerde sessizce başarısız olur (fırlatmaz).
 */
object ExternalLinks {
    fun createSafeViewIntent(rawUrl: String?): Intent? {
        val safeUrl = UrlSafety.sanitizeHttpsUrl(rawUrl) ?: return null
        val uri = runCatching { Uri.parse(safeUrl) }.getOrNull() ?: return null
        return Intent(Intent.ACTION_VIEW, uri)
    }

    fun openExternalHttpsUrl(
        context: Context,
        rawUrl: String?,
        launchFailureToast: String? = null
    ): Boolean {
        val intent = createSafeViewIntent(rawUrl) ?: return false
        // SBB ilanDetay bağlantısı Referer olmadan sahte 404 verir (tarayıcıda da).
        // Bu yüzden ana giriş açılır; ilan bilgisi uygulamadaki özetten okunur.
        if (intent.data?.host == "kamuilan.sbb.gov.tr" &&
            intent.data?.path?.startsWith("/ilanDetay", ignoreCase = true) == true
        ) {
            intent.data = Uri.parse("https://kamuilan.sbb.gov.tr/")
            Toast.makeText(context, "SBB ilanı için ana giriş açılıyor.", Toast.LENGTH_SHORT).show()
        }
        if (context !is android.app.Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            if (!launchFailureToast.isNullOrBlank()) {
                Toast.makeText(context, launchFailureToast, Toast.LENGTH_SHORT).show()
            }
            false
        }
    }
}
