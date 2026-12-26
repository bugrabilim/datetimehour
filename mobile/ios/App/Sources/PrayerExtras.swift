import SwiftUI
import SaatCore
import WidgetKit

/*
 * Vakitler ekleri (30 Ekim 2026, rakip analizi listesi #65–#67, #73):
 * - Hesap yöntemi ve Hanefî ikindisi (sitedeki methodParams ile aynı; `prayer.method`, `prayer.hanafi`).
 * - Güneş/Ay yayı: gündüz Güneş'in, gece Ay'ın gökteki yolu, vakit işaretleriyle.
 * - Vakitte gerçek alarm (iOS 26+ AlarmKit): seçili vakitler için önümüzdeki 3 gün (`prayer.alarm`).
 * - Hilal görünürlüğü kartı (Yallop; Ay takvimi ekranı).
 * Android'deki PrayerExtras.kt ile aynı anahtarlar.
 */

// MARK: - Hesap yöntemi

/// Vakitlerin dakika düzeltmesi (26 Aralık 2026, Ramazan rakip analizi #3: "camim farklı okuyor"): imsak, güneş, öğle,
/// ikindi, akşam, yatsı için −30…+30 dk; `prayer.adjust` = "f,s,d,a,m,i". Android'deki PrayerAdjust ile aynı anahtar.
/// Widget'lar App Group'tan okur (`PrayerMethod.publish`).
enum PrayerAdjust {
    static let key = "prayer.adjust"
    static let maxMinutes = 30
    static let order: [Prayer] = [.fajr, .sunrise, .dhuhr, .asr, .maghrib, .isha]
    static func values(_ d: UserDefaults = .standard) -> [Int] {
        let parts = (d.string(forKey: key) ?? "").split(separator: ",").map { Int($0.trimmingCharacters(in: .whitespaces)) ?? 0 }
        return (0..<6).map { i in max(-maxMinutes, min(maxMinutes, i < parts.count ? parts[i] : 0)) }
    }
    static func get(_ p: Prayer) -> Int { values()[order.firstIndex(of: p) ?? 0] }
    static func set(_ p: Prayer, _ v: Int) {
        var a = values()
        a[order.firstIndex(of: p) ?? 0] = max(-maxMinutes, min(maxMinutes, v))
        if a.allSatisfy({ $0 == 0 }) { UserDefaults.standard.removeObject(forKey: key) }
        else { UserDefaults.standard.set(a.map(String.init).joined(separator: ","), forKey: key) }
        PrayerMethod.publish()
    }
    static func reset() { UserDefaults.standard.removeObject(forKey: key); PrayerMethod.publish() }
    static func adjustments(_ d: UserDefaults = .standard) -> PrayerTimes.Adjustments? {
        let a = values(d)
        guard a.contains(where: { $0 != 0 }) else { return nil }
        return PrayerTimes.Adjustments(fajr: Double(a[0]), sunrise: Double(a[1]), dhuhr: Double(a[2]),
                                       asr: Double(a[3]), maghrib: Double(a[4]), isha: Double(a[5]))
    }
}

/// Yüksek enlem kuralı (26 Aralık 2026, Ramazan rakip analizi #15): "" otomatik, seventh, midnight, angle (sitedeki HIGH_LAT)
enum PrayerHighLat {
    static let key = "prayer.highLat"
    static let options = [""] + PrayerTimes.highLatRules
    static func value(_ d: UserDefaults = .standard) -> String {
        let v = d.string(forKey: key) ?? ""
        return PrayerTimes.highLatRules.contains(v) ? v : ""
    }
    static func set(_ v: String) {
        if v.isEmpty { UserDefaults.standard.removeObject(forKey: key) } else { UserDefaults.standard.set(v, forKey: key) }
        PrayerMethod.publish()
    }
    /// Ayar yalnız 48° kuzeyde ya da güneyde ya da kural seçilmişse görünür
    static func relevant(_ p: AppPlace) -> Bool { !value().isEmpty || abs(p.lat) >= 48 }
}

