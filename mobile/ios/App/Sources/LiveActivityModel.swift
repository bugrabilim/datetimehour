import ActivityKit
import Foundation

/// Live Activity / Dynamic Island (rakip analizi #2): zamanlayıcı, pomodoro, kronometre, sıradaki namaz vakti
/// (Ramazan'da iftar ve sahur), gün doğumu/batımı ve hava durumu (4 Kasım 2026; canlı saatin yerine). Uygulama ve
/// widget hedefinde ortak; görünüm Widget/Sources/LiveActivityWidget.swift, kurulum App/Sources/LiveActivities.swift. Yazılar uygulamada (uygulamanın dilinde) hazırlanıp duruma konur.
struct SaatActivityAttributes: ActivityAttributes {
    struct ContentState: Codable, Hashable {
        /// Geri sayımın bittiği an; kronometrede saymaya başladığı an (duraklamalar düşülmüş)
        var date: Date
        /// İlerleme çubuğunun başı (geri sayımda)
        var start: Date
        var title: String
        var subtitle: String
        /// Hava durumunda sağdaki değer ("18°") ve WeatherKit simgesinin adı; diğer türlerde boş
        var value: String? = nil
        var symbol: String? = nil
        /// Kilit ekranında ve Dinamik Ada'da gösterilsin mi (29 Aralık 2026, patronun isteği: ayrı anahtarlar; nil = evet)
        var lock: Bool? = nil
        var island: Bool? = nil

        /// Sıradaki vakit geçince gösterilecek sonraki vakitler (29 Aralık 2026, patronun bildirimi: uygulama açılmayınca
        /// sayaç 0:00'da kalıyordu). Görünüm her çizimde geçmiş vakti atlar; etkinlik her vakitte bayatlayıp yeniden çizilir.
        var later: [Step]? = nil
        /// Hava kartının altındaki sıradaki vakit satırı (29 Aralık 2026, patronun kararı soru 28: vakit ayrı kart değil,
        /// hava kartında tek satır, geri sayım yok); görünüm her çizimde geçmiş vakti atlar
        var prayers: [Step]? = nil

        struct Step: Codable, Hashable {
            var date: Date
            var title: String
            var subtitle: String
            var value: String? = nil
        }

        /// Hava kartındaki vakit satırı: şu andan sonraki ilk vakit ("Akşam 17:52")
        func prayerLine(_ now: Date = Date()) -> String? {
            prayers?.first(where: { $0.date > now })?.title
        }

        /// Şu an gösterilecek durum: sayaç bitmişse listedeki ilk gelecek vakte geçer
        func current(_ now: Date = Date()) -> ContentState {
            guard date <= now, let steps = later, let i = steps.firstIndex(where: { $0.date > now }) else { return self }
            var s = self
            s.start = i > 0 ? steps[i - 1].date : date
            s.date = steps[i].date
            s.title = steps[i].title
            s.subtitle = steps[i].subtitle
            s.value = steps[i].value
            s.later = Array(steps[(i + 1)...])
            return s
        }

        var showLock: Bool { lock ?? true }
        var showIsland: Bool { island ?? true }
    }

    /// "timer", "pomodoro", "stopwatch", "prayer", "sun", "weather", "clock"
    var kind: String
    /// Etkinliğin kimliği (zamanlayıcıda zamanlayıcının kimliği, diğerlerinde tür adı)
    var id: String

    /// Kronometre ileri sayar
    var countsUp: Bool { kind == "stopwatch" || kind == "clock" }

    /// Süre yerine sabit değer gösterir (hava durumu)
    var isWeather: Bool { kind == "weather" }

    /// Geri sayım yok, sağda yalnız vaktin saati (29 Aralık 2026, patronun kararı soru 28)
    var isPrayer: Bool { kind == "prayer" }

    var symbol: String {
        switch kind {
        case "pomodoro": return "brain.head.profile"
        case "stopwatch": return "stopwatch"
        case "prayer": return "moon.stars"
        case "weather": return "cloud.sun.fill"
        case "sun": return "sun.horizon"
        case "clock": return "clock"
        default: return "timer"
        }
    }
}
