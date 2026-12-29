import SwiftUI
import UIKit
import SaatCore
import WeatherKit

/// Saat ekranında saatin altında görünebilecek alanlar. Seçim ve sıra "homeItems" anahtarında:
/// bütün alanlar sırayla, kapalı olanın başında "-" ("date,week,next,-prayers,…").
enum HomeItem: String, CaseIterable, Identifiable {
    case date, week, hijri, next, prayers, upcoming, world, weather, sun, globe, battery, alarm, month
    /// Haftalık hava; "week" eski hafta numarası alanının anahtarı olduğu için "week-wx" (28 Aralık 2026)
    case weekWeather = "week-wx"

    var id: String { rawValue }
    var title: String { self == .weekWeather ? L("home.item.week") : L("home.item.\(rawValue)") }

    var icon: String {
        switch self {
        case .date: return "calendar"
        case .week: return "number"
        case .hijri: return "moon"
        case .next: return "hourglass"
        case .prayers: return "moon.stars"
        case .upcoming: return "star"
        case .world: return "globe"
        case .weather: return "cloud.sun"
        case .sun: return "sunrise"
        case .globe: return "globe.europe.africa"
        case .battery: return "battery.75percent"
        case .alarm: return "alarm"
        case .month: return "calendar"
        case .weekWeather: return "umbrella"
        }
    }

    /// İki tonlu simgenin adı ve konu rengi (8 Kasım 2026, DUOTONE.md; Saat ekranını düzenle satırları)
    var duo: String {
        switch self {
        case .date: return "calendar"
        case .week: return "numbers"
        case .hijri: return "star_crescent"
        case .next: return "hourglass"
        case .prayers: return "mosque"
        case .upcoming: return "star"
        case .world: return "globe"
        case .weather: return "sun_cloud"
        case .sun: return "sunrise"
        case .globe: return "globe"
        case .battery: return "battery"
        case .alarm: return "alarm"
        case .month: return "leafcal"
        case .weekWeather: return "umbrella"
        }
    }

    var tint: Color {
        switch self {
        case .date, .week, .hijri, .upcoming, .month: return Theme.sage
        case .next, .prayers: return Theme.gold
        case .world, .weather, .sun, .globe, .weekWeather: return Theme.sky
        case .battery, .alarm: return Theme.terra
        }
    }

    /// Dönen dünya varsayılan olarak açık (18 Ekim 2026, sahibin isteği); "Düzenle" ile kapatılabilir
    static let defaultRaw = "-date,-next,-prayers,-weather,-world,-upcoming,-alarm,-month,-week-wx" // varsayılan: yalnız saat (30 Ekim 2026)
    /// 25 Aralık 2026 sadeleştirmesi (Android ile aynı yedi alan): hafta, hicri, Güneş, dönen dünya ve pil kalktı
    static let shown: [HomeItem] = [.date, .next, .prayers, .weather, .world, .upcoming, .alarm, .month, .weekWeather]
}

struct HomeLayout {
    var order: [HomeItem]
    var enabled: Set<HomeItem>

    init(raw: String) {
        var order: [HomeItem] = []
        var enabled = Set<HomeItem>()
        for part in raw.split(separator: ",") {
            let off = part.hasPrefix("-")
            guard let item = HomeItem(rawValue: String(off ? part.dropFirst() : part)), HomeItem.shown.contains(item),
                  !order.contains(item) else { continue }
            order.append(item)
            if !off { enabled.insert(item) }
        }
        // sonradan eklenen alanlar sona; varsayılanda açıksa açık gelir
        let added = HomeItem.shown.filter { !order.contains($0) }
        if !added.isEmpty {
            let defaults = HomeLayout(raw: HomeItem.defaultRaw).enabled
            enabled.formUnion(added.filter(defaults.contains))
            order += added
        }
        self.order = order
        self.enabled = enabled
    }

    var raw: String { order.map { (enabled.contains($0) ? "" : "-") + $0.rawValue }.joined(separator: ",") }
    var visible: [HomeItem] { order.filter(enabled.contains) }
}

/// Ayarlar › Saat ekranı: alanları aç/kapat, sürükleyerek sırala
struct HomeItemsView: View {
    @AppStorage("homeItems") private var raw = HomeItem.defaultRaw
    @AppStorage(FullscreenPhoto.onKey) private var slidesOn = false
    @AppStorage(FullscreenBackground.key) private var bgRaw = ""