enum PrayerMethod {
    static let methodKey = "prayer.method"
    static let hanafiKey = "prayer.hanafi"
    /// Kullanıcı yöntem seçti mi (seçmediyse yerin saat dilimine göre varsayılan; 10 Kasım 2026, sitedeki defaultMethod)
    static var chosen: Bool { UserDefaults.standard.object(forKey: methodKey) != nil }
    static func regionDefault(_ p: AppPlace) -> (id: String, hanafi: Bool) {
        PrayerTimes.defaultMethod(timeZone: p.zone.identifier, latitude: p.lat, longitude: p.lon, lang: AppLocale.code)
    }
    static func id(for p: AppPlace) -> String {
        chosen ? (UserDefaults.standard.string(forKey: methodKey) ?? "diyanet") : regionDefault(p).id
    }
    static func hanafi(for p: AppPlace) -> Bool {
        chosen ? UserDefaults.standard.bool(forKey: hanafiKey) : regionDefault(p).hanafi
    }
    /// Yöntem, ikindi ve kullanıcının dakika düzeltmesi; Ramazan yatsısı günlük (`AppPlace.schedule`)
    static func parameters(for p: AppPlace) -> PrayerTimes.Parameters {
        PrayerTimes.Parameters.method(id(for: p), hanafi: hanafi(for: p))
            .forDay(ramadan: false, user: PrayerAdjust.adjustments(), highLat: PrayerHighLat.value().isEmpty ? nil : PrayerHighLat.value())
    }
    /// Yöntem bölgeden mi geldi (Diyanet dışı bir varsayılan)
    static func fromRegion(_ p: AppPlace) -> Bool {
        guard !chosen else { return false }
        let d = regionDefault(p)
        return d.id != "diyanet" || d.hanafi
    }
    static var id: String { id(for: AppPlace.stored()) }
    static var hanafi: Bool { hanafi(for: AppPlace.stored()) }
    static var parameters: PrayerTimes.Parameters { parameters(for: AppPlace.stored()) }
    static var isCustom: Bool { id != "diyanet" || hanafi }
    /// Türkiye'ye özgü ekler (bayram namazı, ezani saat, Türkiye Takvimi ek vakitleri) yalnız Diyanet'te
    static func isDiyanet(_ p: AppPlace) -> Bool { id(for: p) == "diyanet" }
    static func name(_ id: String) -> String { L("prayer.method.names.\(id)") }
    /// Kısa açıklama: yöntem adı, Hanefî, bölgenize göre
    static func label(_ p: AppPlace) -> String {
        var parts = [name(id(for: p))]
        if hanafi(for: p) { parts.append(L("prayer.method.hanafiShort")) }
        if fromRegion(p) { parts.append(L("prayer.method.region")) }
        return parts.joined(separator: " · ")
    }
    /// Widget'lar seçimi App Group'tan okur (Location.swift `SharedPrayerMethod`); seçim yoksa anahtar silinir
    static func publish() {
        guard let g = UserDefaults(suiteName: Atmosphere.groupID) else { return }
        if chosen {
            g.set(UserDefaults.standard.string(forKey: methodKey) ?? "diyanet", forKey: methodKey)
            g.set(UserDefaults.standard.bool(forKey: hanafiKey), forKey: hanafiKey)
        } else {
            g.removeObject(forKey: methodKey)
            g.removeObject(forKey: hanafiKey)
        }
        if let a = UserDefaults.standard.string(forKey: PrayerAdjust.key) { g.set(a, forKey: PrayerAdjust.key) }
        else { g.removeObject(forKey: PrayerAdjust.key) }
        let hl = PrayerHighLat.value()
        if hl.isEmpty { g.removeObject(forKey: PrayerHighLat.key) } else { g.set(hl, forKey: PrayerHighLat.key) }
        g.set(AppLocale.code, forKey: "app.lang")
    }
}

