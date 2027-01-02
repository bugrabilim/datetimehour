import Foundation
import SaatCore
import WeatherKit

/// Günde iki genel bildirim (29 Aralık 2026, patronun kararı: "günde 2 bildirim yeterli, biri sabah biri akşam"; Android'deki
/// Digest ile aynı kural). Vakit, alarm, geri sayım, Cuma gibi kişinin kurduğu bildirimler bunun dışındadır.
///  - Sabah (varsayılan 07.30): bugünün havası, bugünün özel günleri, gün doğumu ve batımı. Eski sabah hava özeti ve 09.00
///    takvim bildirimi buna katıldı.
///  - Akşam (varsayılan 20.00): günün sözü (düşünür sözleri, quotes.json), yarının havası ve özel günü, o gecenin Ay olayı.
/// Uygulama 5 günden uzun açılmazsa bildirimler iki günde bire, 10 günden uzun açılmazsa haftada bire iner (`app.lastOpen`).
@MainActor
enum Digest {
    static let lastOpenKey = "app.lastOpen"
    static let morningKey = "notify.morning.time"
    static let eveningKey = "notify.evening.time"

    /// Sabahın saati (gece yarısından dakika; yoksa eski hava özetinin saati, o da yoksa 07.30)
    static var morningMinutes: Int {
        UserDefaults.standard.object(forKey: morningKey) as? Int ?? UserDefaults.standard.object(forKey: NotifyFeature.weatherTimeKey) as? Int ?? 450
    }
    static var eveningMinutes: Int { UserDefaults.standard.object(forKey: eveningKey) as? Int ?? 1200 }

    static func markOpened(_ day: CalendarDay = CalendarDay(Date())) {
        UserDefaults.standard.set(day.dayNumber, forKey: lastOpenKey)
    }

    /// Uygulama uzun süredir açılmadıysa o gün bildirim gönderilmez (5 gün: iki günde bir, 10 gün: haftada bir)
    static func allowed(_ day: CalendarDay) -> Bool {
        guard let last = UserDefaults.standard.object(forKey: lastOpenKey) as? Int else { return true }
        let idle = day.dayNumber - last
        func mod(_ n: Int) -> Int { ((day.dayNumber % n) + n) % n }
        if idle > 10 { return mod(7) == 0 }
        if idle > 5 { return mod(2) == 0 }
        return true
    }

    private static func names(_ day: CalendarDay) -> [String] {
        var seen = Set<String>()
        return calEvents(day).filter { !$0.type.hasPrefix("cal:") || $0.date == day.iso }.map(\.name).filter { seen.insert($0).inserted }
    }

    private static func weatherLine(_ d: DayWeather) -> String {
        let percent = FloatingPointFormatStyle<Double>.Percent(locale: AppLocale.locale).precision(.fractionLength(0))
        return T("notify.n.weatherBody", d.condition.description, Units.temp(d.highTemperature), Units.temp(d.lowTemperature),
                 d.precipitationChance.formatted(percent))
    }

    private static func fire(_ day: CalendarDay, _ minutes: Int, _ place: AppPlace) -> Date {
        day.noon(in: place.zone).addingTimeInterval(Double(minutes * 60 - 12 * 3600))
    }

    /// Sabah: başlık özel gün varsa onun adı, yoksa "Günaydın · yer"; gövdede hava, gün doğumu-batımı, tarih
    static func morning(place: AppPlace, now: Date, days: Int, weather w: Weather?) -> [PlannedNotification] {
        let today = CalendarDay(now, timeZone: place.zone)
        return (0..<days).compactMap { i in
            let day = today.adding(days: i)
            guard allowed(day) else { return nil }
            let at = fire(day, morningMinutes, place)
            guard at > now else { return nil }
            return morningOn(place: place, day: day, at: at, weather: w)
        }
    }

    static func morningOn(place: AppPlace, day: CalendarDay, at: Date, weather w: Weather?) -> PlannedNotification {
        let special = names(day)
        let wd = w?.dailyForecast.first { CalendarDay($0.date, timeZone: place.zone) == day }
        var lines: [String] = []
        if !special.isEmpty { lines.append(T("digest.morning", place.name)) }
        if let wd { lines.append(weatherLine(wd)) }
        if let s = SeasonsView.sun(place: place, now: day.noon(in: place.zone)) {
            lines.append(T("digest.sun", place.hm(s.rise), place.hm(s.set)))
        }
        lines.append(Fmt.day(day))
        if wd != nil { lines.append("\u{F8FF} Weather") }
        let title = special.isEmpty ? T("digest.morning", place.name) : special.joined(separator: " · ")
        return PlannedNotification(id: "\(FeatureNotifier.featurePrefix)morning-\(day.iso)", fireAt: at, title: title,
                                   body: lines.joined(separator: "\n"))
    }

