import SwiftUI
import SaatCore

/// Vakitler sekmesi: il, sıradaki vakte kalan süre, bugünün vakitleri, aylık çizelge, imsakiye, bildirimler.
struct PrayerTab: View {
    @AppStorage(NotificationPrefs.enabledKey) private var notifyOn = true
    /// Ekran görüntüsü için: -openNotifications ile ayar penceresi açık başlar
    @State private var showNotify = ProcessInfo.processInfo.arguments.contains("-openNotifications")
    @State private var sharing = false
    /// İbadet bölümünün altındaki satırlardan açılan sayfalar
    @State private var route: PrayerRoute?

    enum PrayerRoute: Hashable { case imsakiye, more }
    /// Kayıtlı yerler arasında sağa sola kaydırma (1 Ocak 2027, patronun isteği; hava sayfasıyla aynı kural ve varsayılan)
    @AppStorage(SavedPlaces.key) private var savedRaw = ""
    @State private var page = 0

    var body: some View {
        NavigationStack {
            TimelineView(.periodic(from: .now, by: 1)) { context in
                let current = PlaceModel.shared.place
                let places = WeatherPlaces.list(current, saved: savedRaw)
                TabView(selection: $page) {
                  ForEach(Array(places.enumerated()), id: \.offset) { i, place in
                  ScrollView {
                    VStack(spacing: 24) {
                        // Bugünün vakitleri Yatsı'ya kadar kaydırmadan görünsün (16 Kasım 2026, sahibin isteği): panel sıkı
                        PrayerPanel(now: context.date, place: place, index: i, count: places.count,
                                    onHome: { withAnimation { page = 0 } }) { route = .imsakiye }
                            // Yer değişince ya da vakit girince kilit ekranındaki sayaç ileri taşınır
                            .onChange(of: place.name) { LiveActivities.sync() }
                            .onChange(of: place.schedule.next(after: context.date)?.at) { LiveActivities.sync() }
                        // En altta iki düğme: Bildirimler ve Daha fazla (27 Aralık 2026, patronun isteği; "Daha fazla" kendi sayfasında)
                        HStack(spacing: 10) {
                            bottomButton(notifyOn ? "bell.fill" : "bell", L("settings.notifications")) { showNotify = true }
                            bottomButton("square.grid.2x2.fill", L("common.more")) { route = .more }
                        }
                    }
                    .padding(.horizontal, 20)
                    .padding(.top, 6).padding(.bottom, 20)
                    .frame(maxWidth: 560)
                    .frame(maxWidth: .infinity)
                  }
                  .tag(i)
                  }
                }
                .tabViewStyle(.page(indexDisplayMode: .never))
                .onChange(of: current.id) { _, _ in page = 0 }
                .background(AppBackdrop().ignoresSafeArea())
            }
            // Başlık yok (27 Aralık 2026, patronun isteği); hava sayfası gibi
            .navigationBarTitleDisplayMode(.inline)
            .navigationDestination(item: $route) { r in
                let place = PlaceModel.shared.place
                switch r {
                case .more: PrayerMoreView(place: place, sharing: $sharing)
                case .imsakiye:
                    if let ramadan = CalendarData.shared.nextRamadan(from: CalendarDay(Date())) {
                        ImsakiyeView(place: place, ramadan: ramadan)
                    }
                }
            }
            .sheet(isPresented: $showNotify) { NotificationSettingsView() }
            .sheet(isPresented: $sharing) {
                let place = PlaceModel.shared.place, now = Date()
                ShareCardSheet(title: L("share.prayer")) { PrayerShareCard(place: place, now: now) }
            }
        }
    }
}

extension PrayerTab {
    /// Vakitler'in altındaki iki düğmeden biri (çerçeveli, yarım genişlik)
    func bottomButton(_ icon: String, _ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: icon)
                Text(title).font(.system(size: 16, weight: .semibold)).lineLimit(1).minimumScaleFactor(0.8)
            }
            .foregroundStyle(Theme.accent)
            .frame(maxWidth: .infinity, minHeight: 48)
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Theme.accent, lineWidth: 1))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

