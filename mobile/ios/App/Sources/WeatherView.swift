import SwiftUI
import CoreLocation
import WeatherKit
import SaatCore

/// Hava durumu: seçili konum için güncel, saatlik (24 saat) ve 7 günlük tahmin.
/// Sağlayıcı Apple WeatherKit (Apple Developer üyeliğinde ayda 500.000 çağrı dahil). Apple'ın şartı gereği
/// "Apple Hava Durumu" işareti ve yasal bilgiler bağlantısı ekranda gösterilir.
struct WeatherView: View {
    /// Kayıtlı yerler arasında sağa sola kaydırarak geçiş (1 Ocak 2027, patronun isteği): ilk sayfa seçili yer, sonra kayıtlı
    /// yerler; kayıtlı yer yoksa İstanbul (seçili yer İstanbul'sa Antalya). Seçili yeri değiştirmez, yalnız bu sayfada.
    @AppStorage(SavedPlaces.key) private var savedRaw = ""
    @State private var page = 0

    var body: some View {
        let current = PlaceModel.shared.place
        let places = WeatherPlaces.list(current, saved: savedRaw)
        TabView(selection: $page) {
            ForEach(Array(places.enumerated()), id: \.offset) { i, p in
                WeatherPage(place: p, index: i, count: places.count) { withAnimation { page = 0 } }.tag(i)
            }
        }
        .tabViewStyle(.page(indexDisplayMode: .never))
        .onChange(of: current.id) { _, _ in page = 0 }
    }
}

/// Hava sayfalarının listesi: seçili yer + kayıtlı yerler (aynı yer bir kez); kayıtlı yer yoksa İstanbul ya da Antalya
enum WeatherPlaces {
    private static func km(_ a: AppPlace, _ lat: Double, _ lon: Double) -> Double {
        CLLocation(latitude: a.lat, longitude: a.lon).distance(from: CLLocation(latitude: lat, longitude: lon)) / 1000
    }

    static func list(_ current: AppPlace, saved raw: String) -> [AppPlace] {
        var seen = Set<String>()
        let saved = raw.split(separator: "|").map { AppPlace.byID(String($0)) }
            .filter { km($0, current.lat, current.lon) >= 5 && seen.insert($0.id).inserted }
        if !saved.isEmpty { return [current] + saved }
        let ist = Province.find("istanbul")
        let inIstanbul = current.id == "istanbul" || current.id.hasPrefix("d:istanbul:") || km(current, ist.lat, ist.lon) < 60
        return [current, AppPlace(province: Province.find(inIstanbul ? "antalya" : "istanbul"))]
    }
}

/// Tek yerin hava sayfası
struct WeatherPage: View {
    let place: AppPlace
    let index: Int
    let count: Int
    let onHome: () -> Void
    /// Birim değişince yeniden çizilir
    @AppStorage("units") private var units = Units.systemDefault
    @State private var data: Weather?
    @State private var failed = false
    /// Kartları aşağı itecek boşluk ve ekran yüksekliği (üçüncü günün alt kenarı ekranın altına gelsin)
    @State private var gap: CGFloat = 0
    @State private var dailyOffset: CGFloat = 0
    @State private var hourlyH: CGFloat = 0
    @State private var spacerTop: CGFloat = 0

    private func updateGap() {
        guard dailyOffset > 0, viewH > 0 else { return }
        let hourly = hourlyH > 0 ? hourlyH + 18 : 0
        let want = min(max(0, viewH - (spacerTop + 18 + hourly + dailyOffset) - 6), viewH * 0.6)
        if abs(want - gap) > 1 { gap = want }
    }
    @State private var viewH: CGFloat = 0
    /// Paylaşım kartı (2. analiz #105)
    /// Gün ayrıntısı (2. analiz #107)
    @State private var openDay: Int?
    /// Kartların sırası (WeatherCards) ve sürüklerken üstünde durulan kart
    @AppStorage(WeatherCards.key) private var orderRaw = ""
    @AppStorage(WeatherCards.onKey) private var onRaw = ""
    @State private var dropTarget: String?
    @State private var editingCards = false
    @Environment(\.colorScheme) private var colorScheme

    private var zone: TimeZone { place.zone }
    /// Sayfanın zeminindeki hava sahnesi (veri geldiyse; 27 Aralık 2026, patronun isteği: hep açık, kapatma yok)
    private var pageScene: WeatherScene? { data.map { WeatherScene($0.currentWeather) } }