    var body: some View {
        let layout = HomeLayout(raw: raw)
        List {
            Section {
                ForEach(layout.order) { item in
                    Toggle(isOn: Binding(
                        get: { layout.enabled.contains(item) },
                        set: { on in
                            var l = HomeLayout(raw: raw)
                            if on { l.enabled.insert(item) } else { l.enabled.remove(item) }
                            raw = l.raw
                            BadgeStore.shared.hit(.duzenle)
                        }
                    )) {
                        BoxLabel(item.title, duo: item.duo, tint: item.tint)
                    }
                    .tint(Theme.accent)
                }
                .onMove { from, to in
                    var l = HomeLayout(raw: raw)
                    l.order.move(fromOffsets: from, toOffset: to)
                    raw = l.raw
                }
            }
            // Fotoğraf slaytı (29 Aralık 2026, patronun isteği): anahtar açılınca fotoğraf seçimi görünür; fotoğraflar saatin
            // altındaki boş alanda döner
            Section {
                Toggle(isOn: $slidesOn) { BoxLabel(L("look.slideshow"), duo: "camera", tint: Theme.accent) }
                    .tint(Theme.accent)
            }
            if slidesOn { PhotoSlidesSections() }
            // Arka planda hava durumu ve yatayda saatin yanı (29 Aralık 2026, patronun isteği: görünümden Düzenle'ye, açıklamasız)
            Section {
                Toggle(isOn: Binding(get: { FullscreenBackground.of(bgRaw) == .weather },
                                     set: { bgRaw = ($0 ? FullscreenBackground.weather : .plain).rawValue })) {
                    BoxLabel(L("look.bgWeather"), duo: "cloud", tint: Theme.accent)
                }
                .tint(Theme.accent)
            }
            Section { FsDuoPicker() }
            Section {
                Button(L("world.reset")) { raw = HomeItem.defaultRaw }
                    .tint(Theme.accent)
            }
        }
        .themedBackground()
        .environment(\.editMode, .constant(.active))
        .navigationTitle(L("home.customize"))
        .navigationBarTitleDisplayMode(.large)
    }
}

/// Saat ekranındaki bir alan; dokununca ilgili sayfa açılır
struct HomeItemView: View {
    let item: HomeItem
    let now: Date
    let place: AppPlace
    /// Dönen dünyanın yüksekliği (saat ekranı kalan boşluğa göre verir)
    var globeHeight: CGFloat = 300
    /// Sayfa açıldıktan sonra (tam ekran saat kendini kapatır)
    var opened: () -> Void = {}

    var body: some View {
        // Button değil: hava kartındaki Apple yasal bağlantısı kendi dokunuşunu alabilsin
        content
            .contentShape(Rectangle())
            .onTapGesture {
                Router.shared.open(item)
                opened()
            }
            .accessibilityAddTraits(.isButton)
    }

    @ViewBuilder
    private var content: some View {
        switch item {
        case .date:
            Text(Fmt.longDate(now))
                .font(.title3.weight(.semibold))
                .foregroundStyle(Theme.text)
        case .week:
            let today = CalendarDay(now)
            Text(T("clock.weekDay", today.isoWeek.week, today.dayOfYear))
                .font(.subheadline)
                .foregroundStyle(Theme.muted)
        case .hijri:
            // Hicri tarih (Diyanet takvimi); tablo dışında boş
            if let h = Hijri.date(now) {
                Text(h.text)
                    .font(.subheadline)
                    .foregroundStyle(Theme.muted)
            }
        case .next:
            NextPrayerCard(now: now, place: place)
        case .prayers:
            TodayPrayersCard(now: now, place: place)
        case .upcoming:
            UpcomingDayCard(now: now)
        case .world:
            WorldMiniCard(now: now)
        case .weather:
            WeatherMiniCard(place: place)
        case .sun:
            SunCard(now: now, place: place)
        case .globe:
            GlobeView(interactive: false)
                .allowsHitTesting(false)
                .frame(height: globeHeight)
                .clipShape(RoundedRectangle(cornerRadius: 16))
                .overlay(alignment: .topLeading) {
                    AppleWeatherMark(compact: true, onDark: true).padding(10) // WeatherKit işareti, tıklanabilir
                }
        case .battery:
            BatteryLine()
        case .alarm:
            NextAlarmCard(now: now)
        case .month:
            MonthPart(now: now, width: min(UIScreen.main.bounds.width - 72, 420))
                .frame(maxWidth: .infinity)
                .card()
        case .weekWeather:
            WeatherPart(kind: .week, place: place, size: 380, alignment: .leading)
                .frame(maxWidth: .infinity, alignment: .leading)
                .card()
        }
    }
}