/// Konum seçimi, sıradaki vakte kalan süre ve bugünün vakitleri
struct PrayerPanel: View {
    let now: Date
    let place: AppPlace
    var index = 0
    var count = 1
    var onHome: () -> Void = {}
    var openImsakiye: () -> Void = {}
    @State private var trackVersion = 0
    @AppStorage(TrackX.inlineKey) private var inlineOn = true
    /// "Kıldım" işaretleri yalnız seçili yerin sayfasında
    private var inline: Bool { inlineOn && index == 0 }

    var body: some View {
        let schedule = place.schedule
        let next = schedule.next(after: now)
        VStack(alignment: .leading, spacing: 12) {
            // Konum hava sayfasındaki gibi sağ üstte, köşeden içeride (27 Aralık 2026, patronun isteği; Android'de de aynı)
            // Konum sağ üstte, köşeden içeride, solu boş (27–29 Aralık 2026, patronun isteği; Android'de de aynı)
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
            .padding(.trailing, 6)
            // Sayfa noktaları (kayıtlı yerlerin hızlı geçiş düğmeleri kalktı: sağ üstteki yerle karışıyordu)
            if count > 1 {
                HStack(spacing: 6) {
                    ForEach(0..<count, id: \.self) { i in
                        Circle().fill(Theme.text.opacity(i == index ? 1 : 0.35)).frame(width: 7, height: 7)
                    }
                }
                .frame(maxWidth: .infinity).padding(.top, -10).accessibilityHidden(true)
            }
            VStack(alignment: .leading, spacing: 4) {
                // Bugünün miladi ve hicri tarihi büyük (Diyanet takvimi)
                Text(Fmt.longDate(now, tz: place.zone))
                    .font(AppFonts.serif ? .custom("Literata-SemiBold", size: 24, relativeTo: .title2) : .system(size: 24, weight: .semibold))
                    .foregroundStyle(Theme.text)
                if let h = Hijri.date(now, timeZone: place.zone) {
                    Text(h.text).font(.system(size: 19)).foregroundStyle(Theme.text)
                }
            }
            UpcomingReligiousLine(today: CalendarDay(now, timeZone: place.zone), big: true)
            if let next {
                SkyCountdown(entries: schedule.entries(on: now), next: next, now: now)
            }
            // Kâbe ve tavaf (27 Aralık 2026, patronun isteği); Android'de de aynı
            // Üstünde ve altında biraz boşluk (29 Aralık 2026, patronun isteği)
            TawafView().padding(.vertical, 6)
            // Ramazan kartı (26 Aralık 2026): yalnız Şaban'ın son haftası, Ramazan ve bayramın ilk günü
            if index == 0 { RamadanCard(place: place, now: now, openImsakiye: openImsakiye) }

            VStack(spacing: 0) {
                // Başlıksız: sayfa kaydırmadan sığar (29 Aralık 2026)
                // Kemenag'ın ek satırları: ihtiyat imsakı sabahtan önce, duha güneşten sonra (yalnız o yöntemde)
                let extra = place.extraRows(on: now)
                ForEach(schedule.entries(on: now)) { entry in
                    let isNext = entry.at == next?.at
                    if entry.prayer == .fajr, let at = extra?.imsak { PrayerSubRow(label: L("prayer.method.rowImsak"), time: place.hm(at)) }
                    HStack(spacing: 10) {
                        LineIcon(name: prayerLineIcon(entry.prayer), size: 22,
                                 c1: isNext ? Theme.accent : Theme.muted, c2: isNext ? Theme.accent : Theme.muted)
                            .accessibilityHidden(true)
                        Text(entry.prayer.localizedName)
                        Spacer()
                        Text(place.hm(entry.at))
                            .monospacedDigit()
                            .environment(\.layoutDirection, .leftToRight)
                        if inline {
                            PrayedMark(day: CalendarDay(now, timeZone: place.zone), entry: entry, now: now, version: $trackVersion)
                        }
                    }
                    .font(.body.weight(isNext ? .bold : .regular))
                    .foregroundStyle(Theme.text)
                    .padding(.vertical, inline ? 3 : 7)
                    .padding(.horizontal, 14)
                    .background(isNext ? Theme.accentSoft : .clear, in: RoundedRectangle(cornerRadius: 10))
                    if entry.prayer == .sunrise, let at = extra?.duha { PrayerSubRow(label: L("prayer.method.rowDuha"), time: place.hm(at)) }
                    if entry.prayer == .asr, let alt = place.altAsr(on: now) {
                        PrayerSubRow(label: L(alt.hanafi ? "prayer.asrHanafiAlt" : "prayer.asrShafi"), time: place.hm(alt.at))
                    }
                }
                if inline {
                    PrayedSummary(day: CalendarDay(now, timeZone: place.zone), entries: schedule.entries(on: now), now: now, version: $trackVersion)
                        .padding(.horizontal, 14)
                }
            }
            // Bayram namazı (Diyanet: güneş + 38 dk), ezani saat ve Türkiye Takvimi ek vakitleri yalnız Diyanet yönteminde
            let diyanet = PrayerMethod.isDiyanet(place)
            if diyanet { BayramRow(place: place, now: now) }
            // Günün hadisi takvim yaprağından buraya (1 Ocak 2027, patronun isteği)
            if index == 0, let h = Hadiths.today(CalendarDay(now, timeZone: place.zone)) {
                Text(L("hadith.today")).font(.headline).foregroundStyle(Theme.text).frame(maxWidth: .infinity, alignment: .leading)
                HadithCard(h: h)
            }
        }
    }
}

