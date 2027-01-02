import UIKit
import Foundation

/// Kaldırılan özelliklerin kalıntılarını temizler (28 Aralık 2026, patronun isteği: zamanlayıcı ve aralık antrenmanı,
/// güneş sayacı). Uygulama açılınca bir kez çalışır; Android `Retired` ile aynı.
enum Retired {
    @MainActor static func cleanup() {
        let d = UserDefaults.standard
        // Saat görünümünden kalkanlar (29 Aralık 2026, patronun isteği): gece modu, saat boyutu, saniye hareketi, küçük
        // saniye, tık sesi, saatin altındaki metin, saatin hava zemini, fotoğraf ve havaya göre tam ekran zemini, uygulama simgesi
        if !d.bool(forKey: "retired.v2") {
            for k in [NightMode.key, "fs.scale", SecondsMotion.key, "secSmall", TickSound.key, "fs.text", "fs.banner",
                      WeatherScene.clockKey] { d.removeObject(forKey: k) }
            if let bg = d.string(forKey: FullscreenBackground.key), bg != "plain" && bg != "weather" { d.removeObject(forKey: FullscreenBackground.key) }
            if UIApplication.shared.alternateIconName != nil { UIApplication.shared.setAlternateIconName(nil) }
            d.set(true, forKey: "retired.v2")
        }
        // Takvim seçenekleri (1 Ocak 2027, patronun isteği): hicri günler ve hicri aylar tek seçim, varsayılan kapalı; hafta numarası
        // varsayılan açık; Ay evresi, saat değişimi ve etkinlik adı seçenekleri kalktı. Bir kez uygulanır.
        if !d.bool(forKey: "cal.v3") {
            d.set(false, forKey: CalPrefs.hijriKey); d.set(true, forKey: "cal.weekNo")
            for k in ["cal.hijriNav", "cal.hijriNav.v2", "cal.moon", "cal.dst", "cal.names"] { d.removeObject(forKey: k) }
            d.set(true, forKey: "cal.v3")
        }
        // Kilit ekranında ve Dinamik Ada'da saat kalktı (31 Aralık 2026, patronun kararı)
        d.removeObject(forKey: LiveActivities.clockKey); d.removeObject(forKey: LiveActivities.clockIslandKey)
        // Kilit ekranında sıradaki vakit 2 Ocak 2027'de kalktı (patronun isteği): kilit ekranında yalnız hava
        d.removeObject(forKey: LiveActivities.prayerKey)
        guard !d.bool(forKey: "retired.v1") else { return }
        for t in TimerItem.load() { if let id = UUID(uuidString: t.id) { AlarmCenter.cancel(id: id) } }
        TimerItem.save([])
        if let id = UUID(uuidString: d.string(forKey: "hiit.alarm") ?? "") { AlarmCenter.cancel(id: id) }
        for k in ["hiit.start", "hiit.paused", "hiit.alarm"] { d.removeObject(forKey: k) }
        d.set(false, forKey: "live.sun")
        d.set(true, forKey: "retired.v1")
    }
}
