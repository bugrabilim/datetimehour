import SwiftUI
import CoreLocation
import WidgetKit
import SaatCore

/// Uygulamanın konumu: bir il ya da "Otomatik" (telefonun konumundan; en yakın il 150 km içindeyse o il,
/// değilse tam konum ve cihazın saat dilimi). "province" anahtarında il ya da "auto"; son bulunan konum "auto.*".
struct AppPlace: Equatable {
    static let autoID = "auto"

    let id: String
    let name: String
    let lat: Double
    let lon: Double
    let zone: TimeZone

    var isAuto: Bool { id == Self.autoID }
    /// Konum değişince yeniden yükleme için (hava durumu)
    var key: String { String(format: "%.2f,%.2f", lat, lon) }
    /// Vakitler: yöntem, ikindi, dakika düzeltmesi; Ümmü'l-Kura'da Ramazan günleri yatsı 120 dk (uygulamanın hicri takvimi)
    var schedule: PrayerSchedule {
        PrayerSchedule(latitude: lat, longitude: lon, timeZone: zone, parameters: PrayerMethod.parameters(for: self),
                       isRamadan: { y, m, d in Hijri.date(year: y, month: m, day: d)?.month == 9 })
    }

    /// Yöntemin ek satırları (Kemenag: ihtiyat imsakı ve duha) an olarak; diğer yöntemlerde nil
    /// İkinci ikindi (26 Aralık 2026, Ramazan rakip analizi #14): Pakistan, Hindistan, Bangladeş, Afganistan'da seçili ikindinin
    /// yanında öbürü küçük satırda (Hanefî seçiliyse Şâfiî, değilse Hanefî); başka yerde nil. Android'deki altAsr ile aynı.
    func altAsr(on date: Date) -> (hanafi: Bool, at: Date)? {
        guard ["PK", "IN", "BD", "AF"].contains(PrayerTimes.region(timeZone: zone.identifier)) else { return nil }
        var p = PrayerMethod.parameters(for: self)
        let hanafi = p.asrFactor != 1
        p.asrFactor = hanafi ? 1 : 2
        let s = PrayerSchedule(latitude: lat, longitude: lon, timeZone: zone, parameters: p)
        guard let a = s.entries(on: date).first(where: { $0.prayer == .asr }) else { return nil }
        return (!hanafi, a.at)
    }

    func extraRows(on date: Date) -> (imsak: Date?, duha: Date?)? {
        let p = PrayerMethod.parameters(for: self)
        guard p.imsakMinutes != 0 else { return nil }
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = zone
        let c = cal.dateComponents([.year, .month, .day], from: date)
        guard let y = c.year, let m = c.month, let d = c.day else { return nil }
        var utc = Calendar(identifier: .gregorian)
        utc.timeZone = TimeZone(secondsFromGMT: 0)!
        let noon = utc.date(from: DateComponents(year: y, month: m, day: d, hour: 12)) ?? date
        let off = Double(zone.secondsFromGMT(for: noon)) / 3600
        let day = PrayerTimes.times(year: y, month: m, day: d, latitude: lat, longitude: lon, utcOffset: off, parameters: p)
        guard let r = PrayerTimes.methodRows(year: y, month: m, day: d, latitude: lat, longitude: lon, utcOffset: off,
                                             parameters: p, times: day) else { return nil }
        let start = cal.startOfDay(for: date)
        return (r.imsak.map { start.addingTimeInterval(TimeInterval($0 * 60)) }, r.duha.map { start.addingTimeInterval(TimeInterval($0 * 60)) })
    }
    var today: CalendarDay { CalendarDay(Date(), timeZone: zone) }

    init(id: String, name: String, lat: Double, lon: Double, zone: TimeZone) {
        self.id = id
        self.name = name
        self.lat = lat
        self.lon = lon
        self.zone = zone
    }

    init(province: Province, id: String? = nil) {
        self.init(id: id ?? province.slug, name: province.displayName, lat: province.lat, lon: province.lon, zone: PrayerSchedule.zone)
    }

    init(district: District) {
        self.init(id: district.id, name: district.label, lat: district.lat, lon: district.lon, zone: PrayerSchedule.zone)
    }