/// Vakit listesinde ikincil satır (Kemenag'ın ihtiyat imsakı ve duhası)
struct PrayerSubRow: View {
    let label: String
    let time: String
    var body: some View {
        HStack {
            Text(label)
            Spacer()
            Text(time).monospacedDigit().environment(\.layoutDirection, .leftToRight)
        }
        .font(.subheadline)
        .foregroundStyle(Theme.muted)
        .padding(.vertical, 4)
        .padding(.leading, 46)
        .padding(.trailing, 14)
    }
}

/// Kerahat vakitleri (rakip analizi #12; sitedeki namaz sayfasıyla aynı): güneş vaktinden sonra, öğleden ve akşamdan önce
/// yaklaşık 45 dk (`PrayerTimes.kerahatMinutes`; Diyanet'in yayımladığı bir dakika ölçüsü yok, notta yazar).
struct KerahatBox: View {
    let entries: [PrayerSchedule.Entry]
    let place: AppPlace
    @State private var open = false

    var body: some View {
        let at = { (p: Prayer) in entries.first(where: { $0.prayer == p })?.at }
        if let sr = at(.sunrise), let dh = at(.dhuhr), let mg = at(.maghrib) {
            let k = TimeInterval(PrayerTimes.kerahatMinutes * 60)
            let rows: [(String, Date, Date)] = [("israk", sr, sr + k), ("istiva", dh - k, dh), ("isfirar", mg - k, mg)]
            DisclosureGroup(isExpanded: $open) {
                VStack(alignment: .leading, spacing: 8) {
                    ForEach(Array(rows.enumerated()), id: \.offset) { _, row in
                        HStack {
                            Text(L("prayer.kerahatNames." + row.0))
                            Spacer()
                            Text(place.hm(row.1) + "–" + place.hm(row.2))
                                .monospacedDigit()
                                .environment(\.layoutDirection, .leftToRight)
                        }
                    }
                    HowItWorks(sections: [(L("prayer.kerahatHeading"), L("prayer.kerahatNote"))])
                }
                .padding(.top, 8)
            } label: {
                Text(L("prayer.kerahatHeading")).font(.subheadline.weight(.semibold)).foregroundStyle(Theme.text)
            }
            .tint(Theme.accent)
            .card()
        }
    }
}

/// Yerel gün + ondalık saat (gece yarısından) → an
func localInstant(_ d: CalendarDay, _ hours: Double, _ zone: TimeZone) -> Date {
    var cal = Calendar(identifier: .gregorian)
    cal.timeZone = zone
    let start = cal.date(from: DateComponents(year: d.year, month: d.month, day: d.day)) ?? Date()
    return start.addingTimeInterval((hours * 60).rounded() * 60)
}

/// Ramazan'da ikinci sayaç (2. analiz #55): iftara ya da sahura (imsak) kalan süre, saniyede bir
struct RamadanCountdown: View {
    let place: AppPlace