struct PrayerMethodView: View {
    private let place = AppPlace.stored()
    @State private var method = PrayerMethod.id
    @State private var hanafi = PrayerMethod.hanafi
    @State private var regional = PrayerMethod.fromRegion(AppPlace.stored())
    @State private var hijriCal = Hijri.setting
    @State private var hijriOffset = Hijri.offset
    @State private var highLat = PrayerHighLat.value()

    var body: some View {
        Form {
            Section {
                Picker(L("prayer.method.label"), selection: $method) {
                    ForEach(PrayerTimes.methodIDs, id: \.self) { Text(PrayerMethod.name($0)).tag($0) }
                }
                .pickerStyle(.inline)
                .labelsHidden()
            } header: { Text(L("prayer.method.label")) }
            Section {
                Picker(L("prayer.method.asrLabel"), selection: $hanafi) {
                    Text(L("prayer.method.asrStd")).tag(false)
                    Text(L("prayer.method.asrHanafi")).tag(true)
                }
                .pickerStyle(.inline)
                .labelsHidden()
            } header: { Text(L("prayer.method.asrLabel")) } footer: {
                VStack(alignment: .leading, spacing: 6) {
                    if regional { Text(PrayerMethod.label(place)) }
                    if method == "kemenag" { Text(L("prayer.method.kemenagNote")) }
                    Text(L("prayer.method.appNote"))
                }
            }
            // Yüksek enlem kuralı (26 Aralık 2026, Ramazan rakip analizi #15): yalnız 48°'nin ötesinde
            if PrayerHighLat.relevant(place) {
                Section {
                    Picker(L("prayer.highLat.title"), selection: $highLat) {
                        ForEach(PrayerHighLat.options, id: \.self) { Text(L("prayer.highLat." + ($0.isEmpty ? "auto" : $0))).tag($0) }
                    }
                    .pickerStyle(.inline)
                    .labelsHidden()
                    .onChange(of: highLat) { _, v in PrayerHighLat.set(v); refresh() }
                } header: { Text(L("prayer.highLat.title")) } footer: { Text(L("prayer.highLat.note")) }
            }
            // Dakika düzeltmesi (26 Aralık 2026, Ramazan rakip analizi #3)
            PrayerAdjustSection { refresh() }
            // Hicri takvim: Diyanet, Endonezya (Kemenag) ya da yere göre; ay başı ±1 gün (10 Kasım 2026)
            Section {
                Picker(L("hijriCal.title"), selection: $hijriCal) {
                    ForEach(["auto", "diyanet", "kemenag", "ummalqura"], id: \.self) { Text(L("hijriCal.\($0)")).tag($0) }
                }
                .pickerStyle(.inline)
                .labelsHidden()
            } header: { Text(L("hijriCal.title")) }
            Section {
                Picker(L("hijriCal.offset"), selection: $hijriOffset) {
                    Text(L("hijriCal.offsetM1")).tag(-1)
                    Text(L("hijriCal.offset0")).tag(0)
                    Text(L("hijriCal.offsetP1")).tag(1)
                }
                .pickerStyle(.inline)
                .labelsHidden()
            } header: { Text(L("hijriCal.offset")) } footer: {
                let today = Hijri.date(Date()).map { "☾ \($0.text) · " } ?? ""
                Text(today + L("hijriCal.note")).id("\(hijriCal):\(hijriOffset)")
            }
        }
        .themedBackground()
        .tint(Theme.accent)
        .navigationTitle(L("prayer.method.app"))
        .navigationBarTitleDisplayMode(.large)
        .onChange(of: method) { save() }
        .onChange(of: hanafi) { save() }
        .onChange(of: hijriCal) { saveHijri() }
        .onChange(of: hijriOffset) { saveHijri() }
    }

