import SwiftUI
import SaatCore

/*
 * Ramazan (26 Aralık 2026, Ramazan rakip analizi; docs/ramazan-rakip-analizi-2026-12.md ilk 10 iş): yeni kare ya da sekme
 * açılmaz; Vakitler'in üstünde yalnız mevsiminde görünen tek bir kart. Şaban'ın son haftasında (hazırlık), Ramazan boyunca
 * ve bayramın ilk günü görünür. İçinde: iftar/sahur sayacı, Ramazan başlangıç günü (hicri ±1), imsakiye, bugünün orucu ve
 * mazeret, teravih işareti, hatim planı, son on gece (teheccüd/seher saatleri, seher alarmı), sahur alarmı.
 * Hüküm verilmez; tarih ve rekât tartışmalarında "yerel caminize göre" denir. Android'deki Ramadan.kt ile aynı anahtarlar.
 */
enum Ramadan {
    enum Phase { case none, soon, during, eid }
    static let soonDays = 7

    struct State: Equatable {
        var phase: Phase
        var day = 0, daysLeft = 0, length = 30
        var start: CalendarDay?
    }

    /// Uygulamanın hicri takvimine göre (seçili takvim ve ±1 düzeltmesi dahil)
    static func state(_ today: CalendarDay) -> State {
        guard let h = Hijri.date(year: today.year, month: today.month, day: today.day) else { return State(phase: .none) }
        if h.month == 9 {
            let m = Hijri.month(year: h.year, month: 9)
            let start = m.map { CalendarDay($0.first.0, $0.first.1, $0.first.2) } ?? today.adding(days: -(h.day - 1))
            let len = m?.length ?? 30
            return State(phase: .during, day: h.day, daysLeft: len - h.day, length: len, start: start)
        }
        // Bayram: Şevval'in ilk üç günü (bayram namazı ilk gün, Ramazan özeti üç gün)
        if h.month == 10 && h.day <= 3 { return State(phase: .eid, day: h.day) }
        if h.month == 8, let m = Hijri.month(year: h.year, month: 9) {
            let start = CalendarDay(m.first.0, m.first.1, m.first.2)
            let left = start.dayNumber - today.dayNumber
            if (1...soonDays).contains(left) { return State(phase: .soon, daysLeft: left, start: start) }
        }
        return State(phase: .none)
    }

    private static func obj(_ key: String) -> [String: Any] {
        guard let s = UserDefaults.standard.string(forKey: key), let d = s.data(using: .utf8),
              let o = try? JSONSerialization.jsonObject(with: d) as? [String: Any] else { return [:] }
        return o
    }
    private static func save(_ key: String, _ o: [String: Any]) {
        if let d = try? JSONSerialization.data(withJSONObject: o, options: [.sortedKeys]), let s = String(data: d, encoding: .utf8) {
            UserDefaults.standard.set(s, forKey: key)
        }
    }

    // Mazeretli günler: tarih → sebep; işaretlenince o sebebin kaza orucu bir artar
    static let excusedKey = "ramadan.excused"
    static func excused(_ d: CalendarDay) -> String? { obj(excusedKey)[d.iso] as? String }
    static func setExcused(_ d: CalendarDay, _ reason: String?) {
        var o = obj(excusedKey)
        if let old = o[d.iso] as? String { Tracker.setKaza("fast.\(old)", Tracker.kaza("fast.\(old)") - 1) }
        if let r = reason {
            o[d.iso] = r
            Tracker.setKaza("fast.\(r)", Tracker.kaza("fast.\(r)") + 1)
            Tracker.setFasted(d, false)
        } else { o.removeValue(forKey: d.iso) }
        save(excusedKey, o)
    }

    // Teravih: tarih → rekât (8 ya da 20)
    static let tarawihKey = "ramadan.tarawih"
    static func tarawih(_ d: CalendarDay) -> Int { (obj(tarawihKey)[d.iso] as? NSNumber)?.intValue ?? 0 }
    static func setTarawih(_ d: CalendarDay, _ n: Int) {
        var o = obj(tarawihKey)
        if n == 0 { o.removeValue(forKey: d.iso) } else { o[d.iso] = n }
        save(tarawihKey, o)
    }