    private func target(_ now: Date) -> (String, Date)? {
        let entries = place.schedule.entries(on: now) + place.schedule.entries(on: now.addingTimeInterval(86_400))
        guard let next = entries.first(where: { ($0.prayer == .maghrib || $0.prayer == .fajr) && $0.at > now }),
              Hijri.date(next.at, timeZone: place.zone)?.month == 9 else { return nil }
        return (next.prayer.ramadanName(at: next.at, zone: place.zone), next.at)
    }

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { ctx in
            if let t = target(ctx.date) {
                Text(T("prayer.ramadanLeft", t.0, Fmt.countdown(Int(t.1.timeIntervalSince(ctx.date)))))
                    .font(.headline.monospacedDigit())
                    .foregroundStyle(Theme.accent)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .card()
            }
        }
    }
}

/// Ezani (alaturka) saat (2. analiz #121): son akşam vakti 12.00 sayılır (sitedeki namaz sayfasıyla aynı)
struct EzaniRow: View {
    let place: AppPlace
    let now: Date

    private func maghrib(_ d: CalendarDay) -> Date? {
        guard let m = PrayerTimes.times(year: d.year, month: d.month, day: d.day, latitude: place.lat, longitude: place.lon, timeZone: place.zone).maghrib else { return nil }
        return localInstant(d, m, place.zone)
    }
    private var text: String? {
        let today = CalendarDay(now, timeZone: place.zone)
        var ref = maghrib(today)
        if let r = ref, now < r { ref = maghrib(today.adding(days: -1)) }
        guard let start = ref else { return nil }
        let m = max(0, Int(now.timeIntervalSince(start) / 60))
        let h = (m / 60) % 12
        return T("prayer.ezani", String(format: "%02d:%02d", h == 0 ? 12 : h, m % 60))
    }

    var body: some View {
        if let text {
            Text(text)
                .font(.footnote)
                .foregroundStyle(Theme.muted)
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityHint(L("prayer.ezaniNote"))
        }
    }
}

/// Bayram namazı (2. analiz #56): bayramın ilk günü öğleye kadar, arefe günü "yarın"; Diyanet kuralı güneş + 38 dk
struct BayramRow: View {
    let place: AppPlace
    let now: Date

    private func isBayram(_ d: CalendarDay) -> Bool {
        CalendarData.shared.events(on: d).contains { $0.key == "rb1" || $0.key == "kb1" }
    }
    private func day(_ d: CalendarDay) -> PrayerDay {
        PrayerTimes.times(year: d.year, month: d.month, day: d.day, latitude: place.lat, longitude: place.lon, timeZone: place.zone)
    }
    private var text: String? {
        let today = CalendarDay(now, timeZone: place.zone)
        if isBayram(today) {
            let pd = day(today)
            guard let dh = pd.dhuhr, now < localInstant(today, dh, place.zone), let b = PrayerTimes.bayram(pd) else { return nil }
            return L("prayer.bayram") + ": " + place.hm(localInstant(today, b, place.zone))
        }
        let tom = today.adding(days: 1)
        if isBayram(tom), let b = PrayerTimes.bayram(day(tom)) {
            return T("prayer.bayramTomorrow", place.hm(localInstant(tom, b, place.zone)))
        }
        return nil
    }

    var body: some View {
        if let text {
            VStack(alignment: .leading, spacing: 4) {
                Text(text).font(.headline).foregroundStyle(Theme.text)
                HowItWorks(sections: [(L("prayer.bayram"), L("prayer.bayramNote"))])
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .card()
        }
    }
}

/// Ek vakitler (2. analiz #59; Türkiye Takvimi tanımlarıyla yaklaşık, sitedeki namaz sayfasıyla aynı): açılır kutu
struct ExtraTimesBox: View {
    let place: AppPlace
    let day: CalendarDay
    @State private var open = false

    var body: some View {
        DisclosureGroup(isExpanded: $open) {
            VStack(alignment: .leading, spacing: 8) {
                ForEach(rows, id: \.0) { row in
                    HStack {
                        Text(L("prayer.extraNames." + row.0))
                        Spacer()
                        Text(row.1.map { place.hm(localInstant(day, $0, place.zone)) } ?? "–")
                            .monospacedDigit()
                            .environment(\.layoutDirection, .leftToRight)
                    }
                }
                HowItWorks(sections: [(L("prayer.extraHeading"), L("prayer.extraNote"))])
            }
            .padding(.top, 8)
        } label: {
            Text(L("prayer.extraHeading")).font(.subheadline.weight(.semibold)).foregroundStyle(Theme.text)
        }
        .tint(Theme.accent)
        .card()
    }