    var body: some View {
        ScrollView {
            VStack(spacing: 18) {
                // Başlık yok; konum sağ üstte, köşeden içeride (27 Aralık 2026, patronun isteği: bazı telefonlarda en köşeye
                // dokunulamıyor). Android'de de aynı yerde.
                HStack {
                    Spacer(minLength: 40)
                    if index == 0 { PlacePicker(font: .headline).lineLimit(1).frame(minHeight: 44) }
                    else {
                        Button(action: onHome) {
                            HStack(spacing: 6) { DuoIcon(name: "pin", size: 18, color: Theme.accent); Text(place.name).font(.headline) }
                                .foregroundStyle(Theme.accent).lineLimit(1).frame(minHeight: 44)
                        }.buttonStyle(.plain)
                    }
                }
                .padding(.trailing, 6).padding(.top, 4)
                // Sayfa noktaları: kaçıncı yerde olunduğu
                if count > 1 {
                    HStack(spacing: 6) {
                        ForEach(0..<count, id: \.self) { i in
                            Circle().fill(Theme.text.opacity(i == index ? 1 : 0.35)).frame(width: 7, height: 7)
                        }
                    }.padding(.top, -10).accessibilityHidden(true)
                }
                if let d = data {
                    current(d)
                    // Kartlar aşağıda (27 Aralık 2026, patronun isteği): kaydırmadan 10 günlük tahminin ilk üç günü ekranın
                    // altında görünür; yukarısı hava sahnesine kalır
                    Color.clear.frame(height: gap)
                        .background(GeometryReader { g in Color.clear.preference(key: SpacerTopKey.self, value: g.frame(in: .named("wxPage")).minY) })
                    // Kartlar kişinin sırasıyla (16 Kasım 2026, sahibin isteği): saatlik ve 10 günlük tahmin varsayılan olarak
                    // en üstte; bir kartı basılı tutup sürükleyerek ya da "Kartları sırala"dan yeri değişir
                    ForEach(WeatherCards.shown(orderRaw, onRaw), id: \.self) { id in
                        card(id, d, place)
                            .draggable(id) {
                                Text(WeatherCards.title(id)).font(.headline).padding(12)
                                    .background(Theme.surface, in: RoundedRectangle(cornerRadius: 14))
                            }
                            .dropDestination(for: String.self) { items, _ in
                                guard let from = items.first else { return false }
                                orderRaw = WeatherCards.move(orderRaw, from, before: id)
                                return true
                            } isTargeted: { on in dropTarget = on ? id : (dropTarget == id ? nil : dropTarget) }
                            .overlay {
                                if dropTarget == id {
                                    RoundedRectangle(cornerRadius: 22).stroke(Theme.accent, lineWidth: 2)
                                }
                            }
                    }
                    // En altta yalnız "Kartları sırala" düğmesi (27 Aralık 2026, patronun isteği; "Daha fazla" bölümü kalktı)
                    // Kartlarla aynı kâğıt zeminde (29 Aralık 2026, patronun isteği: renkli düğme hava zemininde güzel durmuyordu)
                    Button { editingCards = true } label: {
                        Label(L("common.more"), systemImage: "slider.horizontal.3")
                            .font(.body.weight(.medium)).foregroundStyle(Theme.text)
                            .frame(maxWidth: .infinity).frame(height: 52)
                            .background(Theme.surface, in: Capsule())
                            .shadow(color: .black.opacity(0.08), radius: 6, y: 2)
                    }
                    .buttonStyle(.plain)
                    // Apple Hava Durumu işareti aynı sayfanın en altında (27 Aralık 2026, patronun isteği; App Review 5.2.5:
                    // WeatherKit verisinin gösterildiği ekranda görünür olmalı)
                    AppleWeatherMark().padding(.top, 8)
                } else if failed {
                    Text(L("weather.error")).foregroundStyle(Theme.muted).multilineTextAlignment(.center)
                    Button(L("weather.retry")) { Task { await load(place) } }.tint(Theme.accent)
                } else {
                    ProgressView(L("weather.loading")).padding(.top, 40)
                }
            }
            .padding(16)
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
            .coordinateSpace(name: "wxPage")
            // Boşluk kartların sırasından bağımsız (29 Aralık 2026, patronun bildirimi: saatlik tahmin 10 günlüğün altına
            // alınınca büyük boşluk kalıyordu): saatlik kartın yüksekliği + 10 günlüğün üç günü ekranın altına sığacak kadar
            .onPreferenceChange(DailyAnchorKey.self) { dailyOffset = $0; updateGap() }
            .onPreferenceChange(HourlyHeightKey.self) { hourlyH = $0; updateGap() }
            .onPreferenceChange(SpacerTopKey.self) { spacerTop = $0; updateGap() }
        }
        .background(GeometryReader { g in Color.clear.onAppear { viewH = g.size.height }.onChange(of: g.size.height) { _, h in viewH = h; updateGap() } })
        // Hava neyse ekran öyle (4 Kasım 2026, sahibin isteği): canlandırma açıkken yağmur, kar, bulut bütün sayfada;
        // okunurluk için sahnenin üstünde hafif karartma, yazılar koyu temanın açık renkleri
        .background {
            if let scene = pageScene {
                ZStack {
                    AnimatedBackground(kind: .weather, scene: scene, showMark: false)
                    Color.black.opacity(0.22).ignoresSafeArea()
                }
            } else {
                AppBackdrop().ignoresSafeArea()
            }
        }
        .environment(\.colorScheme, pageScene != nil ? .dark : colorScheme)
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $editingCards) { WeatherCardsEditor(orderRaw: $orderRaw, onRaw: $onRaw) }
        .task(id: place.key) { await load(place) }
        .onAppear {
            WeatherCards.migrate(&orderRaw, &onRaw)
            // Kilit ekranında ve Dynamic Island'da hava varsayılan açık (27 Aralık 2026, patronun isteği): kişi hiç
            // seçmediyse sayfaya ilk girişte açılır (Live Activity izin istemez); kapatmak Saat görünümü'nden
            if !LiveWeather.isSet {
                // Kilit ekranında sıradaki vakit seçildiyse hava yalnız Dinamik Ada'da
                if UserDefaults.standard.bool(forKey: LiveActivities.prayerKey) {
                    Task { LiveWeather.set(false, key: LiveWeather.key); await LiveWeather.apply(true, key: LiveWeather.islandKey) }
                } else { Task { await LiveWeather.apply(true) } }
            }
        }
        .sheet(isPresented: Binding(get: { openDay != nil }, set: { if !$0 { openDay = nil } })) {
            if let d = data, let i = openDay, i < d.dailyForecast.count {
                DayDetailSheet(weather: d, day: d.dailyForecast[i], zone: zone)
            }
        }
        .refreshable { await load(place) }
    }

    private func load(_ p: AppPlace) async {
        failed = false
        do {
            data = try await WeatherCache.weather(lat: p.lat, lon: p.lon)
        } catch {
            failed = data == nil
        }
    }

    private func feelsLine(_ d: Weather) -> String {
        // Yalnız hissedilen (27 Aralık 2026, patronun isteği: en düşük/en yüksek kalktı)
        L("weather.feelsLike") + ": " + temp(d.currentWeather.apparentTemperature)
    }

    private func current(_ d: Weather) -> some View {
        let c = d.currentWeather
        // Apple Hava'daki düzen (27 Aralık 2026, patronun isteği): konum adı, büyük ince sıcaklık, hissedilen, en düşük ve
        // en yüksek; durum adı yazılmaz (zeminden ve simgelerden belli). Konum adına dokununca konum değişir.
        return VStack(spacing: 2) {
            Text(temp(c.temperature))
                .font(.system(size: 96, weight: .thin))
                .environment(\.layoutDirection, .leftToRight)
                .accessibilityLabel(c.condition.description + ", " + temp(c.temperature))
            // Yalnız hissedilen; alttaki özet kalktı (27 Aralık 2026, patronun isteği)
            Text(feelsLine(d)).font(.title3.weight(.medium)).lineLimit(1).minimumScaleFactor(0.7)
                .environment(\.layoutDirection, .leftToRight)
        }
        .frame(maxWidth: .infinity)
        .modifier(WeatherHero(scene: WeatherScene(c)))
    }

    @ViewBuilder
    private func card(_ id: String, _ d: Weather, _ place: AppPlace) -> some View {
        switch id {
        case "hourly": HourlyChartCard(weather: d, zone: zone)
            .background(GeometryReader { g in Color.clear.preference(key: HourlyHeightKey.self, value: g.size.height) })
        case "daily": daily(d).coordinateSpace(name: "wxDaily")
        // Resmî uyarılar (2. analiz #112; WeatherKit, kaynak varsa)
        case "details": details(d)
        case _ where WeatherTiles.ids.contains(id): WeatherTile(id: id, weather: d, zone: zone)
        // Hava kalitesi ve polen (2. analiz #111; Open-Meteo)
        case "air": AirCard(place: place)
        // Güneş yayı ve Ay (2. analiz #109)
        case "sun": SunMoonArc(now: Date(), place: place)
        case "moon": moonCard(place)
        case "report": WeatherReportCard(lat: place.lat, lon: place.lon)
        // Kilit ekranında ve Dynamic Island'da hava (4 Kasım 2026, sahibin isteği; kolay aç/kapa)
        default: EmptyView()
        }
    }

    private func pill(_ title: String, _ value: String, _ note: String? = nil) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).font(.caption).foregroundStyle(Theme.muted)
            Text(value).font(.headline).environment(\.layoutDirection, .leftToRight)
            if let note { Text(note).font(.caption).foregroundStyle(Theme.muted).lineLimit(2) }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// Ek ölçümler (2. analiz #106): rüzgâr yönü ve hamle, görüş, çiy noktası, bugünkü yağış, gün doğumu/batımı
    private func details(_ d: Weather) -> some View {
        let c = d.currentWeather
        let today = d.dailyForecast.first
        let dir = c.wind.direction.converted(to: .degrees).value
        let rain = d.hourlyForecast.first(where: { $0.date >= Date().addingTimeInterval(-3600) })?.precipitationChance ?? 0
        let compass = (0..<8).map { L("weather.compass.\($0)") }
        return VStack(alignment: .leading, spacing: 10) {
            SectionTitle(text: L("weather.details"))
            Grid(alignment: .leading, horizontalSpacing: 16, verticalSpacing: 10) {
                GridRow {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(L("weather.wind")).font(.caption).foregroundStyle(Theme.muted)
                        HStack(spacing: 6) {
                            // Ok rüzgârın gittiği yönü gösterir (gelen yön + 180°)
                            Image(systemName: "location.north.fill").rotationEffect(.degrees(dir + 180)).foregroundStyle(Theme.accent)
                            Text(Units.wind(c.wind.speed)).font(.headline).environment(\.layoutDirection, .leftToRight)
                        }
                        Text(T("weather.windFrom", compass[WeatherWords.compass8(dir)])).font(.caption).foregroundStyle(Theme.muted)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if let g = c.wind.gust { pill(L("weather.gusts"), Units.wind(g)) } else { Color.clear }
                }
                GridRow {
                    pill(L("weather.visibility"), Units.distance(c.visibility), L(WeatherWords.visibility(c.visibility.converted(to: .meters).value)))
                    pill(L("weather.dewPoint"), temp(c.dewPoint), L(WeatherWords.dew(c.dewPoint.converted(to: .celsius).value)))
                }
                GridRow {
                    pill(L("weather.precipitation"), today.map { Units.precip($0.precipitationAmount) } ?? "–")
                    pill(L("weather.rainChanceShort"), Fmt.percent(Int((rain * 100).rounded())))
                }
                GridRow {
                    pill(L("weather.sunrise"), today?.sun.sunrise.map { Fmt.time($0, tz: zone) } ?? "–")
                    pill(L("weather.sunset"), today?.sun.sunset.map { Fmt.time($0, tz: zone) } ?? "–")
                }
            }
        }
        .card()
    }

    /// Ay kartı (2. analiz #109): evre, aydınlık yüzde, yeni aya ve dolunaya kalan gün, doğuş/batış; dokununca Ay takvimi
    private func moonCard(_ place: AppPlace) -> some View {
        let now = Date()
        let moon = Nature.moon(at: now)
        let rs = place.moonRiseSet(CalendarDay(now, timeZone: place.zone))
        func days(_ ms: Int64) -> Int { max(0, Int((Double(ms) / 1000 - now.timeIntervalSince1970) / 86_400 + 0.5)) }
        return NavigationLink { MoonView() } label: {
            VStack(alignment: .leading, spacing: 8) {
                SectionTitle(text: L("nature.moonHeading"))
                HStack(spacing: 12) {
                    MoonPhaseIcon(index: moon.phaseIndex, size: 40)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(L("nature.phases.\(moonPhaseKeys[moon.phaseIndex])")).font(.headline)
                        Text(T("nature.illumination", Int((moon.illumination * 100).rounded()))).font(.caption).foregroundStyle(Theme.muted)
                        Text("↑ " + place.moonTime(rs.rise, none: "nature.moonNoRise") + "   ↓ " + place.moonTime(rs.set, none: "nature.moonNoSet"))
                            .font(.caption).monospacedDigit()
                    }
                    Spacer()
                    VStack(alignment: .trailing, spacing: 2) {
                        Text(L("nature.phases.new") + ": " + T("weather.moonDays", days(moon.nextNewMoon))).font(.caption).foregroundStyle(Theme.muted)
                        Text(L("nature.phases.full") + ": " + T("weather.moonDays", days(moon.nextFullMoon))).font(.caption).foregroundStyle(Theme.muted)
                    }
                }
            }
            .foregroundStyle(Theme.ink)
        }
        .buttonStyle(.plain)
        .card()
    }

    private func hourly(_ d: Weather) -> some View {
        let now = Date()
        let items = Array(d.hourlyForecast.filter { $0.date > now.addingTimeInterval(-3600) }.prefix(24))
        return VStack(alignment: .leading, spacing: 8) {
            SectionTitle(text: L("weather.hourlyHeading"))
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(alignment: .top, spacing: 14) {
                    ForEach(items, id: \.date) { h in
                        VStack(spacing: 4) {
                            Text(Fmt.time(h.date, tz: zone)).font(.caption).foregroundStyle(Theme.muted)
                            icon(h.symbolName, size: 22)
                            Text(temp(h.temperature)).font(.subheadline.weight(.semibold))
                            if h.precipitationChance >= 0.1 {
                                Text(Fmt.percent(Int((h.precipitationChance * 100).rounded()))).font(.caption2).foregroundStyle(.blue)
                            }
                        }
                        .environment(\.layoutDirection, .leftToRight)
                    }
                }
            }
        }
        .card()
    }

    private func daily(_ d: Weather) -> some View {
        let days = Array(d.dailyForecast.prefix(10))
        let lo = days.map { $0.lowTemperature.converted(to: .celsius).value }.min() ?? 0
        let hi = days.map { $0.highTemperature.converted(to: .celsius).value }.max() ?? 1
        return VStack(alignment: .leading, spacing: 10) {
            SectionTitle(text: L("weather.dailyHeading10"))
            ForEach(Array(days.enumerated()), id: \.offset) { i, day in
                let low = day.lowTemperature.converted(to: .celsius).value
                let high = day.highTemperature.converted(to: .celsius).value
                HStack(spacing: 10) {
                    Text(i == 0 ? L("client.today") : L("calendar.weekdaysShort.\(CalendarDay(day.date, timeZone: zone).weekday)"))
                        .frame(width: 52, alignment: .leading)
                    // Simgenin altında yağış ihtimali (%20 ve üstü; Apple Hava gibi)
                    VStack(spacing: 0) {
                        icon(day.symbolName, size: 22)
                        if day.precipitationChance >= 0.2 {
                            Text(Fmt.percent(Int((day.precipitationChance * 100).rounded())))
                                .font(.caption2.weight(.semibold)).foregroundStyle(Color(red: 0.23, green: 0.61, blue: 0.92))
                        }
                    }
                    .frame(width: 40)
                    Text(temp(day.lowTemperature)).foregroundStyle(Theme.muted).frame(width: 40)
                        .background(i == 2 ? GeometryReader { g in
                            Color.clear.preference(key: DailyAnchorKey.self, value: g.frame(in: .named("wxDaily")).maxY)
                        } : nil)
                    GeometryReader { g in
                        let w = g.size.width
                        let span = max(1, hi - lo)
                        let x0 = (low - lo) / span * w
                        let x1 = (high - lo) / span * w
                        ZStack(alignment: .leading) {
                            Capsule().fill(Theme.surface2).frame(height: 6)
                            Capsule().fill(LinearGradient(colors: [.blue, .orange], startPoint: .leading, endPoint: .trailing))
                                .frame(width: max(6, x1 - x0), height: 6)
                                .offset(x: x0)
                        }
                        .frame(maxHeight: .infinity)
                    }
                    .frame(height: 20)
                    Text(temp(day.highTemperature)).frame(width: 40)
                }
                .environment(\.layoutDirection, .leftToRight)
                .contentShape(Rectangle())
                .onTapGesture { openDay = i }
            }
        }
        .card()
    }

    /// Gerçekçi 3D hava simgesi (4 Kasım 2026, sahibin seçimi)
    private func icon(_ name: String, size: CGFloat) -> some View {
        WeatherIcon3D(symbol: name, size: size * 1.25)
            .frame(height: size * 1.25)
    }

    private func temp(_ t: Measurement<UnitTemperature>) -> String {
        Units.temp(t)
    }
}

