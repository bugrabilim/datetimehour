package tr.bumba.time

import android.app.Application

class SaatTarihApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Strings.init(this)
        Prefs.init(this)
        Account.init(this) // uygulamalardaki hesap (isteğe bağlı; oturum anahtarı şifreli, yedeğe girmez)
        AccountSync.init(this) // girişliyken kayıtlar ve rozetler hesapla eşitlenir
        AccentPalette.initDynamic(this)
        AppData.init(this)
        WearSync.init(this) // Wear OS saatine sıradaki alarm ve geri sayımlar
        // Araçlar: alarmlar ve süren zamanlayıcı/pomodoro yeniden kurulur (uygulama zorla durdurulmuş olabilir)
        runCatching { AlarmScheduler.restoreAll(this) }
        // Vakit bildirimleri: kanallar ve plan (her açılışta baştan kurulur, iOS'taki gibi)
        PrayerNotifier.start(this)
    }
}