    /// Hatim planı: `ramadan.hatim` = {"y": hicri yıl, "done": okunan cüz}
    static let hatimKey = "ramadan.hatim"
    static func hatim(_ year: Int) -> Int? {
        let o = obj(hatimKey)
        guard (o["y"] as? NSNumber)?.intValue == year else { return nil }
        return max(0, min(30, (o["done"] as? NSNumber)?.intValue ?? 0))
    }
    static func setHatim(_ year: Int, _ done: Int?) {
        guard let done else { UserDefaults.standard.removeObject(forKey: hatimKey); return }
        save(hatimKey, ["y": year, "done": max(0, min(30, done))])
    }
    /// Bugün okunacak cüz: kalan / kalan gün, yukarı yuvarlanır (geride kalınca artar)
    static func hatimToday(done: Int, daysLeft: Int) -> Int {
        done >= 30 ? 0 : Int((Double(30 - done) / Double(max(1, daysLeft))).rounded(.up))
    }

    /// Ramazan sonu özeti (yalnız cihazdaki işaretlerden): oruç, mazeret, teravih, hatim
    struct Summary { var fasted = 0, excused = 0, tarawih = 0; var hatim: Int? }
    static func summary(hijriYear: Int) -> Summary? {
        guard let m = Hijri.month(year: hijriYear, month: 9) else { return nil }
        let start = CalendarDay(m.first.0, m.first.1, m.first.2)
        let days = (0..<m.length).map { start.adding(days: $0) }
        let ex = obj(excusedKey), tr = obj(tarawihKey)
        return Summary(fasted: days.filter { Tracker.fasted($0) }.count, excused: days.filter { ex[$0.iso] != nil }.count,
                       tarawih: days.filter { tr[$0.iso] != nil }.count, hatim: hatim(hijriYear))
    }

    /// Gecenin son üçte biri (teheccüd) ve altıda biri (seher): akşamdan imsaka gece
    static func night(_ place: AppPlace, evening: CalendarDay) -> (tahajjud: Date, seher: Date)? {
        let s = place.schedule
        guard let mg = s.entries(on: evening.noon(in: place.zone)).first(where: { $0.prayer == .maghrib })?.at,
              let fj = s.entries(on: evening.adding(days: 1).noon(in: place.zone)).first(where: { $0.prayer == .fajr })?.at else { return nil }
        let len = fj.timeIntervalSince(mg)
        guard len > 0 else { return nil }
        return (mg.addingTimeInterval(len * 2 / 3), mg.addingTimeInterval(len * 5 / 6))
    }
}

/// Ramazan alarmları (iOS 26+ AlarmKit, daha eskide bildirim): sahur alarmı Ramazan boyunca imsaktan `ramadan.sahur` dk
/// önce, seher alarmı son on gecede (`ramadan.seher`). Uygulama arka planda askıya alındığı için önümüzdeki günler önceden
/// kurulur (açılış, arka plan yenilemesi, ayar değişimi).
enum RamadanAlarms {
    static let sahurKey = "ramadan.sahur", seherKey = "ramadan.seher"
    private static let idsKey = "ramadan.alarm.ids"
    static let sahurChoices = [0, 30, 45, 60, 90]
    static var sahurLead: Int { UserDefaults.standard.integer(forKey: sahurKey) }
    static var seher: Bool { UserDefaults.standard.bool(forKey: seherKey) }