/// Hava ekranındaki kartların sırası (16 Kasım 2026, sahibin isteği; Android'de aynı kimlikler ve anahtar `weather.order`).
/// Kayıtta olmayan yeni kart sona eklenir.
enum WeatherCards {
    static let key = "weather.order"
    /// 25 Aralık 2026 sadeleştirmesi (Android ile aynı): etkinlik uygunluğu, meteogram ve model karşılaştırması kalktı;
    /// saatlik eğri saatlik kartın yerine geçti; kartlar açılıp kapanır (`weather.on`), varsayılan beş kart. WeatherKit'in
    /// resmî uyarı kartı 27 Aralık 2026'da Android ile eşitlemede kalktı (Open-Meteo'da yok)
    /// 27 Aralık 2026 (patronun isteği; Android ile aynı): "Şimdi" kartı ve hava etkinliğinin anahtarı (Saat görünümü'nde
    /// duruyor) kalktı; Ay varsayılan açık ve en altta, Güneş ve Ay sondan bir önce; Ayrıntılar ile Güneş ve Ay kapalı
    /// Tek konulu kartlar (WeatherTiles: UV, rüzgâr, nem, hissedilen, 24 saatlik yağış, basınç, görüş) varsayılan kapalı
    static let all = ["hourly", "daily", "air", "details"] + WeatherTiles.ids + ["report", "sun", "moon"]
    static let onKey = "weather.on"
    static let defaultOn = ["hourly", "daily", "air", "humid", "moon"]

