package tr.bumba.time

import android.content.Context

/**
 * Kaldırılan özelliklerin kalıntılarını temizler (28 Aralık 2026, patronun isteği: zamanlayıcı ve aralık antrenmanı,
 * Mevsimler ile Ay/gece gökyüzü/fotoğraf ışığı bildirimleri, güneş sayacı). Uygulama ve telefon açılınca bir kez çalışır.
 */
object Retired {
    fun cleanup(c: Context) {
        val sp = Prefs.store
        // "Hicri aylarla gez" varsayılan kapalı (1 Ocak 2027, patronun kararı): açık kalmış eski seçim bir kez kapanır
        if (!sp.getBoolean("cal.hijriNav.v2", false)) {
            sp.edit().putBoolean("cal.hijriNav", false).putBoolean("cal.hijriNav.v2", true).apply()
            CalView.hijriNav = false
        }
        if (sp.getBoolean("retired.v1", false)) return
        for (t in TimerItem.load()) AlarmScheduler.cancel(c, t.alarmId)
        TimerItem.save(emptyList())
        AlarmScheduler.cancel(c, "hiit")
        sp.edit().remove("hiit.start").remove("hiit.paused").putBoolean(LiveNotifications.SUN_KEY, false)
            .putBoolean("retired.v1", true).apply()
        HiitService.sync(c)
    }
}