    private func saveHijri() {
        UserDefaults.standard.set(hijriCal, forKey: Hijri.calKey)
        UserDefaults.standard.set(hijriOffset, forKey: Hijri.offsetKey)
        Hijri.publish(zone: PlaceModel.shared.place.zone)
        WidgetCenter.shared.reloadAllTimelines()
        refresh()
    }

    /// Seçim (Diyanet dahil) saklanır; bundan sonra bölge varsayılanı kullanılmaz
    private func save() {
        UserDefaults.standard.set(method, forKey: PrayerMethod.methodKey)
        UserDefaults.standard.set(hanafi, forKey: PrayerMethod.hanafiKey)
        regional = false
        PrayerMethod.publish()
        WidgetCenter.shared.reloadAllTimelines()
        refresh()
    }

    private func refresh() {
        Task {
            await PrayerNotifier.reschedule()
            await PrayerAlarms.sync()
            LiveActivities.sync()
        }
    }
}

/// Vakitlerin dakika düzeltmesi: her vakit için adımlayıcı (±30 dk), "Sıfırla"
struct PrayerAdjustSection: View {
    var onChange: () -> Void
    @State private var values = PrayerAdjust.values()

    var body: some View {
        Section {
            ForEach(Array(PrayerAdjust.order.enumerated()), id: \.offset) { i, p in
                Stepper(value: Binding(get: { values[i] }, set: { v in
                    PrayerAdjust.set(p, v); values = PrayerAdjust.values(); onChange()
                }), in: -PrayerAdjust.maxMinutes...PrayerAdjust.maxMinutes) {
                    HStack {
                        Text(p.localizedName)
                        Spacer()
                        Text((values[i] > 0 ? "+" : "") + T("prayer.adjust.min", values[i]))
                            .monospacedDigit()
                            .foregroundStyle(values[i] == 0 ? Theme.muted : Theme.ink)
                    }
                }
            }
            if values.contains(where: { $0 != 0 }) {
                Button(L("prayer.adjust.reset")) { PrayerAdjust.reset(); values = PrayerAdjust.values(); onChange() }
            }
        } header: { Text(L("prayer.adjust.title")) } footer: { Text(L("prayer.adjust.note")) }
    }
}

// MARK: - Güneş/Ay yayı

struct SunMoonArc: View {
    let now: Date
    let place: AppPlace

    private struct Span { let start: Date; let end: Date; let day: Bool }

    private func span(_ schedule: PrayerSchedule) -> (Span, [(Date, String)])? {
        func sun(_ d: Date) -> (rise: Date, set: Date)? {
            let e = schedule.entries(on: d)
            guard let r = e.first(where: { $0.prayer == .sunrise })?.at, let s = e.first(where: { $0.prayer == .maghrib })?.at else { return nil }
            return (r, s)
        }
        guard let today = sun(now) else { return nil }
        if now >= today.rise && now < today.set {
            let marks = schedule.entries(on: now).filter { [.dhuhr, .asr].contains($0.prayer) }.map { ($0.at, $0.prayer.localizedName) }
            return (Span(start: today.rise, end: today.set, day: true), marks)
        }
        if now < today.rise, let y = sun(now.addingTimeInterval(-86400)) {
            return (Span(start: y.set, end: today.rise, day: false), [])
        }
        if let t = sun(now.addingTimeInterval(86400)) {
            let isha = schedule.entries(on: now).first { $0.prayer == .isha }.map { [($0.at, $0.prayer.localizedName)] } ?? []
            return (Span(start: today.set, end: t.rise, day: false), isha + schedule.entries(on: t.rise).filter { $0.prayer == .fajr }.map { ($0.at, $0.prayer.localizedName) })
        }
        return nil
    }