    private var rows: [(String, Double?)] {
        guard open else { return [] }
        var utc = Calendar(identifier: .gregorian)
        utc.timeZone = TimeZone(secondsFromGMT: 0)!
        let noon = utc.date(from: DateComponents(year: day.year, month: day.month, day: day.day, hour: 12)) ?? Date()
        let off = Double(place.zone.secondsFromGMT(for: noon)) / 3600
        let pd = PrayerTimes.times(year: day.year, month: day.month, day: day.day, latitude: place.lat, longitude: place.lon, utcOffset: off)
        let e = PrayerTimes.extraTimes(year: day.year, month: day.month, day: day.day, latitude: place.lat, longitude: place.lon, utcOffset: off, times: pd)
        let asr2 = PrayerTimes.times(year: day.year, month: day.month, day: day.day, latitude: place.lat, longitude: place.lon,
                                     utcOffset: off, parameters: .method("diyanet", hanafi: true)).asr
        return [("israk", e.israk), ("duha", e.duha), ("asrSani", asr2), ("isfirar", e.isfirar), ("istibak", e.istibak),
                ("isaSani", e.isaSani), ("midnight", e.midnight), ("tahajjud", e.tahajjud), ("seher", e.seher)]
    }
}

/// Aylık vakit çizelgesi (sitedeki gibi): her gün altı vakit, bugün vurgulu
struct MonthlyPrayerView: View {
    let place: AppPlace
    @State private var month = CalendarDay(Date()).firstOfMonth

    var body: some View {
        let schedule = place.schedule
        let today = place.today
        let days = (0..<CalendarDay.daysIn(month.year, month.month)).map { month.adding(days: $0) }
        ScrollView {
            VStack(spacing: 12) {
                HStack {
                    Button { month = month.adding(months: -1) } label: { Image(systemName: "chevron.backward") }
                        .accessibilityLabel(L("prayer.prevMonth"))
                    Spacer()
                    Text(Fmt.monthTitle(month.year, month.month)).font(.headline)
                    Spacer()
                    Button { month = month.adding(months: 1) } label: { Image(systemName: "chevron.forward") }
                        .accessibilityLabel(L("prayer.nextMonth"))
                }
                .foregroundStyle(Theme.accent)
                Text(place.name)
                    .font(.subheadline)
                    .foregroundStyle(Theme.muted)
                // Kemenag'da ihtiyat imsakı ve duha sütunları da var
                let sub = place.extraRows(on: Date()) != nil
                Grid(horizontalSpacing: 6, verticalSpacing: 0) {
                    GridRow {
                        Text(L("prayer.colDay")).gridColumnAlignment(.leading)
                        ForEach(Prayer.allCases, id: \.self) { p in
                            if sub && p == .fajr { Text(L("prayer.method.rowImsak")).lineLimit(1).minimumScaleFactor(0.6) }
                            Text(p.localizedName).lineLimit(1).minimumScaleFactor(0.6)
                            if sub && p == .sunrise { Text(L("prayer.method.rowDuha")).lineLimit(1).minimumScaleFactor(0.6) }
                        }
                    }
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(Theme.muted)
                    .padding(.vertical, 6)
                    ForEach(days, id: \.self) { d in
                        let entries = schedule.entries(on: d.noon(in: place.zone))
                        let isToday = d == today
                        let x = sub ? place.extraRows(on: d.noon(in: place.zone)) : nil
                        GridRow {
                            Text("\(d.day) " + L("calendar.weekdaysShort.\(d.weekday)"))
                                .gridColumnAlignment(.leading)
                            ForEach(Prayer.allCases, id: \.self) { p in
                                if sub && p == .fajr { Text(x?.imsak.map { place.hm($0) } ?? "–") }
                                Text(entries.first { $0.prayer == p }.map { place.hm($0.at) } ?? "–")
                                if sub && p == .sunrise { Text(x?.duha.map { place.hm($0) } ?? "–") }
                            }
                        }
                        .font(.caption.weight(isToday ? .bold : .regular).monospacedDigit())
                        .foregroundStyle(Theme.text)
                        .padding(.vertical, 7)
                        .background(isToday ? Theme.accentSoft : .clear)
                    }
                }
                .environment(\.layoutDirection, .leftToRight)
            }
            .padding(16)
        }
        .background(AppBackdrop().ignoresSafeArea())
        .navigationTitle(L("prayer.monthly"))
        // Vakitler'in alt sayfalarında başlık görünür (28 Aralık 2026, soru 13)
        .navigationBarTitleDisplayMode(.large)
    }
}

/// İmsakiye: Ramazan boyunca imsak ve iftar; görsel olarak paylaşılabilir
struct ImsakiyeView: View {
    let place: AppPlace
    let ramadan: CalendarData.Ramadan
    @Environment(\.displayScale) private var displayScale
    @State private var image: UIImage?

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                ImsakiyeCard(place: place, ramadan: ramadan)
                if let image {
                    ShareLink(item: Image(uiImage: image),
                              preview: SharePreview(T("imsakiye.title", ramadan.from.year), image: Image(uiImage: image))) {
                        Label(L("imsakiye.share"), systemImage: "square.and.arrow.up")
                            .font(.headline)
                    }
                    .tint(Theme.accent)
                }
            }
            .padding(16)
        }
        .background(AppBackdrop().ignoresSafeArea())
        .navigationTitle(T("imsakiye.title", ramadan.from.year))
        .navigationBarTitleDisplayMode(.large)
        .task {
            let renderer = ImageRenderer(content: ImsakiyeCard(place: place, ramadan: ramadan).frame(width: 390))
            renderer.scale = max(displayScale, 2)
            image = renderer.uiImage
        }
    }
}

