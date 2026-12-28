package tr.bumba.time

import android.content.Context

/**
 * Kaldırılan özelliklerin kalıntılarını temizler (28 Aralık 2026, patronun isteği: zamanlayıcı ve aralık antrenmanı,
 * Mevsimler ile Ay/gece gökyüzü/fotoğraf ışığı bildirimleri, güneş sayacı). Uygulama ve telefon açılınca bir kez çalışır.
 */
object Retired {
    fun cleanup(c: Context) {
        val sp = Prefs.store
        if (sp.getBoolean("retired.v1", false)) return
        for (t in TimerItem.load()) AlarmScheduler.cancel(c, t.alarmId)
        TimerItem.save(emptyList())
        AlarmScheduler.cancel(c, "hiit")
        sp.edit().remove("hiit.start").remove("hiit.paused").putBoolean(LiveNotifications.SUN_KEY, false)
            .putBoolean("retired.v1", true).apply()
        HiitService.sync(c)
    }
}
