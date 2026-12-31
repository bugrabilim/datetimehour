import ActivityKit
import AppIntents
import Foundation

/// Kilit ekranında ve Dynamic Island'da hava durumu (4 Kasım 2026, sahibin isteği: canlı saatin yerine; saat zaten
/// telefonun kendisinde var). Uygulama ve widget hedefinde ortak: açık/kapalı bilgisi ve son hava özeti App Group'ta
/// durur ki etkinlikteki kapat düğmesi ve Denetim Merkezi düğmesi (widget uzantısında çizilir) de okuyabilsin.
/// Veri uygulamada WeatherKit'ten alınır (LiveActivities.refreshWeather); etkinlik uygulama açıldıkça ve arka plan
/// yenilemesinde güncellenir. iOS etkinliği en çok 8 saat açık tutar, uygulama açılınca yeniden başlar.
enum LiveWeather {
    static let key = "live.weather"
    private static let snapKey = "live.weather.snap"
    private static var group: UserDefaults? { UserDefaults(suiteName: "group.tr.bumba.time") }

    /// Dinamik Ada anahtarı (29 Aralık 2026, patronun isteği); kaydı yoksa kilit ekranının seçimini izler
    static let islandKey = "live.weather.island"

    /// Kilit ekranı anahtarı. Kayıt yoksa kapalı; hava sayfasına ilk girişte açılır (WeatherView)
    static var lockOn: Bool { group?.bool(forKey: key) ?? UserDefaults.standard.bool(forKey: key) }

    static var islandOn: Bool {
        if let g = group, g.object(forKey: islandKey) != nil { return g.bool(forKey: islandKey) }
        if UserDefaults.standard.object(forKey: islandKey) != nil { return UserDefaults.standard.bool(forKey: islandKey) }
        return lockOn || UserDefaults.standard.bool(forKey: "live.prayer")
    }

    /// Etkinlik açık mı (kilit ekranı ya da Dinamik Ada)
    static var isOn: Bool { lockOn || islandOn }

    /// Kişi bir kez seçti mi (seçmediyse hava sayfasına ilk girişte açılır)
    static var isSet: Bool { group?.object(forKey: key) != nil || UserDefaults.standard.object(forKey: key) != nil }

    /// İkisi birden (Denetim Merkezi düğmesi, hava sayfasına ilk giriş)
    static func setOn(_ on: Bool) {
        if on { UserDefaults.standard.set(false, forKey: "live.prayer") }
        for k in [key, islandKey] {
            group?.set(on, forKey: k)
            UserDefaults.standard.set(on, forKey: k)
        }
    }

    /// Tek anahtar (kilit ekranı ya da Dinamik Ada); öbürünün kaydı yoksa eski değeri yazılır
    static func set(_ on: Bool, key k: String) {
        let lock = lockOn, island = islandOn
        // Kilit ekranında tek gösterim: hava açılınca sıradaki vakit kapanır (31 Aralık 2026, patronun isteği)
        if on && k == key { UserDefaults.standard.set(false, forKey: "live.prayer") }
        for d in [group, UserDefaults.standard].compactMap({ $0 }) {
            d.set(lock, forKey: key)
            d.set(island, forKey: islandKey)
            d.set(on, forKey: k)
        }
    }

    /// Son hava özeti (yazılar uygulamanın dilinde hazırlanır)
    struct Snapshot: Codable, Equatable {
        var value: String
        var symbol: String
        var title: String
        var detail: String
        var at: Date
    }

    static func snapshot() -> Snapshot? {
        guard let data = group?.data(forKey: snapKey) else { return nil }
        return try? JSONDecoder().decode(Snapshot.self, from: data)
    }

    static func save(_ s: Snapshot) {
        if let data = try? JSONEncoder().encode(s) { group?.set(data, forKey: snapKey) }
    }

    static let attributes = SaatActivityAttributes(kind: "weather", id: "weather")

    static func state(_ s: Snapshot) -> SaatActivityAttributes.ContentState {
        .init(date: s.at, start: s.at, title: s.title, subtitle: s.detail, value: s.value, symbol: s.symbol,
              lock: lockOn, island: islandOn)
    }

    /// İki saatten eski veri soluk gösterilir
    static func staleDate(_ s: Snapshot) -> Date { s.at.addingTimeInterval(2 * 3600) }

    /// Denetim Merkezi düğmesinin türü (uygulamada değişince düğme yenilenir)
    static let controlKind = "tr.bumba.time.control.liveWeather"

    /// Güncel havayı alıp etkinliği kuran işlev: uygulama verir (SaatTarihApp init; WeatherKit yalnız uygulamada).
    /// Denetim Merkezi düğmesi uygulamayı arka planda başlattığında da kurulur.
    static var refresher: (() async -> Void)?

    /// Aç/kapa: kapatınca etkinlik hemen kalkar; açınca güncel hava alınır, alınamazsa son özetle başlar
    static func apply(_ value: Bool, key k: String? = nil) async {
        if let k { set(value, key: k) } else { setOn(value) }
        let on = isOn
        // Etkinliği yalnız uygulama başlatıp kapatabilir (düğmelerin niyetleri LiveActivityIntent olduğu için
        // uygulamanın sürecinde çalışır); widget uzantısında derlenen kopyada bu kısım yok
        #if !WIDGET_EXTENSION
        let current = Activity<SaatActivityAttributes>.activities.filter { $0.attributes.kind == "weather" }
        if on {
            if let refresher {
                await refresher()
                return
            }
            guard current.isEmpty, let s = snapshot(), ActivityAuthorizationInfo().areActivitiesEnabled else { return }
            _ = try? Activity.request(attributes: attributes,
                                      content: ActivityContent(state: state(s), staleDate: staleDate(s)), pushType: nil)
        } else {
            for a in current { await a.end(nil, dismissalPolicy: .immediate) }
        }
        #endif
    }
}

/// Denetim Merkezi'ndeki aç/kapa düğmesi (iOS 18)
@available(iOS 18.0, *)
struct LiveWeatherToggleIntent: SetValueIntent, LiveActivityIntent {
    static let title: LocalizedStringResource = "live.weather.control"
    static let isDiscoverable = false

    @Parameter(title: "live.weather.control")
    var value: Bool

    init() {}

    func perform() async throws -> some IntentResult {
        await LiveWeather.apply(value)
        return .result()
    }
}
