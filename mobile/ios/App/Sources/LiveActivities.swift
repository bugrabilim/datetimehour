import ActivityKit
import Foundation
import SaatCore
import SwiftUI
import UIKit
import WeatherKit
import WidgetKit

/// Live Activity kurulumu: kayıtlı durumdan (zamanlayıcılar, pomodoro, kronometre, "kilit ekranında sıradaki vakit",
/// gün doğumu/batımı, hava durumu)
/// istenen etkinlikler çıkarılır, telefondakilerle eşitlenir (yeni başlar, değişen güncellenir, bitenler kapanır).
/// Uygulama öne geldiğinde, arka plan yenilemesinde ve araçlarda durum değişince çağrılır. Etkinlik ancak uygulama
/// öndeyken başlatılabilir; sıradaki vakit uygulama açıldıkça ve arka plan yenilemesinde ileri taşınır.
@MainActor
enum LiveActivities {
    static let prayerKey = "live.prayer"
    /// Güneş sayacı (2. analiz #150): sıradaki gün doğumu ya da batımına kalan süre
    static let sunKey = "live.sun"
    /// Kilit ekranında ve Dynamic Island'da canlı saat (29 Aralık 2026, patronun isteği; varsayılan kapalı; saat ekranının
    /// "Daha fazla" penceresinde). 4 Kasım 2026'da kaldırılmıştı, isteğe bağlı olarak geri döndü.
    static let clockKey = "live.clock"
    /// Dinamik Ada'da saat (29 Aralık 2026, patronun isteği); kaydı yoksa kilit ekranının seçimini izler
    static let clockIslandKey = "live.clock.island"
    static var clockIsland: Bool {
        let d = UserDefaults.standard
        return d.object(forKey: clockIslandKey) != nil ? d.bool(forKey: clockIslandKey) : d.bool(forKey: clockKey)
    }

    private typealias Want = (attributes: SaatActivityAttributes, state: SaatActivityAttributes.ContentState, stale: Date?)

    static func sync(now: Date = Date()) {
        guard ActivityAuthorizationInfo().areActivitiesEnabled else { return }
        var wanted: [String: Want] = [:]
        // Zamanlayıcı ve güneş sayacı kalktı (28 Aralık 2026, patronun isteği)
        for w in [stopwatch(), prayer(now), weather(now), clock(now)].compactMap({ $0 }) { wanted[w.attributes.id] = w }
        // Kilit ekranında aynı anda tek gösterim: hava ya da sıradaki vakit; ikisi birbirini kapatır. Dinamik Ada'da yalnız
        // hava (31 Aralık 2026, patronun isteği; 29 Aralık'taki "hava kartında vakit satırı" kalktı)
        for a in Activity<SaatActivityAttributes>.activities where a.activityState == .active || a.activityState == .stale {
            if let w = wanted.removeValue(forKey: a.attributes.id), w.attributes.kind == a.attributes.kind {
                if a.content.state != w.state || a.activityState == .stale {
                    Task { await a.update(ActivityContent(state: w.state, staleDate: w.stale)) }
                }
            } else {
                Task { await a.end(nil, dismissalPolicy: .immediate) }
            }
        }
        for w in wanted.values {
            _ = try? Activity.request(attributes: w.attributes, content: ActivityContent(state: w.state, staleDate: w.stale), pushType: nil)
        }
    }

    /// Canlı saat: gece yarısından geçen süre sistemin sayacıyla akar (saat:dakika:saniye); gece yarısında eskir,
    /// uygulama açılınca yeni gün için yenilenir
    private static func clock(_ now: Date) -> Want? {
        // Kilit ekranında ve Dinamik Ada'da saat kalktı (31 Aralık 2026, patronun kararı: orada yalnız hava); açık kalmış
        // etkinlik bu yüzden ilk eşitlemede kapanır
        let lock = false, island = false
        guard lock || island else { return nil }
        let midnight = Calendar.current.startOfDay(for: now)
        return (SaatActivityAttributes(kind: "clock", id: "clock"),
                .init(date: midnight, start: midnight, title: Fmt.longDate(now), subtitle: "", lock: lock, island: island),
                midnight.addingTimeInterval(86_400))
    }