    static func plan(now: Date = Date(), place: AppPlace = AppPlace.stored()) -> [(String, Date)] {
        var out: [(String, Date)] = []
        let today = CalendarDay(now, timeZone: place.zone)
        for i in -1..<10 {
            let d = today.adding(days: i)
            guard let h = Hijri.date(year: d.year, month: d.month, day: d.day), h.month == 9 else { continue }
            if sahurLead > 0, i >= 0,
               let f = place.schedule.entries(on: d.noon(in: place.zone)).first(where: { $0.prayer == .fajr })?.at {
                let at = f.addingTimeInterval(-Double(sahurLead) * 60)
                if at > now { out.append((L("ramadan.sahurAlarm"), at)) }
            }
            if seher, h.day >= 20, let n = Ramadan.night(place, evening: d), n.seher > now {
                out.append((L("ramadan.seherAlarmTitle"), n.seher))
            }
        }
        return out.sorted { $0.1 < $1.1 }
    }

    @MainActor static func sync() async {
        for id in (UserDefaults.standard.stringArray(forKey: idsKey) ?? []).compactMap(UUID.init(uuidString:)) { AlarmCenter.cancel(id: id) }
        var ids: [String] = []
        for (title, at) in (NotifyAll.on ? plan() : []).prefix(12) {
            let id = UUID()
            await AlarmCenter.schedule(id: id, at: at, title: title)
            ids.append(id.uuidString)
        }
        UserDefaults.standard.set(ids, forKey: idsKey)
    }
}

/// Vakitler'in üstündeki Ramazan kartı; mevsimi değilse hiçbir şey çizmez
struct RamadanCard: View {
    let place: AppPlace
    let now: Date
    var openImsakiye: () -> Void
    @State private var version = 0
    @State private var pickReason = false
    @State private var showGreet = false

    var body: some View {
        let today = CalendarDay(now, timeZone: place.zone)
        let st = Ramadan.state(today)
        if st.phase != .none {
            VStack(alignment: .leading, spacing: 10) {
                Text(st.phase == .soon ? T("ramadan.soon", st.daysLeft) : st.phase == .during ? T("ramadan.day", st.day) : L("ramadan.eid"))
                    .font(AppFonts.serif ? .custom("Literata-Medium", size: 19, relativeTo: .headline) : .headline)
                    .foregroundStyle(Theme.text)
                switch st.phase {
                case .during:
                    countdown(today)
                    fastRow(today)
                    tarawihRow(today)
                    hatimRow(Hijri.date(year: today.year, month: today.month, day: today.day)?.year ?? 0, daysLeft: st.length - st.day + 1)
                    if st.day >= 19 { lastTen(today, day: st.day) }
                case .soon:
                    Text(L("ramadan.soonNote")).font(.footnote).foregroundStyle(Theme.muted)
                default:
                    if st.day == 1 && PrayerMethod.isDiyanet(place) { BayramRow(place: place, now: now) }
                    summaryBox(Hijri.date(year: today.year, month: today.month, day: today.day)?.year ?? 0)
                    Button { showGreet = true } label: { Label(L("greet.title"), systemImage: "envelope.open") }
                }
                if st.phase != .eid {
                    startRow(st)
                    sahurRow()
                    Button(action: openImsakiye) {
                        HStack { Text(L("ramadan.imsakiye")); Spacer(); Image(systemName: "chevron.forward").foregroundStyle(Theme.muted) }
                    }
                    .foregroundStyle(Theme.text)
                    // Yolculukta (26 Aralık 2026): iftar ve sahur bulunulan yerin vaktine göre; yer telefonun konumuna çevrilir
                    if st.phase == .during {
                        Text(L("ramadan.travelNote")).font(.footnote).foregroundStyle(Theme.muted)
                        Button { Task { await PlaceModel.shared.useLocation() } } label: {
                            Label(PlaceModel.shared.locating ? "…" : L("ramadan.travelUse"), systemImage: "location")
                        }
                        if PlaceModel.shared.failed { Text(L("ramadan.travelFail")).font(.footnote).foregroundStyle(Theme.err) }
                    }
                }
            }
            .id(version)
            .frame(maxWidth: .infinity, alignment: .leading)
            .card()
            .sheet(isPresented: $showGreet) { NavigationStack { GreetingView() } }
        }
    }

