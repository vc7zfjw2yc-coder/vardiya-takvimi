package com.alikiyak.vardiya

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import org.json.JSONArray

// Vardiya alarmları — Yönetici: Ali Kıyak
object Alarmlar {
    const val KANAL = "vardiya_alarm_v1"
    private const val ERTELE_KOD = 999
    private const val PI = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun prefs(c: Context) = c.getSharedPreferences("alarm", Context.MODE_PRIVATE)

    fun kanal(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(KANAL) != null) return
        val ch = NotificationChannel(KANAL, "Vardiya alarmı", NotificationManager.IMPORTANCE_HIGH)
        ch.description = "Mesai başlamadan önce çalan alarm"
        ch.setSound(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        )
        ch.enableVibration(true)
        ch.vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
        ch.setBypassDnd(true)
        ch.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        nm.createNotificationChannel(ch)
    }

    fun kaydet(c: Context, json: String) {
        prefs(c).edit().putString("liste", json).apply()
        planla(c)
    }

    private fun alarmIntent(c: Context, kod: Int, baslik: String, metin: String): PendingIntent {
        val i = Intent(c, AlarmAlici::class.java).setAction("CAL")
            .putExtra("baslik", baslik).putExtra("metin", metin).putExtra("id", kod)
        return PendingIntent.getBroadcast(c, 1000 + kod, i, PI)
    }

    private fun kur(c: Context, am: AlarmManager, zaman: Long, p: PendingIntent) {
        val ac = PendingIntent.getActivity(c, 1, Intent(c, MainActivity::class.java), PI)
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms())
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, p)
            else
                am.setAlarmClock(AlarmManager.AlarmClockInfo(zaman, ac), p)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, p)
        }
    }

    fun planla(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        val p = prefs(c)
        val eski = p.getInt("adet", 0)
        for (i in 0 until eski) am.cancel(alarmIntent(c, i, "", ""))
        val dizi = try { JSONArray(p.getString("liste", "[]")) } catch (e: Exception) { JSONArray() }
        val simdi = System.currentTimeMillis()
        var n = 0
        for (i in 0 until dizi.length()) {
            if (n >= 80) break
            val o = dizi.optJSONObject(i) ?: continue
            val t = o.optLong("t", 0L)
            if (t <= simdi + 3000) continue
            kur(c, am, t, alarmIntent(c, n, o.optString("baslik", o.optString("title", "Vardiya")), o.optString("metin", o.optString("body", ""))))
            n++
        }
        p.edit().putInt("adet", n).apply()
    }

    fun ertele(c: Context, baslik: String, metin: String) {
        val am = c.getSystemService(AlarmManager::class.java)
        kur(c, am, System.currentTimeMillis() + 5 * 60_000L, alarmIntent(c, ERTELE_KOD, baslik, metin))
    }

    fun deneme(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        kur(c, am, System.currentTimeMillis() + 5_000L, alarmIntent(c, ERTELE_KOD + 1, "Deneme alarmı", "Mesai alarmın böyle çalacak"))
    }

    fun goster(c: Context, baslik: String, metin: String, id: Int) {
        kanal(c)
        val nm = c.getSystemService(NotificationManager::class.java)
        val ac = PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PI)
        val kapat = PendingIntent.getBroadcast(c, 5000 + id,
            Intent(c, AlarmAlici::class.java).setAction("KAPAT").putExtra("id", id), PI)
        val ert = PendingIntent.getBroadcast(c, 7000 + id,
            Intent(c, AlarmAlici::class.java).setAction("ERTELE").putExtra("id", id)
                .putExtra("baslik", baslik).putExtra("metin", metin), PI)
        val b = Notification.Builder(c, KANAL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(baslik)
            .setContentText(metin)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(ac)
            .setFullScreenIntent(ac, true)
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null as Icon?, "Kapat", kapat).build())
            .addAction(Notification.Action.Builder(null as Icon?, "5 dk ertele", ert).build())
        val n = b.build()
        n.flags = n.flags or Notification.FLAG_INSISTENT
        nm.notify(3000 + id, n)
    }
}

class AlarmAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getIntExtra("id", 0)
        val baslik = i.getStringExtra("baslik") ?: "Vardiya"
        val metin = i.getStringExtra("metin") ?: ""
        val nm = c.getSystemService(NotificationManager::class.java)
        when (i.action) {
            "KAPAT" -> nm.cancel(3000 + id)
            "ERTELE" -> { nm.cancel(3000 + id); Alarmlar.ertele(c, baslik, metin) }
            else -> Alarmlar.goster(c, baslik, metin, id)
        }
    }
}

class AcilisAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { Alarmlar.planla(c) }
}
