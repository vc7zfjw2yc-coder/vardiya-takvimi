package com.alikiyak.vardiya

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast

// Vardiya Takvimi (Android) — Yönetici: Ali Kıyak
// İnternetsiz çalışır; kayıtlar telefonda saklanır.
class MainActivity : Activity() {
    private lateinit var web: WebView
    private var izinSoruldu = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Alarmlar.kanal(this)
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
        @JavascriptInterface fun alarms(json: String) {
            try { Alarmlar.kaydet(applicationContext, json) } catch (_: Exception) {}
            if (json.length > 4) runOnUiThread { izinIste(false) }
        }
        @JavascriptInterface fun test() {
            runOnUiThread {
                izinIste(true)
                Alarmlar.deneme(applicationContext)
                Toast.makeText(this@MainActivity, "5 saniye sonra deneme alarmı çalacak", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun izinIste(israrli: Boolean) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            if (!izinSoruldu || israrli) { izinSoruldu = true; requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7) }
            return
        }
        if (Build.VERSION.SDK_INT >= 31) {
            val am = getSystemService(AlarmManager::class.java)
            if (!am.canScheduleExactAlarms() && (israrli || !izinSoruldu)) {
                izinSoruldu = true
                Toast.makeText(this, "Alarmın tam saatinde çalması için izin ver", Toast.LENGTH_LONG).show()
                try { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))) } catch (_: Exception) {}
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 7 && grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED)
            Toast.makeText(this, "Bildirim izni olmadan alarm görünmez", Toast.LENGTH_LONG).show()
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