    /// Süren zamanlayıcılar (duraklatılan ve biten kapanır)
    private static func timers(_ now: Date) -> [Want] {
        let ms = Int64(now.timeIntervalSince1970 * 1000)
        return TimerItem.load().filter { $0.running && $0.end > ms }.map { t in
            let end = Date(timeIntervalSince1970: Double(t.end) / 1000)
            let name = t.name.trimmingCharacters(in: .whitespaces)
            return (SaatActivityAttributes(kind: "timer", id: t.id),
                    .init(date: end, start: end.addingTimeInterval(-Double(t.total) / 1000),
                          title: name.isEmpty ? L("tools.timer") : name, subtitle: Fmt.hm(seconds: Int(t.total / 1000))),
                    end)
        }
    }

    /// Hava durumu (LiveWeather): son özet; 12 saatten eskiyse gösterilmez (uygulama açılınca yenilenir)
    private static func weather(_ now: Date) -> Want? {
        guard LiveWeather.isOn, let s = LiveWeather.snapshot(), now.timeIntervalSince(s.at) < 12 * 3600 else { return nil }
        return (LiveWeather.attributes, LiveWeather.state(s), LiveWeather.staleDate(s))
    }

    /// Hava etkinliği açıksa seçili yerin güncel havası WeatherKit'ten alınır (WeatherCache: aynı yer 15 dk), özet
    /// uygulamanın dilinde yazılır ve etkinlik eşitlenir. Uygulama öne gelince, arka plan yenilemesinde ve aç/kapa
    /// düğmelerinde çağrılır.
    static func refreshWeather() async {
        guard LiveWeather.isOn else { sync(); return }
        let place = AppPlace.stored()
        if let w = try? await WeatherCache.weather(lat: place.lat, lon: place.lon) {
            let c = w.currentWeather
            var detail = place.name
            if let today = w.dailyForecast.first {
                detail += " · ↑\(Units.temp(today.highTemperature)) ↓\(Units.temp(today.lowTemperature))"
            }
            LiveWeather.save(.init(value: Units.temp(c.temperature),
                                   symbol: c.symbolName,
                                   title: c.condition.description, detail: detail, at: Date()))
        }
        sync()
    }

    /// Çalışan kronometre (duraklatılınca kapanır)
    private static func stopwatch() -> Want? {
        let d = UserDefaults.standard
        let start = d.double(forKey: "sw.start"), acc = d.double(forKey: "sw.acc")
        guard start > 0 else { return nil }
        let from = Date(timeIntervalSinceReferenceDate: start - acc)
        return (SaatActivityAttributes(kind: "stopwatch", id: "stopwatch"),
                .init(date: from, start: from, title: L("tools.hub.cards.stopwatch.name"), subtitle: "", island: false), nil)
    }

    /// Çalışan pomodoro aşaması
    private static func pomodoro(_ now: Date) -> Want? {
        let d = UserDefaults.standard
        let end = d.double(forKey: "pomo.end")
        guard end > now.timeIntervalSinceReferenceDate else { return nil }
        let phase = d.string(forKey: "pomo.phase") ?? "work"
        func val(_ k: String, _ def: Int) -> Int { d.object(forKey: k) == nil ? def : d.integer(forKey: k) }
        let minutes = phase == "work" ? val("pomo.work", 25) : phase == "short" ? val("pomo.short", 5) : val("pomo.long", 15)
        let at = Date(timeIntervalSinceReferenceDate: end)
        return (SaatActivityAttributes(kind: "pomodoro", id: "pomodoro"),
                .init(date: at, start: at.addingTimeInterval(-Double(minutes * 60)), title: L("tools.pomodoro.\(phase)"),
                      subtitle: T("tools.pomodoro.round", val("pomo.round", 1), val("pomo.rounds", 4))),
                at)
    }