    /// Bir kezlik (27 Aralık 2026, patronun isteği: saatlik kart 10 günlüğün üstünde olsun): eski kayıtta saatlik kart
    /// kapalıysa ya da aşağıdaysa açılır ve günlük tahminin hemen üstüne alınır
    static let fixKey = "weather.order.v2"
    static func migrate(_ orderRaw: inout String, _ onRaw: inout String) {
        let d = UserDefaults.standard
        if !d.bool(forKey: fixKey) {
            d.set(true, forKey: fixKey)
            var o = order(orderRaw).filter { $0 != "hourly" }
            o.insert("hourly", at: o.firstIndex(of: "daily") ?? 0)
            if !orderRaw.isEmpty { orderRaw = o.joined(separator: ",") }
            if !onRaw.isEmpty {
                var on = Set(onRaw.split(separator: ",").map(String.init)); on.insert("hourly")
                onRaw = all.filter(on.contains).joined(separator: ",")
            }
        }
        // İkinci kez (27 Aralık 2026): Ay açılır; Güneş ve Ay ile Ay en alta alınır
        guard !d.bool(forKey: "weather.order.v3") else { migrateHumid(&onRaw); return }
        d.set(true, forKey: "weather.order.v3")
        if !orderRaw.isEmpty { orderRaw = (order(orderRaw).filter { $0 != "sun" && $0 != "moon" } + ["sun", "moon"]).joined(separator: ",") }
        if !onRaw.isEmpty {
            let on = Set(onRaw.split(separator: ",").map(String.init)).union(["moon"])
            onRaw = all.filter(on.contains).joined(separator: ",")
        }
        migrateHumid(&onRaw)
    }