    /// Kayıtlı kimlikten yer: il, ilçe ("d:il:ilçe"), dünya yeri ("w:enlem:boylam") ya da otomatik
    static func byID(_ id: String) -> AppPlace {
        if id == autoID { return stored() }
        if id.hasPrefix("w:") { return WorldPlace.find(id) ?? AppPlace(province: Province.find("istanbul")) }
        if let d = District.find(id) { return AppPlace(district: d) }
        return AppPlace(province: Province.find(id.hasPrefix("d:") ? String(id.split(separator: ":")[1]) : id))
    }

    /// Bu yerin saatiyle "HH:mm" (her dilde Latin rakamı)
    func hm(_ date: Date) -> String {
        if zone == PrayerSchedule.zone { return PrayerSchedule.hm.string(from: date) }
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "HH:mm"
        f.timeZone = zone
        return f.string(from: date)
    }

    /// Kayıtlı seçim (hiç seçilmediyse telefonun saat diliminden, DefaultPlace)
    static func stored(_ d: UserDefaults = .standard) -> AppPlace {
        if d.string(forKey: "province") == nil, let p = DefaultPlace.place() { return p }
        let slug = d.string(forKey: "province") ?? "istanbul"
        if slug.hasPrefix("d:"), let district = District.find(slug) { return AppPlace(district: district) }
        if slug.hasPrefix("w:") { return WorldPlace.find(slug) ?? AppPlace(province: Province.find("istanbul")) }
        guard slug == autoID else { return AppPlace(province: Province.find(slug.hasPrefix("d:") ? String(slug.split(separator: ":")[1]) : slug)) }
        guard d.object(forKey: "auto.lat") != nil else { return AppPlace(province: Province.find("istanbul"), id: autoID) }
        let lat = d.double(forKey: "auto.lat"), lon = d.double(forKey: "auto.lon")
        let ref = d.string(forKey: "auto.ref") ?? ""
        if ref.hasPrefix("p:") {
            return AppPlace(province: Province.find(String(ref.dropFirst(2))), id: autoID)
        }
        let zone = d.string(forKey: "auto.tz").flatMap(TimeZone.init(identifier:)) ?? .current
        let city = ref.hasPrefix("c:") ? City.all.first { $0.key == ref.dropFirst(2) } : nil
        return AppPlace(id: autoID, name: city?.displayName ?? L("place.myLocation"), lat: lat, lon: lon, zone: zone)
    }

    /// Konumu kaydeder: en yakın il (150 km), değilse yakındaki dünya şehrinin adı (100 km) ya da "Konumum"
    static func save(_ loc: CLLocation, _ d: UserDefaults = .standard) {
        let lat = loc.coordinate.latitude, lon = loc.coordinate.longitude
        let (p, km) = Province.nearest(latitude: lat, longitude: lon)
        var ref = ""
        if km <= 150 {
            ref = "p:" + p.slug
        } else if let c = City.all.min(by: { distance($0.lat, $0.lon, lat, lon) < distance($1.lat, $1.lon, lat, lon) }),
                  distance(c.lat, c.lon, lat, lon) <= 100 {
            ref = "c:" + c.key
        }
        // 2 ondalık (~1 km): vakit için yeterli
        d.set((lat * 100).rounded() / 100, forKey: "auto.lat")
        d.set((lon * 100).rounded() / 100, forKey: "auto.lon")
        d.set(TimeZone.current.identifier, forKey: "auto.tz")
        d.set(ref, forKey: "auto.ref")
    }

    private static func distance(_ aLat: Double, _ aLon: Double, _ bLat: Double, _ bLon: Double) -> Double {
        CLLocation(latitude: aLat, longitude: aLon).distance(from: CLLocation(latitude: bLat, longitude: bLon)) / 1000
    }
}

/// Dünya yeri (10 Kasım 2026, Hindistan araştırması #4): konum penceresinde aranır; kimlik "w:<enlem>:<boylam>" (2 ondalık),
/// ad ve saat dilimi places.json (Natural Earth, 1960 yer) ve cities.json'dan. Türkiye'deki yerler aramada çıkmaz (il ve
/// ilçe listesi, Diyanet vakitleri). Ad uygulamanın dilinde ya da İngilizce aranır. Android'deki WorldPlace ile aynı kural.
enum WorldPlace {
    struct Hit: Identifiable {
        let id: String
        let name: String
        let zone: TimeZone
        let lat: Double
        let lon: Double
        let key: String
        let keyEn: String
    }

