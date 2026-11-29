package com.cem.jarvis.media

import android.annotation.SuppressLint
import android.net.Uri
import android.view.View
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale

private const val TMDB_IMG = "https://image.tmdb.org/t/p/w342"

fun webImg(p: String?): String = when {
    p.isNullOrBlank() -> ""
    p.startsWith("http") -> p
    else -> TMDB_IMG + p
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebDialog(query: String, onClose: () -> Unit) {
    var text by remember { mutableStateOf(query) }
    var wv by remember { mutableStateOf<WebView?>(null) }
    var custom by remember { mutableStateOf<View?>(null) }
    var cbk by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            wv?.stopLoading()
            wv?.destroy()
            wv = null
        }
    }
    fun go(t: String) {
        val u = t.trim()
        if (u.isEmpty()) return
        val lower = u.lowercase(Locale.ROOT)
        val hasCustomScheme = Regex("^[a-z][a-z0-9+.-]*:").containsMatchIn(lower)
        val candidate = when {
            lower.startsWith("https://") -> com.cem.jarvis.UrlSafety.sanitizeHttpsUrl(u) ?: return
            hasCustomScheme -> return
            u.contains(".") && !u.contains(" ") -> com.cem.jarvis.UrlSafety.sanitizeHttpsUrl("https://$u") ?: return
            else -> com.cem.jarvis.UrlSafety.sanitizeHttpsUrl("https://www.google.com/search?q=" + Uri.encode(u)) ?: return
        }
        wv?.loadUrl(candidate)
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose, modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(painterResource(com.cem.jarvis.R.drawable.ic_jclose), contentDescription = "Kapat", tint = Color.White)
                    }
                    IconButton(onClick = { wv?.goBack() }, modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(painterResource(com.cem.jarvis.R.drawable.ic_chevron_left), contentDescription = "Geri", tint = Color.White)
                    }
                    IconButton(onClick = { wv?.goForward() }, modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(painterResource(com.cem.jarvis.R.drawable.ic_chevron_right), contentDescription = "İleri", tint = Color.White)
                    }
                    IconButton(onClick = { wv?.reload() }, modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(painterResource(com.cem.jarvis.R.drawable.ic_refresh), contentDescription = "Yenile", tint = Color.White)
                    }
                    TextField(
                        text, { text = it }, Modifier.weight(1f), singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { go(text) })
                    )
                }
                AndroidView(modifier = Modifier.weight(1f).fillMaxWidth(), factory = { c ->
                    WebView(c).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        @Suppress("DEPRECATION")
                        settings.allowFileAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        settings.allowUniversalAccessFromFileURLs = false
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.setSupportMultipleWindows(false)
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.mediaPlaybackRequiresUserGesture = false
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val target = request?.url?.toString()
                                return !com.cem.jarvis.UrlSafety.isValidHttpsUrl(target)
                            }
                            override fun onPageFinished(v: WebView?, url: String?) { if (url != null) text = url }
                            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                                if (wv === view) wv = null
                                view?.destroy()
                                return true
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) { custom = view; cbk = callback }
                            override fun onHideCustomView() { custom = null; cbk = null }
                        }
                        wv = this
                        val initialUrl = com.cem.jarvis.UrlSafety.sanitizeHttpsUrl(
                            "https://www.google.com/search?q=" + Uri.encode(query)
                        )
                        if (initialUrl != null) loadUrl(initialUrl)
                    }
                })
            }
            custom?.let { v ->
                AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
                    FrameLayout(c).apply { setBackgroundColor(0xFF000000.toInt()); addView(v) }
                })
                Box(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp).defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable {
                        cbk?.onCustomViewHidden(); custom = null; cbk = null
                    }.padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Küçült", color = Color.White)
                }
            }
        }
    }
}