    /// Üçüncü kez (27 Aralık 2026, patronun isteği; Android ile aynı): nem kartı varsayılan açık, kayıtlı seçime bir kez eklenir
    private static func migrateHumid(_ onRaw: inout String) {
        let d = UserDefaults.standard
        guard !d.bool(forKey: "weather.order.v4") else { return }
        d.set(true, forKey: "weather.order.v4")
        if !onRaw.isEmpty {
            let on = Set(onRaw.split(separator: ",").map(String.init)).union(["humid"])
            onRaw = all.filter(on.contains).joined(separator: ",")
        }
    }

    static func shown(_ orderRaw: String, _ onRaw: String) -> [String] {
        let on = onRaw.isEmpty ? Set(defaultOn) : Set(onRaw.split(separator: ",").map(String.init))
        return order(orderRaw).filter(on.contains)
    }

    static func order(_ raw: String) -> [String] {
        var out: [String] = []
        for id in raw.split(separator: ",").map(String.init) where all.contains(id) && !out.contains(id) { out.append(id) }
        // Kayıtta olmayan yeni kart Güneş ve Ay'ın üstüne girer (Ay en altta kalsın)
        for id in all where !out.contains(id) {
            if id != "sun", id != "moon", let i = out.firstIndex(of: "sun") { out.insert(id, at: i) } else { out.append(id) }
        }
        return out
    }