    private static let turkey: Set<String> = ["Europe/Istanbul", "Asia/Istanbul", "Turkey"]

    private struct File: Decodable {
        let tz: [String]
        let p: [[Double]]
        let names: [String: [String]]
    }

    static func id(_ lat: Double, _ lon: Double) -> String {
        String(format: "w:%.2f:%.2f", locale: Locale(identifier: "en_US_POSIX"), lat, lon)
    }

    /// Bütün dünya yerleri (31 şehir önce, sonra nüfusa göre yerler)
    static let all: [Hit] = {
        var out: [Hit] = []
        var seen = Set<String>()
        func add(_ name: String, _ en: String, _ zone: TimeZone, _ lat: Double, _ lon: Double) {
            guard !turkey.contains(zone.identifier) else { return }
            let i = id(lat, lon)
            guard seen.insert(i).inserted else { return }
            out.append(Hit(id: i, name: name, zone: zone, lat: lat, lon: lon, key: District.fold(name), keyEn: District.fold(en)))
        }
        let cities = City.all
        for c in cities { add(c.displayName, c.name["en"] ?? c.key, c.zone, c.lat, c.lon) }
        if let url = Bundle.main.url(forResource: "places", withExtension: "json"),
           let data = try? Data(contentsOf: url),
           let f = try? JSONDecoder().decode(File.self, from: data) {
            let en = f.names["en"] ?? []
            let local = f.names[AppLocale.code] ?? en
            let zones = f.tz.map { TimeZone(identifier: $0) }
            for (i, row) in f.p.enumerated() where row.count >= 3 {
                guard let zone = zones[Int(row[2])] else { continue }
                let e = i < en.count ? en[i] : ""
                let n = i < local.count && !local[i].isEmpty ? local[i] : e
                guard !n.isEmpty else { continue }
                // Büyük şehrin kendisi (31 şehirde varsa) ikinci kez eklenmez
                if cities.contains(where: { abs($0.lat - row[0]) < 0.2 && abs($0.lon - row[1]) < 0.2 && District.fold($0.name["en"] ?? "") == District.fold(e) }) { continue }
                add(n, e, zone, row[0], row[1])
            }
        }
        return out
    }()

    /// Kimlikten yer; veri değiştiyse en yakın yerin adı ve saat dilimi
    static func find(_ id: String) -> AppPlace? {
        let parts = id.dropFirst(2).split(separator: ":")
        guard parts.count == 2, let lat = Double(parts[0]), let lon = Double(parts[1]) else { return nil }
        let hit = all.first { $0.id == id } ?? all.min { abs($0.lat - lat) + abs($0.lon - lon) < abs($1.lat - lat) + abs($1.lon - lon) }
        guard let hit else { return nil }
        return AppPlace(id: id, name: hit.name, lat: lat, lon: lon, zone: hit.zone)
    }

    /// Aramada başta eşleşenler önce, sonra içinde geçenler (en çok `limit`)
    static func search(_ query: String, limit: Int = 20) -> [Hit] {
        let q = District.fold(query.trimmingCharacters(in: .whitespaces))
        guard q.count >= 2 else { return [] }
        var starts: [Hit] = [], inside: [Hit] = []
        for h in all {
            let a = h.key.range(of: q)?.lowerBound, b = h.keyEn.range(of: q)?.lowerBound
            if a == h.key.startIndex || b == h.keyEn.startIndex { starts.append(h) } else if a != nil || b != nil { inside.append(h) }
        }
        return Array((starts + inside).prefix(limit))
    }

    /// Saat diliminin dildeki adı ("Hindistan Standart Saati"); aynı adlı yerleri ayırt etmek için
    static func zoneName(_ zone: TimeZone) -> String {
        zone.localizedName(for: .generic, locale: AppLocale.locale) ?? zone.identifier
    }
}