    /// Sıradaki gün doğumu ya da batımı (bugün ve yarın; vakit düzeltmesi olmadan)
    private static func sun(_ now: Date) -> Want? {
        guard UserDefaults.standard.bool(forKey: sunKey) else { return nil }
        let place = AppPlace.stored()
        let days = [now, now.addingTimeInterval(86_400)].compactMap { SeasonsView.sun(place: place, now: $0) }
        let events = days.flatMap { [($0.rise, true), ($0.set, false)] }.filter { $0.0 > now }.sorted { $0.0 < $1.0 }
        guard let next = events.first else { return nil }
        let prev = days.flatMap { [$0.rise, $0.set] }.filter { $0 <= now }.max() ?? now.addingTimeInterval(-3600)
        return (SaatActivityAttributes(kind: "sun", id: "sun"),
                .init(date: next.0, start: prev, title: L(next.1 ? "nature.sunrise" : "nature.sunset") + " " + place.hm(next.0), subtitle: place.name),
                next.0.addingTimeInterval(60))
    }

    /// Sıradaki vakit (Ayarlar: Vakitler › "Kilit ekranında sıradaki vakit"); Ramazan'da akşam iftar, imsak sahur
    private static func prayer(_ now: Date) -> Want? {
        // Varsayılan kapalı (kilit ekranında varsayılan hava); açılınca kilit ekranındaki hava kapanır
        guard UserDefaults.standard.bool(forKey: prayerKey) else { return nil }
        let place = AppPlace.stored()
        guard let next = place.schedule.next(after: now) else { return nil }
        let yesterday = now.addingTimeInterval(-86_400)
        let prev = (place.schedule.entries(on: yesterday) + place.schedule.entries(on: now)).map(\.at).filter { $0 <= now }.max()
            ?? now.addingTimeInterval(-3600)
        // Önümüzdeki iki günün vakitleri: ilki sayaçta, kalanlar etkinliğe konur ki uygulama açılmasa da sayaç
        // vakit geçince sonrakine geçsin (29 Aralık 2026, patronun bildirimi: 0:00'da kalıyordu)
        let upcoming = (0...2).flatMap { place.schedule.entries(on: now.addingTimeInterval(Double($0) * 86_400)) }
            .filter { $0.at >= next.at }.prefix(10)
        func name(_ e: PrayerSchedule.Entry) -> String {
            let ramadan = CalendarData.shared.isRamadan(CalendarDay(e.at, timeZone: place.zone))
            return ramadan && e.prayer == .maghrib ? L("live.iftar")
                : ramadan && e.prayer == .fajr ? L("live.sahur") : e.prayer.localizedName
        }
        // Sıradaki 3 vakit (2. analiz #86): ilki başlıkta ve sayaçta, sonraki ikisi alt satırda
        let list = Array(upcoming)
        let steps = list.indices.map { i in
            SaatActivityAttributes.ContentState.Step(
                date: list[i].at, title: "\(name(list[i])) \(place.hm(list[i].at))",
                subtitle: ([place.name] + list.dropFirst(i + 1).prefix(2).map { "\($0.prayer.localizedName) \(place.hm($0.at))" })
                    .joined(separator: " · "), value: place.hm(list[i].at))
        }
        guard let first = steps.first else { return nil }
        // Bayatlama anı sıradaki vakit: sistem o anda etkinliği yeniden çizer, görünüm sonraki vakte geçer
        return (SaatActivityAttributes(kind: "prayer", id: "prayer"),
                .init(date: first.date, start: prev, title: first.title, subtitle: first.subtitle, value: first.value, island: false,
                      later: Array(steps.dropFirst())),
                first.date)
    }
}

/// Kilit ekranı / Dynamic Island hava etkinliğinin aç/kapa anahtarı (Hava sekmesinde ve Saat görünümünde; ayrıca
/// etkinliğin üstündeki × ve Denetim Merkezi düğmesi). Açınca güncel hava alınıp etkinlik başlar.
/// Saat ekranının "Daha fazla" penceresinde, açıklamasız (29 Aralık 2026, patronun isteği; Android'deki LiveWeatherSwitch)
struct LiveWeatherSwitchRow: View {
    var body: some View {
        VStack(spacing: 8) {
            LiveWeatherKeyRow(key: LiveWeather.key, title: L("live.weather.control"))
            // Dinamik Ada (29 Aralık 2026, patronun isteği)
            LiveWeatherKeyRow(key: LiveWeather.islandKey, title: L("live.weather.island"))
        }
    }
}

