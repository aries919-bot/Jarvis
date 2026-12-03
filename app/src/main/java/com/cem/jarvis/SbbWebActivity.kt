package com.cem.jarvis

import android.app.Activity
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient

class SbbWebActivity : Activity() {
    private lateinit var web: WebView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra("url")
        if (url == null) { finish(); return }
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.setBackgroundColor(android.graphics.Color.WHITE); web.webViewClient = object : WebViewClient() { override fun onReceivedError(v: WebView?, r: android.webkit.WebResourceRequest?, e: android.webkit.WebResourceError?) { android.widget.Toast.makeText(this@SbbWebActivity, "Hata: " + e?.description, android.widget.Toast.LENGTH_LONG).show() }; override fun onReceivedSslError(v: WebView?, h: android.webkit.SslErrorHandler?, e: android.net.http.SslError?) { h?.cancel(); android.widget.Toast.makeText(this@SbbWebActivity, "SSL hata: " + e?.primaryError, android.widget.Toast.LENGTH_LONG).show() }; override fun onPageFinished(v: WebView?, u: String?) { android.widget.Toast.makeText(this@SbbWebActivity, "Yuklendi", android.widget.Toast.LENGTH_SHORT).show() } }
        setContentView(web)
        web.loadUrl(url, mutableMapOf("Referer" to "https://kamuilan.sbb.gov.tr/"))
    }
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}