/// Konum hiç seçilmediyse varsayılan yer (10 Kasım 2026, sahibin onayı; önceden her yerde İstanbul'du): telefonun saat
/// dilimi Türkiye'ninse İstanbul (il, Diyanet vakitleri; nil döner), değilse o saat dilimindeki dünya şehri (cities.json)
/// ya da en kalabalık yer (places.json); dilim listede yoksa aynı bölge önekli ve şu an aynı UTC farkındaki en kalabalık
/// yer. Saat telefonun saat diliminden. Kaydedilmez: kişi bir yer seçene kadar geçerlidir. Android'deki DefaultPlace ile aynı.
enum DefaultPlace {
    private static let turkey: Set<String> = ["Europe/Istanbul", "Asia/Istanbul", "Turkey"]
    /// Verideki eski adlar (telefon yeni adı verebilir)
    private static let aliases = [
        "Europe/Kyiv": "Europe/Kiev", "Asia/Calcutta": "Asia/Kolkata", "Asia/Saigon": "Asia/Ho_Chi_Minh",
        "Asia/Katmandu": "Asia/Kathmandu", "Asia/Rangoon": "Asia/Yangon", "Asia/Yangon": "Asia/Rangoon",
        "America/Buenos_Aires": "America/Argentina/Buenos_Aires", "Asia/Dacca": "Asia/Dhaka",
    ]
    private static var cache: (zone: String, place: AppPlace?)?

    static func inTurkey(_ zone: TimeZone = .current) -> Bool { turkey.contains(zone.identifier) }

    static func place(_ zone: TimeZone = .current) -> AppPlace? {
        if let c = cache, c.zone == zone.identifier { return c.place }
        let p = inTurkey(zone) ? nil : find(zone)
        cache = (zone.identifier, p)
        return p
    }

    private static func find(_ zone: TimeZone) -> AppPlace? {
        let ids = Set([zone.identifier, aliases[zone.identifier]].compactMap { $0 })
        func mk(_ name: String, _ lat: Double, _ lon: Double) -> AppPlace {
            AppPlace(id: AppPlace.autoID, name: name, lat: lat, lon: lon, zone: zone)
        }
        if let c = City.all.first(where: { ids.contains($0.tz) }) { return mk(c.displayName, c.lat, c.lon) }
        let places = GlobePlace.all
        if let p = places.filter({ ids.contains($0.zone.identifier) }).max(by: { $0.population < $1.population }) {
            return mk(p.name, p.lat, p.lon)
        }
        // Dilim verimizde yoksa: aynı bölgede (Europe/, America/…) şu an aynı UTC farkındaki en kalabalık yer
        let now = Date()
        let off = zone.secondsFromGMT(for: now)
        guard let slash = zone.identifier.firstIndex(of: "/") else { return nil }
        let region = zone.identifier[..<slash]
        return places.filter { $0.zone.identifier.hasPrefix(region + "/") && $0.zone.secondsFromGMT(for: now) == off }
            .max(by: { $0.population < $1.population }).map { mk($0.name, $0.lat, $0.lon) }
    }
}

/// Seçili konum; değişince vakit bildirimleri ve widget'lar yenilenir.
@MainActor @Observable
final class PlaceModel {
    static let shared = PlaceModel()

    private(set) var place = AppPlace.stored()

    // Hicri takvimin otomatik seçimi yerin saat dilimine bakar (Endonezya; 10 Kasım 2026)
    private init() { Hijri.publish(zone: place.zone) }
    private(set) var locating = false
    /// Konum izni verilmedi ya da konum alınamadı
    var failed = false

    func select(_ slug: String) {
        UserDefaults.standard.set(slug, forKey: "province")
        apply()
    }

    /// "Konumumu kullan": izin ister, konumu bulur, Otomatik'e geçer
    func useLocation() async {
        // Konum izni ilk kez soruluyorsa önce kısa açıklama (2. analiz #80)
        guard await PermissionPrimer.location() else { return }
        locating = true
        defer { locating = false }
        guard let loc = await OneShotLocation().fetch(requestPermission: true) else {
            failed = true
            return
        }
        AppPlace.save(loc)
        UserDefaults.standard.set(AppPlace.autoID, forKey: "province")
        apply()
    }