    /// `from` kartını `target` kartının yerine taşır (aşağı taşınınca hedefin altına, yukarı taşınınca üstüne)
    static func move(_ raw: String, _ from: String, before target: String) -> String {
        var o = order(raw)
        guard from != target, let i = o.firstIndex(of: from), let j = o.firstIndex(of: target) else { return raw }
        o.remove(at: i)
        o.insert(from, at: j)
        return o.joined(separator: ",")
    }

    static func title(_ id: String) -> String {
        switch id {
        case "hourly": return L("wxc.hourly")
        case "daily": return L("weather.dailyHeading10")
        case "alerts": return L("wx.alerts")
        case "chart": return L("weather.card.chart")
        case "activities": return L("act.title")
        case "details": return L("weather.details")
        case _ where WeatherTiles.ids.contains(id): return WeatherTiles.title(id)
        case "air": return L("aqi.title")
        case "sun": return L("weather.card.sun")
        case "moon": return L("nature.moonHeading")
        case "meteogram": return L("meteo.title")
        case "models": return L("models.title")
        case "report": return L("wxr.title")
        default: return L("live.weather.control")
        }
    }
}

/// "Kartları sırala": sürükleyerek sıralama listesi ve varsayılana dönüş
struct WeatherCardsEditor: View {
    @Binding var orderRaw: String
    @Binding var onRaw: String