    /// Akşam: başlık "İyi akşamlar · yer"; gövdede günün sözü ve yazarı, yarının havası, yarının özel günü, o gecenin Ay olayı
    static func evening(place: AppPlace, now: Date, days: Int, weather w: Weather?) -> [PlannedNotification] {
        let today = CalendarDay(now, timeZone: place.zone)
        return (0..<days).compactMap { i in
            let day = today.adding(days: i)
            guard allowed(day) else { return nil }
            let at = fire(day, eveningMinutes, place)
            guard at > now else { return nil }
            return eveningOn(place: place, day: day, at: at, weather: w)
        }
    }

    static func eveningOn(place: AppPlace, day: CalendarDay, at: Date, weather w: Weather?) -> PlannedNotification? {
        let tomorrow = day.adding(days: 1)
        var lines: [String] = []
        if let q = Quotes.on(day) { lines.append("“\(q.text)”\n— \(q.author)") }
        let a = w?.dailyForecast.first { CalendarDay($0.date, timeZone: place.zone) == day }
        let b = w?.dailyForecast.first { CalendarDay($0.date, timeZone: place.zone) == tomorrow }
        if let b { lines.append(T("digest.tomorrow", weatherLine(b))) }
        if let a, let b, let s = WeatherWords.tomorrowAlert(todayMax: a.highTemperature.converted(to: .celsius).value,
                                                           tomorrowMax: b.highTemperature.converted(to: .celsius).value) {
            lines.append(T(s.key, Units.delta(s.n)))
        }
        let special = names(tomorrow)
        if !special.isEmpty { lines.append(T("digest.tomorrow", special.joined(separator: " · "))) }
        // Bu gece (akşamdan ertesi akşama kadar) dolunay ya da yeni ay
        let ms = Int64(at.timeIntervalSince1970 * 1000)
        let m = Nature.moon(atMilliseconds: ms)
        let end = ms + 86_400_000
        if case let (t, k)? = [(m.nextFullMoon, "full"), (m.nextNewMoon, "new")].first(where: { $0.0 < end }) {
            lines.append(T("digest.tonight", "\(L("nature.phases.\(k)")) · \(place.hm(Date(timeIntervalSince1970: Double(t) / 1000)))"))
        }
        if b != nil { lines.append("\u{F8FF} Weather") }
        guard !lines.isEmpty else { return nil }
        return PlannedNotification(id: "\(FeatureNotifier.featurePrefix)evening-\(day.iso)", fireAt: at, title: T("digest.evening", place.name),
                                   body: lines.joined(separator: "\n"))
    }

    /// Bildirimler sayfasında satıra dokununca şu anki özet (1 Ocak 2027, patronun isteği)
    static func preview(evening: Bool) async -> PlannedNotification? {
        let place = AppPlace.stored()
        let now = Date()
        let w = try? await WeatherCache.weather(lat: place.lat, lon: place.lon)
        let day = CalendarDay(now, timeZone: place.zone)
        return evening ? eveningOn(place: place, day: day, at: now, weather: w) : morningOn(place: place, day: day, at: now, weather: w)
    }
}

/// Düşünür sözleri (quotes.json: dil → [[söz, yazar], …]; mobile/shared/religion/quotes.json'dan gen-religion.mjs)
enum Quotes {
    static let all: [String: [[String]]] = Bundle.main.url(forResource: "quotes", withExtension: "json")
        .flatMap { try? Data(contentsOf: $0) }.flatMap { try? JSONDecoder().decode([String: [[String]]].self, from: $0) } ?? [:]

    /// Günün sözü: (gün × 29) mod uzunluk, Android ile aynı sıra
    static func on(_ day: CalendarDay) -> (text: String, author: String)? {
        let list = all[AppLocale.code] ?? all["en"] ?? []
        guard !list.isEmpty else { return nil }
        let n = list.count
        let row = list[((day.dayNumber * 29) % n + n) % n]
        return row.count >= 2 ? (row[0], row[1]) : nil
    }
}
