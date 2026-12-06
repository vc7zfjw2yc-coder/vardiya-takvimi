package com.alikiyak.vardiya

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast

// Vardiya Takvimi (Android) — Design: Ali Kıyak
// İnternetsiz çalışır; kayıtlar telefonda saklanır.
class MainActivity : Activity() {
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
        }
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(Kopru(), "VardiyaAndroid")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    inner class Kopru {
        @JavascriptInterface fun copy(metin: String) {
            runOnUiThread {
                val cm = getSystemService(ClipboardManager::class.java)
                cm.setPrimaryClip(ClipData.newPlainText("Vardiya yedeği", metin))
                Toast.makeText(this@MainActivity, "Yedek kopyalandı", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        web.evaluateJavascript("(window.vGeri && window.vGeri()) ? 'e' : 'h'") { r ->
            if (r == null || !r.contains("e")) {
                @Suppress("DEPRECATION")
                super.onBackPressed()
            }
        }
    }

    override fun onResume() { super.onResume(); web.onResume() }
    override fun onPause() { super.onPause(); web.onPause() }
}