private struct LiveWeatherKeyRow: View {
    let key: String
    let title: String
    @State private var on = false

    private var stored: Bool { key == LiveWeather.key ? LiveWeather.lockOn : LiveWeather.islandOn }

    @State private var askOne = false

    var body: some View {
        LiveSwitchLabel(icon: "cloud", title: title, on: $on)
            .onAppear { on = stored }
            .onChange(of: on) { _, value in
                guard value != stored else { return }
                // Kilit ekranında tek gösterim: sıradaki vakit açıksa önce sorulur (1 Ocak 2027, patronun isteği)
                if value, key == LiveWeather.key, UserDefaults.standard.bool(forKey: LiveActivities.prayerKey) {
                    on = false; askOne = true; return
                }
                apply(value)
            }
            .liveOneAlert(isPresented: $askOne, toPrayer: false) { UserDefaults.standard.set(false, forKey: LiveActivities.prayerKey); on = true }
    }

    private func apply(_ value: Bool) {
                Task {
                    await LiveWeather.apply(value, key: key)
                    if #available(iOS 18.0, *) { ControlCenter.shared.reloadControls(ofKind: LiveWeather.controlKind) }
                }
    }
}

/// Kilit ekranında ve Dinamik Ada'da canlı saat anahtarları (29 Aralık 2026, patronun isteği; saat ekranının "Daha fazla" penceresinde)
struct LiveClockSwitchRow: View {
    @AppStorage(LiveActivities.clockKey) private var lock = false
    @State private var island = LiveActivities.clockIsland

    var body: some View {
        VStack(spacing: 8) {
            LiveSwitchLabel(icon: "clock", title: L("live.clock.control"), on: $lock)
                .onChange(of: lock) { _, _ in LiveActivities.sync() }
            LiveSwitchLabel(icon: "clock", title: L("live.clock.island"), on: $island)
                .onAppear { island = LiveActivities.clockIsland }
                .onChange(of: island) { _, value in
                    UserDefaults.standard.set(value, forKey: LiveActivities.clockIslandKey)
                    LiveActivities.sync()
                }
        }
    }
}

private struct LiveSwitchLabel: View {
    let icon: String
    let title: String
    @Binding var on: Bool

    var body: some View {
        Toggle(isOn: $on) {
            HStack(spacing: 12) {
                DuoIcon(name: icon, size: 24, color: Theme.accent)
                Text(title).foregroundStyle(Theme.text)
            }
        }
        .tint(Theme.accent)
        .padding(.horizontal, 14).padding(.vertical, 10)
        .background(Theme.surface2, in: RoundedRectangle(cornerRadius: 16))
    }
}

struct LiveWeatherToggle: View {
    var showNote = true
    @State private var on = LiveWeather.isOn

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Toggle(isOn: $on) {
                Label(L("live.weather.toggle"), systemImage: "lock.iphone")
            }
            .tint(Theme.accent)
            if showNote {
                Text(L("live.weather.note")).font(.footnote).foregroundStyle(Theme.muted)
            }
        }
        .onAppear { on = LiveWeather.isOn }
        .onChange(of: on) { _, value in
            guard value != LiveWeather.isOn else { return }
            Task {
                await LiveWeather.apply(value)
                if #available(iOS 18.0, *) { ControlCenter.shared.reloadControls(ofKind: LiveWeather.controlKind) }
            }
        }
    }
}

extension View {
    /// Kilit ekranında aynı anda yalnız biri (hava ya da sıradaki vakit): öbürü açıkken sorulur, "Değiştir" öbürünü kapatır
    /// (1 Ocak 2027, patronun isteği; Android'de LiveOneDialog)
    func liveOneAlert(isPresented: Binding<Bool>, toPrayer: Bool, onSwitch: @escaping () -> Void) -> some View {
        alert(L("live.one.title"), isPresented: isPresented) {
            Button(L("live.one.switch"), action: onSwitch)
            Button(L("common.cancel"), role: .cancel) {}
        } message: {
            Text(L(toPrayer ? "live.one.toPrayer" : "live.one.toWeather"))
        }
    }
}
