import SwiftUI
import WidgetKit

/// Ana ekran ve kilit ekranı widget'ları. Vakit hesabı uygulamadakiyle aynı (SaatCore), internet gerekmez.
@main
struct SaatTarihWidgets: WidgetBundle {
    var body: some Widget {
        NextPrayerWidget()
        TodayPrayersWidget()
        AnalogClockWidget()
        DigitalClockWidget()
        ClockDateWidget()
        DualClockWidget()
        MoonWidget()
        SecondsClockWidget()
        WorldClockWidget()
        // 2. analiz #130, #136: 8 şehir, saat çakışması, dünya haritası, hazır süreler, odak
        World8Widget()
        OverlapWidget()
        WorldMapWidget()
        TimerPresetsWidget()
        FlipSecondsWidget()
        CountdownWidget()
        HijriWidget()
        ZikirWidget()
        StopwatchWidget()
        // 2. analiz K-4: yıl ilerlemesi, yazıyla tarih, gün doğumu/batımı, günün içeriği
        YearProgressWidget()
        WordsDateWidget()
        SunWidget()
        DailyContentWidget()
        // iOS 18'de aynı etkinlik Apple Watch'ın küçük düzeniyle de (akıllı yığın)
        if #available(iOSApplicationExtension 18.0, *) {
            SaatLiveActivityWatch()
        } else {
            SaatLiveActivity()
        }
        // Denetim Merkezi düğmeleri (iOS 18+)
        if #available(iOSApplicationExtension 18.0, *) {
            ClockControl()
            TimerControl()
            PrayerControl()
            LiveWeatherControl()
        }
    }
}
