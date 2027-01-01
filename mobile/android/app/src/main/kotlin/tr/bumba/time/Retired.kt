package tr.bumba.time

import android.content.Context

/**
 * Kaldırılan özelliklerin kalıntılarını temizler (28 Aralık 2026, patronun isteği: zamanlayıcı ve aralık antrenmanı,
 * Mevsimler ile Ay/gece gökyüzü/fotoğraf ışığı bildirimleri, güneş sayacı). Uygulama ve telefon açılınca bir kez çalışır.
 */
object Retired {
    fun cleanup(c: Context) {
        val sp = Prefs.store
        // Takvim seçenekleri (1 Ocak 2027, patronun isteği): hicri günler ve hicri aylar tek seçim, varsayılan kapalı; hafta
        // numarası varsayılan açık; Ay evresi, saat değişimi ve etkinlik adı seçenekleri kalktı. Bir kez uygulanır.
        if (!sp.getBoolean("cal.v3", false)) {
            sp.edit().putBoolean("cal.hijri", false).putBoolean("cal.weekNo", true)
                .remove("cal.hijriNav").remove("cal.hijriNav.v2").remove("cal.moon").remove("cal.dst").remove("cal.names")
                .putBoolean("cal.v3", true).apply()
            CalView.hijri = false; CalView.week = true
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