    var body: some View {
        if let (sp, marks) = span(place.schedule) {
            let total = sp.end.timeIntervalSince(sp.start)
            let f = max(0, min(1, now.timeIntervalSince(sp.start) / total))
            let moon = Nature.moon(at: now)
            VStack(alignment: .leading, spacing: 8) {
                Text(L("prayer.arc.title")).font(.headline).foregroundStyle(Theme.text)
                Canvas { ctx, size in
                    let left: CGFloat = 18, right = size.width - 18, base = size.height - 22, h = size.height - 40
                    func point(_ x: Double) -> CGPoint { CGPoint(x: left + (right - left) * x, y: base - h * sin(.pi * x)) }
                    var horizon = Path(); horizon.move(to: CGPoint(x: 4, y: base)); horizon.addLine(to: CGPoint(x: size.width - 4, y: base))
                    ctx.stroke(horizon, with: .color(Theme.muted.opacity(0.5)), lineWidth: 1)
                    var arc = Path()
                    for i in 0...60 { let p = point(Double(i) / 60); if i == 0 { arc.move(to: p) } else { arc.addLine(to: p) } }
                    ctx.stroke(arc, with: .color(Theme.muted.opacity(0.6)), style: StrokeStyle(lineWidth: 1.5, dash: [4, 4]))
                    var done = Path()
                    for i in 0...60 where Double(i) / 60 <= f { let p = point(Double(i) / 60); if i == 0 { done.move(to: p) } else { done.addLine(to: p) } }
                    ctx.stroke(done, with: .color(sp.day ? Color.orange : Theme.accent), lineWidth: 3)
                    for (at, _) in marks {
                        let x = at.timeIntervalSince(sp.start) / total
                        guard x > 0, x < 1 else { continue }
                        let p = point(x)
                        ctx.fill(Path(ellipseIn: CGRect(x: p.x - 3, y: p.y - 3, width: 6, height: 6)), with: .color(Theme.muted))
                    }
                    let c = point(f)
                    if sp.day {
                        ctx.fill(Path(ellipseIn: CGRect(x: c.x - 11, y: c.y - 11, width: 22, height: 22)), with: .color(.orange))
                    } else {
                        // Ay: aydınlık disk, karanlık kısım evreye göre kaydırılmış daire
                        let r: CGFloat = 10, rect = CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)
                        ctx.fill(Path(ellipseIn: rect), with: .color(Color(white: 0.92)))
                        let shift = CGFloat(moon.fraction < 0.5 ? -1 : 1) * 2 * r * CGFloat(moon.illumination)
                        var shade = ctx
                        shade.clip(to: Path(ellipseIn: rect))
                        shade.fill(Path(ellipseIn: rect.offsetBy(dx: shift, dy: 0)), with: .color(Color(white: 0.25)))
                    }
                }
                .frame(height: 130)
                .accessibilityHidden(true)
                HStack {
                    Text(place.hm(sp.start)).monospacedDigit()
                    Spacer()
                    Text(T(sp.day ? "prayer.arc.day" : "prayer.arc.night", Fmt.hm(seconds: Int(sp.end.timeIntervalSince(now))))).font(.footnote)
                    Spacer()
                    Text(place.hm(sp.end)).monospacedDigit()
                }
                .font(.subheadline)
                .foregroundStyle(Theme.muted)
                .environment(\.layoutDirection, .leftToRight)
            }
            .card()
        }
    }
}

// MARK: - Vakitte alarm (iOS 26+ AlarmKit)

enum PrayerAlarms {
    static let key = "prayer.alarm"
    private static let idsKey = "prayer.alarm.ids"
    static let days = 3