/// İmsakiye görseli: başlık, il, hesap yöntemi, gün gün altı vakit, imza
struct ImsakiyeCard: View {
    let place: AppPlace
    let ramadan: CalendarData.Ramadan

    var body: some View {
        let schedule = place.schedule
        let today = place.today
        VStack(spacing: 10) {
            Image(systemName: "moon.stars.fill")
                .font(.largeTitle)
                .foregroundStyle(Theme.accent)
            Text(T("imsakiye.title", ramadan.from.year))
                .font(.title2.weight(.bold))
            Text(place.name)
                .font(.headline)
                .foregroundStyle(Theme.accent)
            // Hesap yöntemi (26 Aralık 2026: paylaşılan görselde hangi takvimle hesaplandığı yazar; Android ve siteyle aynı)
            Text(PrayerMethod.label(place))
                .font(.caption)
                .foregroundStyle(Theme.muted)
            // Altı vakit (Android ve sitedeki imsakiyeyle aynı sütunlar; akşam sütunu "İftar")
            Grid(horizontalSpacing: 6, verticalSpacing: 0) {
                GridRow {
                    Text(L("prayer.colDay")).gridColumnAlignment(.leading)
                    Text("").gridColumnAlignment(.leading)
                    Text(place.extraRows(on: Date()) != nil ? L("prayer.method.rowImsak") : Prayer.fajr.localizedName)
                    Text(Prayer.sunrise.localizedName)
                    Text(Prayer.dhuhr.localizedName)
                    Text(Prayer.asr.localizedName)
                    Text(L("imsakiye.iftar"))
                    Text(Prayer.isha.localizedName)
                }
                .font(.caption2.weight(.semibold))
                .foregroundStyle(Theme.muted)
                .lineLimit(1).minimumScaleFactor(0.7)
                .padding(.vertical, 6)
                ForEach(Array(ramadan.days.enumerated()), id: \.offset) { i, d in
                    let entries = schedule.entries(on: d.noon(in: place.zone))
                    let t: (Prayer) -> String = { p in entries.first { $0.prayer == p }.map { place.hm($0.at) } ?? "–" }
                    GridRow {
                        Text(T("imsakiye.day", i + 1))
                        Text(Fmt.dayMonth(d.noon(in: place.zone), tz: place.zone) + " " + L("calendar.weekdaysShort.\(d.weekday)"))
                        Text(place.extraRows(on: d.noon(in: place.zone))?.imsak.map { place.hm($0) } ?? t(.fajr))
                        Text(t(.sunrise))
                        Text(t(.dhuhr))
                        Text(t(.asr))
                        Text(t(.maghrib)).fontWeight(.semibold)
                        Text(t(.isha))
                    }
                    .font(.caption2.weight(d == today ? .bold : .regular).monospacedDigit())
                    .lineLimit(1).minimumScaleFactor(0.7)
                    .padding(.vertical, 3)
                    .background(d == today ? Theme.accentSoft : (i % 2 == 0 ? Theme.surface2.opacity(0.6) : .clear))
                }
            }
            Text(L("brand.product") + " · time.bumba.tr")
                .font(.caption2)
                .foregroundStyle(Theme.muted)
                .padding(.top, 6)
        }
        .foregroundStyle(Theme.text)
        .padding(18)
        .background(Theme.surface, in: RoundedRectangle(cornerRadius: 18))
    }
}