    private func isOn(_ id: String) -> Bool {
        onRaw.isEmpty ? WeatherCards.defaultOn.contains(id) : onRaw.split(separator: ",").map(String.init).contains(id)
    }
    private func set(_ id: String, _ v: Bool) {
        var s = Set(WeatherCards.all.filter(isOn))
        if v { s.insert(id) } else { s.remove(id) }
        onRaw = WeatherCards.all.filter(s.contains).joined(separator: ",")
    }
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                // Kilit ekranında hava (29 Aralık 2026, patronun isteği: hava sayfasında)
                Section {
                    LiveWeatherSwitchRow().listRowInsets(EdgeInsets()).listRowBackground(Color.clear)
                }
                Section {
                    ForEach(WeatherCards.order(orderRaw), id: \.self) { id in
                        Toggle(WeatherCards.title(id), isOn: Binding(get: { isOn(id) }, set: { set(id, $0) }))
                            .tint(Theme.accent)
                    }
                    .onMove { from, to in
                        var o = WeatherCards.order(orderRaw)
                        o.move(fromOffsets: from, toOffset: to)
                        orderRaw = o.joined(separator: ",")
                    }
                } footer: {
                    Text(L("weather.cardsHint"))
                }
                Section {
                    Button(L("world.reset")) { orderRaw = ""; onRaw = "" }.tint(Theme.accent)
                }
            }
            .environment(\.editMode, .constant(.active))
            .navigationTitle(L("common.more"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(L("common.done")) { dismiss() } } }
        }
    }
}

/// Aynı yer için 15 dakika içinde yeniden sorulmaz; aynı anda gelen istekler tek çağrıda birleşir
/// (saat modelleri ve ana sayfa kartı birlikte sorabilir; aylık çağrı hakkı idareli kullanılır)
@MainActor
enum WeatherCache {
    private static var cache: (key: String, at: Date, value: Weather)?
    private static var inflight: (key: String, task: Task<Weather, Error>)?

    static func weather(lat: Double, lon: Double) async throws -> Weather {
        let key = String(format: "%.2f,%.2f", lat, lon)
        if let c = cache, c.key == key, Date().timeIntervalSince(c.at) < 900 { return c.value }
        if let f = inflight, f.key == key { return try await f.task.value }
        let task = Task { try await WeatherService.shared.weather(for: CLLocation(latitude: lat, longitude: lon)) }
        inflight = (key, task)
        defer { if inflight?.key == key { inflight = nil } }
        let value = try await task.value
        cache = (key, Date(), value)
        return value
    }
}

/// Apple Hava Durumu işareti ve yasal bilgiler bağlantısı. WeatherKit verisi gösterilen her yerde şart
/// (App Review 5.2.5, 28 Ekim 2026). İşaret görseli WeatherService'ten gelir; gelmezse " Weather" yazısı ve Apple'ın
/// sabit yasal sayfası gösterilir, böylece işaret hiçbir durumda kaybolmaz. `onDark`: uydu görüntüsü üstünde (küre).
struct AppleWeatherMark: View {
    var compact = false
    var onDark = false
    @Environment(\.colorScheme) private var scheme
    @Environment(\.openURL) private var openURL
    @State private var attribution: WeatherAttribution?

    static let fallbackLegalURL = URL(string: "https://weatherkit.apple.com/legal-attribution.html")!

    private var dark: Bool { onDark || scheme == .dark }