    /// Bayram günlerinde biten Ramazan'ın özeti; hiç işaret yoksa görünmez
    @ViewBuilder private func summaryBox(_ year: Int) -> some View {
        if let s = Ramadan.summary(hijriYear: year), s.fasted + s.excused + s.tarawih > 0 || s.hatim != nil {
            VStack(alignment: .leading, spacing: 3) {
                Text(L("ramadan.summaryTitle")).font(.subheadline.weight(.semibold))
                if s.fasted > 0 { Text(T("ramadan.summaryFast", s.fasted)) }
                if s.tarawih > 0 { Text(T("ramadan.summaryTarawih", s.tarawih)) }
                if let h = s.hatim { Text(h >= 30 ? L("ramadan.hatimFinished") : T("ramadan.hatimDone", h)) }
                if s.excused > 0 { Text(T("ramadan.summaryExcused", s.excused)).foregroundStyle(Theme.muted) }
                Text(L("ramadan.summaryNote")).font(.caption).foregroundStyle(Theme.muted)
            }
            .font(.subheadline)
            .foregroundStyle(Theme.text)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(12)
            .background(Theme.accentSoft, in: RoundedRectangle(cornerRadius: 14))
        }
    }

    @ViewBuilder private func countdown(_ today: CalendarDay) -> some View {
        let s = place.schedule
        let entries = s.entries(on: now) + s.entries(on: now.addingTimeInterval(86_400))
        if let next = entries.first(where: { ($0.prayer == .maghrib || $0.prayer == .fajr) && $0.at > now }),
           Hijri.date(next.at, timeZone: place.zone)?.month == 9 {
            Text(T("prayer.ramadanLeft", next.prayer.ramadanName(at: next.at, zone: place.zone), Fmt.countdown(Int(next.at.timeIntervalSince(now)))))
                .font(.system(size: 22, weight: .light).monospacedDigit())
                .foregroundStyle(Theme.text)
        }
    }

    @ViewBuilder private func fastRow(_ today: CalendarDay) -> some View {
        let fasted = Tracker.fasted(today)
        let ex = Ramadan.excused(today)
        HStack(spacing: 8) {
            Button {
                Tracker.setFasted(today, !fasted)
                if !fasted && ex != nil { Ramadan.setExcused(today, nil) }
                version += 1
            } label: { Label(L("ramadan.fasting"), systemImage: fasted ? "checkmark.circle.fill" : "circle") }
            .buttonStyle(.bordered).tint(fasted ? Theme.accent : Theme.muted)
            Menu {
                ForEach(TrackX.fastReasons, id: \.self) { r in
                    Button(L("track.reason.\(r)")) { Ramadan.setExcused(today, r); version += 1 }
                }
                if ex != nil { Button(L("prayer.adjust.reset"), role: .destructive) { Ramadan.setExcused(today, nil); version += 1 } }
            } label: {
                Label(ex.map { L("ramadan.excused") + " · " + L("track.reason.\($0)") } ?? L("ramadan.excused"),
                      systemImage: ex == nil ? "circle" : "checkmark.circle.fill")
            }
            .buttonStyle(.bordered).tint(ex == nil ? Theme.muted : Theme.accent)
        }
        .font(.subheadline)
        if ex != nil { Text(L("ramadan.excusedNote")).font(.caption).foregroundStyle(Theme.muted) }
    }

    @ViewBuilder private func tarawihRow(_ today: CalendarDay) -> some View {
        let r = Ramadan.tarawih(today)
        HStack {
            Text(L("ramadan.tarawih"))
            Spacer()
            ForEach([8, 20], id: \.self) { n in
                Button((r == n ? "✓ " : "") + T("ramadan.rakat", n)) { Ramadan.setTarawih(today, r == n ? 0 : n); version += 1 }
                    .foregroundStyle(r == n ? Theme.accent : Theme.muted)
            }
        }
        .font(.subheadline)
    }