    /// Uygulama öne gelince: Otomatik'teyse konum sessizce yenilenir (izin sorulmaz)
    func refresh() async {
        // Saat diliminden gelen varsayılan yer (DefaultPlace) de "auto" kimliklidir; o kişi seçmeden konuma çevrilmez
        guard place.isAuto, UserDefaults.standard.string(forKey: "province") == AppPlace.autoID,
              let loc = await OneShotLocation().fetch(requestPermission: false) else { return }
        AppPlace.save(loc)
        if AppPlace.stored() != place { apply() }
    }

    private func apply() {
        let new = AppPlace.stored()
        guard new != place else { return }
        place = new
        Hijri.publish(zone: new.zone)
        Task { await PrayerNotifier.reschedule(); await PrayerAlarms.sync(); await RamadanAlarms.sync() }
        WidgetCenter.shared.reloadAllTimelines()
        // Apple Watch "iPhone'daki yer" ve kilit ekranındaki sıradaki vakit
        WatchSync.shared.send(new)
        LiveActivities.sync()
    }
}

/// Konum seçici: "Konumumu kullan (otomatik)", kayıtlı yerler, 81 il ve 973 ilçe (arama ya da ile dokunup ilçeler),
/// aramada dünya şehirleri.
/// Vakitler, hava, dünya saatleri ve ayarlarda.
struct PlacePicker: View {
    var font: Font = .headline
    @State private var model = PlaceModel.shared
    @State private var open = false

    var body: some View {
        let place = model.place
        Button { open = true } label: {
            HStack(spacing: 6) {
                if model.locating {
                    ProgressView()
                } else {
                    Image(systemName: place.isAuto ? "location.fill" : "mappin.and.ellipse")
                }
                Text(place.name)
                Image(systemName: "chevron.up.chevron.down").font(.caption2)
            }
            .font(font)
            .foregroundStyle(Theme.accent)
        }
        .buttonStyle(.plain)
        .sheet(isPresented: $open) { PlaceSheet(model: model) }
        .alert(L("place.locationFailed"), isPresented: $model.failed) {
            Button(L("settings.openSettings")) {
                if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
            }
            Button(L("common.done"), role: .cancel) {}
        }
    }
}

private struct PlaceSheet: View {
    @Environment(\.dismiss) private var dismiss
    let model: PlaceModel
    @State private var query = ""
    @State private var saved = SavedPlaces.ids