    static var selected: Set<Prayer> {
        Set((UserDefaults.standard.string(forKey: key) ?? "").split(separator: ",").compactMap { Prayer(rawValue: String($0)) })
    }
    static func setSelected(_ s: Set<Prayer>) {
        UserDefaults.standard.set(Prayer.allCases.filter(s.contains).map(\.rawValue).joined(separator: ","), forKey: key)
    }
    static var supported: Bool { if #available(iOS 26.0, *) { return true } else { return false } }

    /// Önümüzdeki 3 günün seçili vakitleri (geçmiş olanlar hariç)
    static func plan(now: Date = Date()) -> [(Prayer, Date)] {
        let sel = selected
        guard !sel.isEmpty else { return [] }
        let schedule = AppPlace.stored().schedule
        return (0..<days).flatMap { d in
            schedule.entries(on: now.addingTimeInterval(Double(d) * 86400)).filter { sel.contains($0.prayer) && $0.at > now }.map { ($0.prayer, $0.at) }
        }
    }

    /// Kurulu vakit alarmlarını siler, seçime göre yeniden kurar (açılış, arka plan yenilemesi, ayar değişimi)
    @MainActor static func sync() async {
        #if canImport(AlarmKit)
        if #available(iOS 26.0, *) {
            for id in (UserDefaults.standard.stringArray(forKey: idsKey) ?? []).compactMap(UUID.init(uuidString:)) { KitAlarms.cancel(id: id) }
            var ids: [String] = []
            for (prayer, at) in plan() {
                let id = UUID()
                if await KitAlarms.schedule(id: id, at: at, title: T("prayer.alarm.title", prayer.localizedName)) { ids.append(id.uuidString) }
            }
            UserDefaults.standard.set(ids, forKey: idsKey)
        }
        #endif
    }
}

/// Vakitte alarm satırları (bildirim ayarının "Gelişmiş" bölümünde; başlık ve not orada)
struct PrayerAlarmRows: View {
    @State private var sel = PrayerAlarms.selected
    var body: some View {
        if PrayerAlarms.supported {
            Text(L("prayer.alarm.heading")).font(.subheadline.weight(.semibold)).foregroundStyle(Theme.muted)
            ForEach(Prayer.allCases, id: \.self) { p in
                Toggle(p.localizedName, isOn: Binding(get: { sel.contains(p) }, set: { on in
                    if on { sel.insert(p) } else { sel.remove(p) }
                    PrayerAlarms.setSelected(sel)
                    Task { await PrayerAlarms.sync() }
                }))
            }
        }
    }
}

// MARK: - Hilal görünürlüğü

struct CrescentSection: View {
    let place: AppPlace
    let now: Date

    var body: some View {
        let m = Nature.moon(at: now)
        let conj: Int64 = m.age < 3 ? Int64((now.timeIntervalSince1970 - m.age * 86400) * 1000) : m.nextNewMoon
        let evenings = Nature.crescent(conjunction: conj, latitude: place.lat, longitude: place.lon)
        Section {
            ForEach(evenings, id: \.sunset) { e in
                VStack(alignment: .leading, spacing: 3) {
                    Text(Fmt.dayMonth(Date(unixMilliseconds: e.sunset), tz: place.zone)).font(.headline)
                    Text(L("nature.crescentCats.\(e.category)"))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(["A", "B"].contains(e.category) ? Theme.accent : Theme.muted)
                    Text(detail(e)).font(.caption).foregroundStyle(Theme.muted)
                }
            }
        } header: { Text(L("nature.crescentHeading")) } footer: {
            VStack(alignment: .leading, spacing: 4) {
                Text(T("nature.crescentLead", place.name, Fmt.shortDateTime(Date(unixMilliseconds: conj), tz: place.zone)))
                Text(L("nature.crescentNote"))
            }
        }
    }

    private func detail(_ e: Nature.CrescentEvening) -> String {
        var parts = ["☀︎ " + place.hm(Date(unixMilliseconds: e.sunset))]
        if let ms = e.moonset {
            let lag = e.lag ?? 0
            parts.append("☾ " + place.hm(Date(unixMilliseconds: ms)) + " (" + (lag > 0 ? T("nature.crescentLag", Int(lag.rounded())) : L("nature.crescentBefore")) + ")")
        }
        if e.age > 0 { parts.append(T("nature.crescentAge", Int(e.age.rounded()))) }
        return parts.joined(separator: " · ")
    }
}