/// Pil düzeyi (rakip analizi #23); simülatörde ve bilinmiyorsa görünmez
private struct BatteryLine: View {
    var body: some View {
        let dev = UIDevice.current
        let _ = { dev.isBatteryMonitoringEnabled = true }()
        if dev.batteryLevel >= 0 {
            let charging = dev.batteryState == .charging || dev.batteryState == .full
            let pct = Int((dev.batteryLevel * 100).rounded())
            Label(Fmt.percent(pct) + (charging ? " · " + L("home.charging") : ""),
                  systemImage: charging ? "battery.100percent.bolt" : pct <= 20 ? "battery.25percent" : "battery.75percent")
                .font(.subheadline.monospacedDigit())
                .foregroundStyle(pct <= 20 && !charging ? Theme.accent : Theme.muted)
                .environment(\.layoutDirection, .leftToRight)
        }
    }
}

/// Uygulamada kurulu sıradaki alarm (rakip analizi #23)
private struct NextAlarmCard: View {
    let now: Date

    var body: some View {
        let next = AlarmItem.load().filter(\.enabled).compactMap { a in a.next(after: now).map { (a, $0) } }.min { $0.1 < $1.1 }
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(L("home.item.alarm")).font(.caption.weight(.semibold)).foregroundStyle(Theme.accent)
                if let n = next {
                    Text(Fmt.time(n.1) + (n.0.label.isEmpty ? "" : " · " + n.0.label)).font(.headline).foregroundStyle(Theme.text)
                } else {
                    Text(L("home.alarmNone")).font(.subheadline).foregroundStyle(Theme.muted)
                }
            }
            Spacer()
            if let n = next {
                Text(Fmt.hm(seconds: Int(n.1.timeIntervalSince(now))))
                    .font(.subheadline.weight(.semibold).monospacedDigit())
                    .foregroundStyle(Theme.accent)
            }
        }
        .card()
    }
}

/// Seçili ilin sıradaki vakti ve kalan süre
struct NextPrayerCard: View {
    let now: Date
    let place: AppPlace

    var body: some View {
        if let next = place.schedule.next(after: now) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(L("home.item.next"))
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(Theme.accent)
                    Text("\(next.prayer.localizedName) \(place.hm(next.at))")
                        .font(.headline)
                        .foregroundStyle(Theme.text)
                }
                Spacer()
                Text(Fmt.countdown(Int(next.at.timeIntervalSince(now).rounded(.up))))
                    .font(.title3.weight(.semibold).monospacedDigit())
                    .foregroundStyle(Theme.accent)
                    .environment(\.layoutDirection, .leftToRight)
            }
            .card()
        }
    }
}

/// Bugünün altı vakti tek satırda; sıradaki vurgulu
private struct TodayPrayersCard: View {
    let now: Date
    let place: AppPlace

    var body: some View {
        let schedule = place.schedule
        let entries = schedule.entries(on: now)
        let next = schedule.next(after: now)
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 4) {
                ForEach(entries) { e in
                    let isNext = e.prayer == next?.prayer && Calendar.current.isDate(e.at, inSameDayAs: next?.at ?? .distantPast)
                    VStack(spacing: 2) {
                        Text(e.prayer.localizedName)
                            .font(.caption2)
                            .lineLimit(1)
                            .minimumScaleFactor(0.6)
                        Text(place.hm(e.at))
                            .font(.subheadline.weight(.semibold).monospacedDigit())
                            .environment(\.layoutDirection, .leftToRight)
                    }
                    .foregroundStyle(isNext ? Theme.accent : Theme.text)
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .card()
    }
}

/// Yaklaşan ilk özel gün (resmî tatil, dini gün…)
private struct UpcomingDayCard: View {
    let now: Date