    var body: some View {
        let height: CGFloat = compact ? 12 : 15
        let mark = Group {
            if let a = attribution {
                AsyncImage(url: dark ? a.combinedMarkDarkURL : a.combinedMarkLightURL) { image in
                    image.resizable().scaledToFit()
                } placeholder: {
                    fallbackMark(height)
                }
            } else {
                fallbackMark(height)
            }
        }
        .frame(height: height)
        .accessibilityLabel("Apple Weather")
        // Link değil düğme (borderless): List satırında Link satırın her yerine dokununca açılıyordu (16 Kasım 2026,
        // küredeki büyütme düğmesi siteye gidiyordu)
        let legal = Button(L("weather.legal")) { openURL(attribution?.legalPageURL ?? Self.fallbackLegalURL) }
            .buttonStyle(.borderless)
            .font(compact ? .caption2 : .caption)
            .tint(onDark ? .white : Theme.muted)
        Group {
            if onDark {
                HStack(spacing: 8) { mark; legal }
                    .padding(.horizontal, 10).padding(.vertical, 6)
                    .background(.black.opacity(0.55), in: Capsule())
            } else if compact {
                HStack(spacing: 8) { mark.frame(width: 70, alignment: .leading); legal; Spacer(minLength: 0) }
            } else {
                VStack(spacing: 6) { mark; legal }.padding(.top, 4)
            }
        }
        .task { if attribution == nil { attribution = try? await WeatherService.shared.attribution } }
    }

    /// Görsel yokken Apple'ın işaret biçimi: Apple simgesi + "Weather"
    private func fallbackMark(_ height: CGFloat) -> some View {
        Text("\u{F8FF} Weather")
            .font(.system(size: height, weight: .semibold))
            .foregroundStyle(dark ? Color.white : Color.black)
            .lineLimit(1)
            .fixedSize()
    }
}

/// Hava sekmesinin üst kartı: canlandırma açıksa kart yok, hava sahnesi bütün sayfanın zemininde (4 Kasım 2026;
/// önceden yalnız bu kartın içinde yağıyordu); yazılara hafif gölge
private struct WeatherHero: ViewModifier {
    let scene: WeatherScene?

    @ViewBuilder
    func body(content: Content) -> some View {
        if scene != nil {
            content
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .shadow(color: .black.opacity(0.35), radius: 3, y: 1)
        } else {
            content.card()
        }
    }
}

/// Hava durumunun sözlü özeti (2. analiz #108; kural SaatCore WeatherWords, Android ve sitedeki ile aynı)
enum WeatherSpeech {
    /// WeatherKit durumu → özet kuralının beklediği WMO kodu (fırtına 95, kar 73, yağmur 61, diğer 1)
    static func code(_ c: WeatherCondition) -> Int {
        switch SkyWeather(c) {
        case .storm: return 95
        case .snow: return 73
        case .rain: return 61
        default: return 1
        }
    }

    static func summary(_ d: Weather, zone: TimeZone, now: Date = Date(), skipDefault: Bool = false) -> String {
        guard let today = d.dailyForecast.first else { return "" }
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = zone
        let next = d.hourlyForecast.filter { $0.date > now.addingTimeInterval(-3600) }.prefix(12).map {
            WeatherWords.Hour(hour: cal.component(.hour, from: $0.date), code: code($0.condition),
                              rain: Int(($0.precipitationChance * 100).rounded()), wind: $0.wind.speed.converted(to: .kilometersPerHour).value)
        }
        let tomorrow = d.dailyForecast.count > 1 ? d.dailyForecast[1].highTemperature.converted(to: .celsius).value : nil
        let s = WeatherWords.summary(Array(next), todayMax: today.highTemperature.converted(to: .celsius).value, tomorrowMax: tomorrow)
        switch s.key {
        case "weather.sum.default":
            if skipDefault { return "" }
            return T(s.key, d.currentWeather.condition.description, Units.temp(today.highTemperature), Units.temp(today.lowTemperature))
        case "weather.sum.colder", "weather.sum.warmer":
            return T(s.key, Units.delta(s.n))
        default:
            let at = cal.date(bySettingHour: s.hour, minute: 0, second: 0, of: now) ?? now
            return T(s.key, Fmt.time(at, tz: zone))
        }
    }
}

/// 10 günlük kartın üstünden üçüncü gününün alt kenarına uzaklık
private struct DailyAnchorKey: PreferenceKey {
    static var defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

/// Saatlik kartın yüksekliği (kapalıysa 0)
private struct HourlyHeightKey: PreferenceKey {
    static var defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

/// Kartların üstündeki boşluğun başladığı yer (sayfa koordinatında)
private struct SpacerTopKey: PreferenceKey {
    static var defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}