/// Vakitler › Daha fazla (27 Aralık 2026, patronun isteği: ayrı sayfa): ibadet bölümleri ve vakit araçları
private struct PrayerMoreView: View {
    let place: AppPlace
    @Binding var sharing: Bool

    var body: some View {
        ScrollView {
            rows.padding(.horizontal, 20).padding(.vertical, 12)
                .frame(maxWidth: 560).frame(maxWidth: .infinity)
        }
        .background(AppBackdrop().ignoresSafeArea())
        .navigationTitle(L("common.more"))
    }

    private var rows: some View {
        VStack(spacing: 4) {
            // Bu sayfadan açılanlar yığına eklenir; geri dönünce yine "Daha fazla"
            link("compass", L("qibla.title")) { QiblaView() }
            link("book", L("quran.title")) { QuranView() }
            link("beads", L("zikir.title")) { ZikirView() }
            link("checklist", L("track.title")) { TrackerView() }
            link("hands", L("readings.title")) { ReadingsView(start: "duas") }
            link("guide", L("guide.title")) { PrayerGuideView() }
            link("kaaba", L("kaaba.h1")) { KaabaView() }
            link("coin", L("zakat.title")) { ZakatView() }
            // Dini günler Takvim'den buraya (1 Ocak 2027, patronun isteği)
            link("star_crescent", L("relday.title")) { ReligiousDaysView() }
            // Tebrik kartları Tümü'den buraya (28 Aralık 2026, patronun isteği)
            link("love_letter", L("greet.title")) { GreetingView() }
            // Ayrıntılar, Vakitleri paylaş ve Diğer ibadet bölümleri (Miras, Elifba) kalktı (28 Aralık 2026, patronun kararı, soru 16)
            link("calendar", L("prayer.monthly")) { MonthlyPrayerView(place: place) }
            // "Vakit hesaplama: Diyanet" (soru 14)
            link("sliders", L("prayer.method.app"), PrayerMethod.name(PrayerMethod.id(for: place))) {
                PrayerMethodView()
            }
            if let ramadan = CalendarData.shared.nextRamadan(from: CalendarDay(Date())) {
                link("night", T("imsakiye.title", ramadan.from.year)) { ImsakiyeView(place: place, ramadan: ramadan) }
            }
        }
        .card(padding: 12)
    }

    private func link<D: View>(_ icon: String, _ title: String, _ value: String? = nil, @ViewBuilder _ dest: @escaping () -> D) -> some View {
        NavigationLink { dest() } label: { label(icon, title, value) }.buttonStyle(.plain)
    }

    private func label(_ icon: String, _ title: String, _ value: String? = nil) -> some View {
        HStack(spacing: 12) {
            DuoChip(name: icon, color: Theme.gold, box: 32, glyph: 19)
            // Değer başlığın altında (uzun kurum adı başlığı bölmesin)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).foregroundStyle(Theme.text)
                if let value { Text(value).font(.footnote).foregroundStyle(Theme.muted).lineLimit(1) }
            }
            Spacer(minLength: 8)
            Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(Theme.muted)
        }
        .frame(minHeight: 44)
        .contentShape(Rectangle())
    }
}
