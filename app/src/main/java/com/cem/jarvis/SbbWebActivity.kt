package com.cem.jarvis

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView

class SbbWebActivity : Activity() {
    private lateinit var web: WebView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra("url")
        if (url == null) { finish(); return }
        val st = TextView(this)
        st.textSize = 15f
        st.setTextColor(Color.RED)
        st.setBackgroundColor(Color.YELLOW)
        st.text = "BASLADI: " + url.take(150)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.setBackgroundColor(Color.WHITE)
        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(v: WebView?, u: String?, f: Bitmap?) { st.text = "YUKLENIYOR: " + u }
            override fun onReceivedError(v: WebView?, r: WebResourceRequest?, e: WebResourceError?) { st.text = "HATA " + e?.errorCode + " " + e?.description + " | " + r?.url + " ana=" + r?.isForMainFrame }
            override fun onReceivedHttpError(v: WebView?, r: WebResourceRequest?, e: WebResourceResponse?) { st.text = "HTTP " + e?.statusCode + " | " + r?.url + " ana=" + r?.isForMainFrame }
            override fun onReceivedSslError(v: WebView?, h: android.webkit.SslErrorHandler?, e: android.net.http.SslError?) { h?.cancel(); st.text = "SSL " + e?.primaryError }
            override fun onPageFinished(v: WebView?, u: String?) {
                v?.evaluateJavascript("(document.body ? document.body.innerText.length + ' | ' + document.body.innerText.substring(0,200) : 'BODY YOK')") { st.text = "BITTI len|metin: " + it }
            }
        }
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(st)
        box.addView(web, LinearLayout.LayoutParams(-1, -1))
        setContentView(box)
        web.loadUrl(url, mutableMapOf("Referer" to "https://kamuilan.sbb.gov.tr/"))
    }
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}