    var body: some View {
        let today = CalendarDay(now, timeZone: PrayerSchedule.zone)
        if let e = calUpcoming(from: today, limit: 1).first, let day = e.day {
            HStack(spacing: 10) {
                Circle().fill(e.color).frame(width: 10, height: 10)
                VStack(alignment: .leading, spacing: 2) {
                    Text(e.name).font(.headline).foregroundStyle(Theme.text)
                    Text(Fmt.longDate(day.noon(in: PrayerSchedule.zone), tz: PrayerSchedule.zone))
                        .font(.caption)
                        .foregroundStyle(Theme.muted)
                }
                Spacer()
                Text(relative(day, today))
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(Theme.accent)
            }
            .card()
        }
    }
}

/// Dünya saatleri listesinin ilk dört şehri
private struct WorldMiniCard: View {
    let now: Date
    @AppStorage("world") private var keysRaw = City.defaultKeys

    var body: some View {
        let cities = WorldEntry.list(keysRaw).prefix(4)
        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], alignment: .leading, spacing: 10) {
            ForEach(Array(cities)) { c in
                VStack(alignment: .leading, spacing: 0) {
                    Text(c.displayName).font(.caption).foregroundStyle(Theme.muted).lineLimit(1)
                    Text(Fmt.bare(now, tz: c.zone) + (Fmt.ampm(now, tz: c.zone).isEmpty ? "" : " " + Fmt.ampm(now, tz: c.zone)))
                        .font(.title3.weight(.semibold).monospacedDigit())
                        .foregroundStyle(Theme.text)
                        .environment(\.layoutDirection, .leftToRight)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .card()
    }
}

/// Seçili ilde şu anki hava (WeatherKit, 15 dk önbellek) ve Apple Hava Durumu işareti
private struct WeatherMiniCard: View {
    let place: AppPlace
    @State private var data: Weather?

    var body: some View {
        VStack(spacing: 8) {
            if let d = data {
                let c = d.currentWeather
                HStack(spacing: 12) {
                    WeatherIcon3D(symbol: c.symbolName, size: 40)
                    Text(c.condition.description).font(.subheadline).foregroundStyle(Theme.text)
                    Spacer()
                    VStack(alignment: .trailing, spacing: 2) {
                        Text(Self.temp(c.temperature))
                            .font(.title.weight(.semibold))
                            .foregroundStyle(Theme.text)
                        if let today = d.dailyForecast.first {
                            Text("↑\(Self.temp(today.highTemperature)) ↓\(Self.temp(today.lowTemperature))")
                                .font(.caption)
                                .foregroundStyle(Theme.muted)
                        }
                    }
                    .environment(\.layoutDirection, .leftToRight)
                }
                AppleWeatherMark(compact: true)
            } else {
                ProgressView().frame(maxWidth: .infinity)
            }
        }
        .card()
        .task(id: place.key) { data = try? await WeatherCache.weather(lat: place.lat, lon: place.lon) }
    }

    private static func temp(_ t: Measurement<UnitTemperature>) -> String {
        Units.temp(t)
    }
}

/// Güneşin doğuşu, batışı ve gün uzunluğu
private struct SunCard: View {
    let now: Date
    let place: AppPlace

    var body: some View {
        if let sun = SeasonsView.sun(place: place, now: now) {
            let len = Int(sun.set.timeIntervalSince(sun.rise) / 60)
            HStack {
                column(L("nature.sunrise"), place.hm(sun.rise), "sunrise")
                column(L("nature.sunset"), place.hm(sun.set), "sunset")
                column(L("nature.dayLength"), T("seasons.dayLengthValue", len / 60, len % 60), "sun.max")
            }
            .card()
        }
    }

    private func column(_ title: String, _ value: String, _ icon: String) -> some View {
        VStack(spacing: 4) {
            Image(systemName: icon).foregroundStyle(Theme.accent)
            Text(value).font(.subheadline.weight(.semibold).monospacedDigit()).foregroundStyle(Theme.text)
            Text(title).font(.caption2).foregroundStyle(Theme.muted).lineLimit(1).minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity)
    }
}