    @ViewBuilder private func hatimRow(_ year: Int, daysLeft: Int) -> some View {
        if let done = Ramadan.hatim(year) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(L("ramadan.hatim")).foregroundStyle(Theme.text)
                    Text(done >= 30 ? L("ramadan.hatimFinished")
                         : T("ramadan.hatimToday", Ramadan.hatimToday(done: done, daysLeft: daysLeft)) + " · " + T("ramadan.hatimDone", done))
                        .font(.footnote.monospacedDigit()).foregroundStyle(Theme.muted)
                }
                Spacer()
                Stepper("", value: Binding(get: { done }, set: { Ramadan.setHatim(year, $0); version += 1 }), in: 0...30)
                    .labelsHidden()
                    .accessibilityLabel(L("ramadan.hatimRead"))
            }
        } else {
            Button { Ramadan.setHatim(year, 0); version += 1 } label: { Label(L("ramadan.hatimStart"), systemImage: "book") }
        }
    }

    @ViewBuilder private func lastTen(_ today: CalendarDay, day: Int) -> some View {
        let n = day + 1
        VStack(alignment: .leading, spacing: 4) {
            Text(L("ramadan.lastTen") + ((21...30).contains(n) ? " · " + T("ramadan.night", n) : ""))
                .font(.subheadline.weight(.semibold))
            if let night = Ramadan.night(place, evening: today) {
                Text(L("prayer.extraNames.tahajjud") + " " + place.hm(night.tahajjud) + " · " + L("prayer.extraNames.seher") + " " + place.hm(night.seher))
                    .font(.subheadline.monospacedDigit())
            }
            Toggle(L("ramadan.seherAlarm"), isOn: Binding(get: { RamadanAlarms.seher }, set: {
                UserDefaults.standard.set($0, forKey: RamadanAlarms.seherKey)
                Task { await RamadanAlarms.sync() }
                version += 1
            }))
            .font(.subheadline)
            Text(L("ramadan.lastTenNote")).font(.caption).foregroundStyle(Theme.muted)
        }
        .padding(12)
        .background(Theme.accentSoft, in: RoundedRectangle(cornerRadius: 14))
    }

    @ViewBuilder private func startRow(_ st: Ramadan.State) -> some View {
        if let start = st.start {
            let off = Hijri.offset
            let base = start.adding(days: -off)
            Picker(L("ramadan.start"), selection: Binding(get: { off }, set: { o in
                UserDefaults.standard.set(o, forKey: Hijri.offsetKey)
                Hijri.publish(zone: place.zone)
                Task { await PrayerNotifier.reschedule(); await RamadanAlarms.sync() }
                version += 1
            })) {
                ForEach([-1, 0, 1], id: \.self) { o in Text(Fmt.dayMonth(base.adding(days: o).noon(in: place.zone), tz: place.zone)).tag(o) }
            }
            .font(.subheadline)
        }
    }

    @ViewBuilder private func sahurRow() -> some View {
        Picker(L("ramadan.sahurAlarm"), selection: Binding(get: { RamadanAlarms.sahurLead }, set: {
            UserDefaults.standard.set($0, forKey: RamadanAlarms.sahurKey)
            Task { await RamadanAlarms.sync() }
            version += 1
        })) {
            ForEach(RamadanAlarms.sahurChoices, id: \.self) { m in
                Text(m == 0 ? L("alarm.snoozeOff") : T("ramadan.sahurLead", m)).tag(m)
            }
        }
        .font(.subheadline)
    }
}

/// Sahur alarmı seçimi (Vakit bildirimleri sayfasında; Ramazan'da ve önceki hafta). Kartın içindekiyle aynı ayar.
struct SahurAlarmPicker: View {
    @State private var lead = RamadanAlarms.sahurLead

    var body: some View {
        Picker(L("ramadan.sahurAlarm"), selection: Binding(get: { lead }, set: {
            lead = $0
            UserDefaults.standard.set($0, forKey: RamadanAlarms.sahurKey)
            Task { await RamadanAlarms.sync() }
        })) {
            ForEach(RamadanAlarms.sahurChoices, id: \.self) { m in
                Text(m == 0 ? L("alarm.snoozeOff") : T("ramadan.sahurLead", m)).tag(m)
            }
        }
    }
}