    var body: some View {
        let place = model.place
        let q = District.fold(query.trimmingCharacters(in: .whitespaces))
        NavigationStack {
            List {
                if q.isEmpty {
                    Button {
                        dismiss()
                        Task { await model.useLocation() }
                    } label: { Label(L("place.useLocation"), systemImage: place.isAuto ? "location.fill" : "location") }
                    if !saved.isEmpty || !place.isAuto {
                        Section(L("place.saved")) {
                            ForEach(saved, id: \.self) { id in
                                HStack {
                                    row("★ " + AppPlace.byID(id).name, selected: id == place.id) { pick(id) }
                                    // Anlık sıcaklık (2. analiz #115; WeatherCache aynı yeri 15 dk saklar)
                                    if Features.isOn(.weather) { SavedPlaceTemp(place: AppPlace.byID(id)) }
                                }
                                .swipeActions { Button(L("place.remove"), role: .destructive) { remove(id) } }
                                .contextMenu { Button(L("place.remove"), role: .destructive) { remove(id) } }
                            }
                            // WeatherKit şartı: hava verisinin yanında Apple Hava Durumu işareti
                            if Features.isOn(.weather) && !saved.isEmpty { AppleWeatherMark(compact: true) }
                            if !place.isAuto && !saved.contains(place.id) {
                                Button("☆ " + L("place.save") + " (" + place.name + ")") {
                                    saved.append(place.id)
                                    SavedPlaces.set(saved)
                                }
                            }
                        }
                    }
                    Section(L("prayer.province")) {
                        ForEach(Province.all) { p in
                            NavigationLink {
                                DistrictList(province: p, current: place.id) { pick($0) }
                            } label: {
                                Text(p.displayName)
                                    .foregroundStyle(place.id == p.slug || place.id.hasPrefix("d:\(p.slug):") ? Theme.accent : Theme.text)
                            }
                        }
                    }
                } else {
                    ForEach(Province.all.filter { District.fold($0.displayName).contains(q) || District.fold($0.name).contains(q) }) { p in
                        row(p.displayName, selected: place.id == p.slug) { pick(p.slug) }
                    }
                    // Dünya yerleri (Hindistan araştırması #4): Türkiye dışındaki şehirler, saat diliminin adıyla
                    let world = WorldPlace.search(query)
                    ForEach(Province.all.flatMap { District.all($0.slug) }.filter { !$0.isCentre && District.fold($0.name).contains(q) }.prefix(world.isEmpty ? 60 : 20)) { d in
                        row(d.label, selected: d.id == place.id) { pick(d.id) }
                    }
                    if !world.isEmpty {
                        Section(L("place.world")) {
                            ForEach(world) { w in
                                Button { pick(w.id) } label: {
                                    HStack {
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(w.name).foregroundStyle(w.id == place.id ? Theme.accent : Theme.text)
                                            Text(WorldPlace.zoneName(w.zone)).font(.caption).foregroundStyle(Theme.muted)
                                        }
                                        Spacer()
                                        if w.id == place.id { Image(systemName: "checkmark").foregroundStyle(Theme.accent) }
                                    }
                                }
                            }
                        }
                    }
                }
                Text(L("place.districtSource")).font(.caption2).foregroundStyle(Theme.muted)
            }
            .searchable(text: $query, prompt: L("place.search"))
            .themedBackground()
            .tint(Theme.accent)
            .navigationTitle(L("settings.location"))
            .navigationBarTitleDisplayMode(.large)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(L("common.done")) { dismiss() } } }
        }
    }

    private func row(_ text: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack {
                Text(text).foregroundStyle(selected ? Theme.accent : Theme.text)
                Spacer()
                if selected { Image(systemName: "checkmark").foregroundStyle(Theme.accent) }
            }
        }
    }

    private func pick(_ id: String) {
        model.select(id)
        dismiss()
    }

    private func remove(_ id: String) {
        saved.removeAll { $0 == id }
        SavedPlaces.set(saved)
    }
}

/// Bir ilin ilçeleri; en üstte il merkezi
private struct DistrictList: View {
    let province: Province
    let current: String
    let onPick: (String) -> Void

    var body: some View {
        List {
            Button { onPick(province.slug) } label: {
                Text(T("place.wholeProvince", province.displayName)).foregroundStyle(current == province.slug ? Theme.accent : Theme.text)
            }
            Section(L("place.districts")) {
                ForEach(District.all(province.slug).filter { !$0.isCentre }) { d in
                    Button { onPick(d.id) } label: {
                        Text(d.name).foregroundStyle(current == d.id ? Theme.accent : Theme.text)
                    }
                }
            }
        }
        .themedBackground()
        .navigationTitle(province.displayName)
        .navigationBarTitleDisplayMode(.large)
    }
}

/// Kayıtlı yerler arasında hızlı geçiş (Vakitler); kayıtlı yer yoksa görünmez
struct SavedPlaceChips: View {
    @State private var model = PlaceModel.shared
    @AppStorage(SavedPlaces.key) private var raw = ""

    var body: some View {
        let ids = raw.split(separator: "|").map(String.init)
        if !ids.isEmpty {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(ids, id: \.self) { id in
                        let on = model.place.id == id
                        Button { model.select(id) } label: {
                            Text(AppPlace.byID(id).name)
                                .font(.subheadline.weight(on ? .semibold : .regular))
                                .padding(.horizontal, 14).padding(.vertical, 8)
                                .background(on ? Theme.accentSoft : Theme.surface2, in: Capsule())
                                .foregroundStyle(on ? Theme.accent : Theme.text)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }
}

/// Kayıtlı yerin anlık sıcaklığı (2. analiz #115): simge + derece; yüklenemezse boş
struct SavedPlaceTemp: View {
    let place: AppPlace
    @State private var text = ""

    var body: some View {
        Text(text).font(.subheadline).monospacedDigit().foregroundStyle(Theme.text)
            .task(id: place.id) {
                guard let w = try? await WeatherCache.weather(lat: place.lat, lon: place.lon) else { return }
                text = Units.temp(w.currentWeather.temperature)
            }
    }
}
