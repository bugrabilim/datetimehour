import SwiftUI

/// "Tümü" sayfası (Seçenek B, 2. analiz #195–#197; Android AllScreen ile aynı kimlikler ve kayıtlar):
/// üstte genel arama (araç, ayar, içerik), 4 karelik sık kullanılanlar (uzun basınca menüden ekle/çıkar; boşsa son
/// kullanılanlar), sonra kategoriler (Süre ve alarm, Gün ve plan, Gök ve dünya, İbadet), sonda Ayarlar ve Rozetler
/// (Ayarlar "Diğer"de; 15 Kasım 2026 sahibin isteğiyle sağ üstteki dişli kalktı; 4 Kasım 2026'dan beri saat ekranında dişli yok, Tümü her zaman çubukta). Yalnız açık özelliklerin girişleri görünür. Kayıt: `all.favs`, `all.recent` (virgülle kimlik).
enum AllCat: CaseIterable {
    case time, plan, sky, faith, more, settings

    /// Kategori rengi (doğal tasarım madde 4): zaman kiremit, plan adaçayı, gök mavi, ibadet altın, diğer akşam moru
    var color: Color {
        switch self {
        case .time: Theme.terra
        case .plan: Theme.sage
        case .sky: Theme.sky
        case .faith: Theme.gold
        case .more: Theme.dusk
        case .settings: Theme.sage
        }
    }

    var title: String {
        switch self {
        case .time: L("all.cat.time")
        case .plan: L("all.cat.plan")
        case .sky: L("all.cat.sky")
        case .faith: L("worship.title")
        case .more: L("tab.more")
        case .settings: L("settings.title")
        }
    }
}

/// Bir giriş: `tab` doluysa o özellik sekmesi açılır (çubukta değilse geri düğmeli sayfa), değilse Araçlar yolu `route`
struct AllEntry: Identifiable, Hashable {
    let id: String
    let titleKey: String
    let icon: String
    let cat: AllCat
    let feature: AppTab?
    var tab: AppTab?
    var route: ToolRoute?
    var words: [String] = []
    /// false: Tümü'nün ızgarasında yok, yalnız aramada (28 Aralık 2026, patronun isteği)
    var grid = true

    var title: String { L(titleKey) }
}

enum AllPrefs {
    static let favsKey = "all.favs"
    static let recentKey = "all.recent"
    static let max = 4

    /// 25 Aralık 2026 sadeleştirmesi (patronun kararı; Android AllScreen ile aynı 21 kare): pomodoro, ders, uyanma oyunu,
    /// nefes, günlük, tarih hesaplama, panchang ve sitedeki araçlar (satranç hariç) kalktı; Ay, gece gökyüzü, Güneş yolu,
    /// fotoğraf ışığı Mevsimler'in içinde; takvim yaprağı ve dini günler Takvim'de; Esma ve hadis "Okumalar"da (dualarla);
    /// halkalar Gruplar'da; Ayarlar başlıktaki dişlide, Rozetler Ayarlar'da.
    static let entries: [AllEntry] = [
        // 28 Aralık 2026 (patronun isteği): alarm, geri sayım, kronometre ve uyku saat ekranında; zamanlayıcı, toplantı
        // planlayıcı ve Mevsimler kalktı; Hava, Dünya, Takvim alt çubukta, tebrik kartları Vakitler › Daha fazla'da
        AllEntry(id: "alarm", titleKey: "tools.hub.cards.alarm.name", icon: "alarm", cat: .time, feature: .tools, route: .alarm, grid: false),
        AllEntry(id: "countdowns", titleKey: "tools.hub.cards.countdown.name", icon: "hourglass", cat: .time, feature: .tools, route: .countdowns,
                 words: ["countdowns.heading"], grid: false),
        AllEntry(id: "stopwatch", titleKey: "tools.hub.cards.stopwatch.name", icon: "stopwatch", cat: .time, feature: .tools, route: .stopwatch, grid: false),
        AllEntry(id: "sleep", titleKey: "sleep.title", icon: "bed.double", cat: .time, feature: .tools, route: .sleep, grid: false),
        AllEntry(id: "chess", titleKey: "chess.h1", icon: "checkerboard.rectangle", cat: .time, feature: .tools, route: .chess, grid: false),
        AllEntry(id: "calendar", titleKey: "tab.calendar", icon: "calendar", cat: .plan, feature: .calendar, tab: .calendar,
                 words: ["leaf.title", "relday.title"], grid: false),
        // Gruplar Ayarlar grubunda (28 Aralık 2026, patronun isteği)
        AllEntry(id: "groups", titleKey: "group.title", icon: "person.3", cat: .settings, feature: .tools, route: .groups,
                 words: ["circle.title"]),
        AllEntry(id: "greet", titleKey: "greet.title", icon: "gift", cat: .plan, feature: .tools, route: .greet,
                 words: ["greet.titleN"], grid: false),
        AllEntry(id: "weather", titleKey: "tab.weather", icon: "cloud.sun", cat: .sky, feature: .weather, tab: .weather, grid: false),
        AllEntry(id: "world", titleKey: "tab.world", icon: "globe.europe.africa", cat: .sky, feature: .world, tab: .world, grid: false),
        // Ramazan sözcükleri (26 Aralık 2026): imsakiye, iftar, sahur, hatim, son on gece Vakitler'deki Ramazan kartında
        AllEntry(id: "prayer", titleKey: "tab.prayer", icon: "moon.stars", cat: .faith, feature: .prayer, tab: .prayer,
                 words: ["ramadan.imsakiye", "live.iftar", "live.sahur", "ramadan.sahurAlarm", "ramadan.lastTen", "ramadan.hatim",
                         "ramadan.tarawih", "prayer.adjust.title", "prayer.method.app"]),
        AllEntry(id: "qibla", titleKey: "qibla.title", icon: "location.north.line", cat: .faith, feature: .prayer, route: .qibla),
        AllEntry(id: "quran", titleKey: "quran.title", icon: "book", cat: .faith, feature: .prayer, route: .quran),
        AllEntry(id: "zikir", titleKey: "zikir.title", icon: "hand.tap", cat: .faith, feature: .prayer, route: .zikir),
        AllEntry(id: "track", titleKey: "track.title", icon: "checkmark.circle", cat: .faith, feature: .prayer, route: .track),
        AllEntry(id: "duas", titleKey: "readings.title", icon: "hands.sparkles", cat: .faith, feature: .prayer, route: .duas,
                 words: ["dua.title", "esma.title", "hadith.title"]),
        AllEntry(id: "guide", titleKey: "guide.title", icon: "figure.mind.and.body", cat: .faith, feature: .prayer, route: .guide),
        AllEntry(id: "kaaba", titleKey: "kaaba.h1", icon: "play.rectangle", cat: .faith, feature: .prayer, route: .kaaba,
                 words: ["kaaba.fridayHeading", "kaaba.liveHeading", "kaaba.medina", "kaaba.liveHeadingMedina"]),
        AllEntry(id: "zakat", titleKey: "zakat.title", icon: "percent", cat: .faith, feature: .prayer, route: .zakat),
        // Ayarlar grubu (28 Aralık 2026, patronun isteği: "başlıkları buton yap, ayarlar menüsü çok karışık")
        AllEntry(id: "set:profile", titleKey: "account.myProfile", icon: "person.crop.circle", cat: .settings, feature: nil, route: .profile),
        AllEntry(id: "set:account", titleKey: "account.title", icon: "person.crop.circle", cat: .settings, feature: nil, route: .account),
        AllEntry(id: "set:general", titleKey: "settings.color.general", icon: "gearshape", cat: .settings, feature: nil, route: .settingsGroup("general")),
        // Rozetler kendi karesiyle (28 Aralık 2026, patron: "Rozetler butonu nerede göremiyorum")
        AllEntry(id: "set:badges", titleKey: "badges.h1", icon: "rosette", cat: .settings, feature: nil, route: .badges),
    ]

    /// Tebrik kartları: Vakitler gösterilmeyen dillerde kutlama kartları (nötr vesileler)
    static func title(_ e: AllEntry) -> String { e.id == "greet" && !Onboarding.prayerShown ? L("greet.titleN") : e.title }
    static func route(_ e: AllEntry) -> ToolRoute? { e.id == "greet" && !Onboarding.prayerShown ? .greetN : e.route }

    /// Aramada ayar sayfaları da çıkar
    static let settings: [AllEntry] = [
        AllEntry(id: "s:settings", titleKey: "settings.title", icon: "gearshape", cat: .more, feature: nil, route: .settings),
        AllEntry(id: "s:appearance", titleKey: "look.title", icon: "clock", cat: .more, feature: nil, route: .appearance,
                 words: ["clock.type", "client.formatLabel", "client.format24", "client.format12", "look.seconds"]),
        // Konum ayarlardan kalktı (28 Aralık 2026, soru 20): aramada Hava sayfasını açar, konum sağ üstte
        AllEntry(id: "s:location", titleKey: "settings.location", icon: "mappin", cat: .more, feature: nil, tab: .weather),
        AllEntry(id: "s:color", titleKey: "settings.color", icon: "paintpalette", cat: .more, feature: nil, route: .color),
        AllEntry(id: "s:dials", titleKey: "dial.title", icon: "circle.dashed", cat: .more, feature: nil, route: .dials),
        AllEntry(id: "s:widgets", titleKey: "widgets.gallery", icon: "square.grid.2x2", cat: .more, feature: nil, route: .widgets),
        AllEntry(id: "s:homeItems", titleKey: "home.customize", icon: "list.bullet", cat: .more, feature: nil, route: .homeItems,
                 words: ["home.editScreen", "home.edit"]),
        AllEntry(id: "s:notifications", titleKey: "settings.notifications", icon: "bell", cat: .more, feature: nil, route: .notifications),
        AllEntry(id: "s:language", titleKey: "lang.title", icon: "globe", cat: .more, feature: nil, route: .language),
        AllEntry(id: "s:about", titleKey: "settings.about", icon: "info.circle", cat: .more, feature: nil, route: .about),
        AllEntry(id: "s:badges", titleKey: "badges.h1", icon: "rosette", cat: .more, feature: nil, route: .badges),
        AllEntry(id: "s:account", titleKey: "account.title", icon: "person.crop.circle", cat: .more, feature: nil, route: .account,
                 words: ["account.signIn"]),
    ]

    /// Emeklilik hesabı yalnız Türkçe arayüzde (Türkiye mevzuatı, metni Türkçe)
    /// Gruplar ve Profilim kareleri yalnız girişliyken (28 Aralık 2026, patronun isteği)
    static func memberOK(_ e: AllEntry) -> Bool { !["groups", "set:profile"].contains(e.id) || Account.shared.signedIn }
    static func visible(_ e: AllEntry) -> Bool { e.feature.map(Features.isOn) ?? true }

    static func byID(_ id: String) -> AllEntry? { (entries + settings).first { $0.id == id } }

    static func list(_ raw: String) -> [String] { raw.split(separator: ",").map(String.init) }

    /// Ekler ya da çıkarır; 4 doluysa nil
    static func toggleFav(_ id: String) -> Bool? {
        var v = list(UserDefaults.standard.string(forKey: favsKey) ?? "")
        if let i = v.firstIndex(of: id) { v.remove(at: i) } else if v.count >= max { return nil } else { v.append(id) }
        UserDefaults.standard.set(v.joined(separator: ","), forKey: favsKey)
        return v.contains(id)
    }

    static func used(_ id: String) {
        let old = list(UserDefaults.standard.string(forKey: recentKey) ?? "").filter { $0 != id }
        UserDefaults.standard.set(([id] + old).prefix(max).joined(separator: ","), forKey: recentKey)
    }

    /// Arama: ad, kategori ve ek sözcükler; aksan ve büyük harf duyarsız (District.fold)
    static func search(_ q: String) -> [(AllEntry, String)] {
        let words = District.fold(q.trimmingCharacters(in: .whitespaces)).split(separator: " ").map(String.init)
        guard !words.isEmpty else { return [] }
        func hit(_ text: String) -> Bool { let t = District.fold(text); return words.allSatisfy { t.contains($0) } }
        var out: [(AllEntry, String)] = []
        // Vakitler kapalıyken de ibadet araçları aramada çıkar (26 Aralık 2026, Ramazan rakip analizi #20); açınca Vakitler açılır
        for e in entries + settings {
            let hay = ([title(e), e.cat.title] + e.words.map { L($0) }).joined(separator: " ")
            if hit(hay) { out.append((e, e.cat.title)) }
        }
        // İçerik: sure adları (Kur'an o sureyle açılır)
        if Features.isOn(.prayer) {
            for s in Quran.data.suras where hit("\(s.no). \(s.title)") {
                out.append((AllEntry(id: "quran", titleKey: "quran.title", icon: "book", cat: .faith, feature: .prayer,
                                     route: .sura(s.no)), "\(s.no). \(s.title)"))
            }
        }
        return out
    }
}

struct AllView: View {
    @State private var router = Router.shared
    @AppStorage(AllPrefs.favsKey) private var favsRaw = ""
    @AppStorage("all.closed") private var closedRaw = ""
    @AppStorage(AllPrefs.recentKey) private var recentRaw = ""
    @AppStorage(Features.key) private var features = ""
    @Environment(\.horizontalSizeClass) private var hsc
    @Environment(\.colorScheme) private var scheme
    @State private var query = ""
    @State private var toast: String?
    /// Girişli mi: Gruplar ve Profilim kareleri (sayfa her göründüğünde yenilenir)
    @State private var member = Account.shared.signedIn

    private var columns: [GridItem] {
        Array(repeating: GridItem(.flexible(), spacing: 8), count: hsc == .regular ? 6 : 4)
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 8) {
                if query.trimmingCharacters(in: .whitespaces).isEmpty {
                    home
                } else {
                    results
                }
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 24)
        }
        .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: L("all.search"))
        .onAppear { member = Account.shared.signedIn }
        .themedBackground()
        .navigationTitle(L("settings.title"))
        // Başlık yok (27 Aralık 2026, docs/tasarim-ilkeleri-2026-12.md madde 1); geri düğmesi için ad durur
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .principal) { Color.clear.frame(width: 1, height: 1).accessibilityHidden(true) }
            // Dişli kalktı: Ayarlar 28 Aralık 2026'dan beri Tümü'nün sonundaki "Ayarlar" grubunda
        }
        .overlay(alignment: .bottom) {
            if let t = toast {
                Text(t)
                    .font(.subheadline)
                    .foregroundStyle(Theme.bg)
                    .padding(.horizontal, 16).padding(.vertical, 10)
                    .background(Capsule().fill(Theme.text.opacity(0.9)))
                    .padding(16)
                    .transition(.opacity)
            }
        }
        .task(id: toast) {
            guard toast != nil else { return }
            try? await Task.sleep(for: .seconds(2.2))
            toast = nil
        }
    }

    @ViewBuilder private var home: some View {
        // Sık kullanılanlar ve "Diğer" bölümü kalktı (25 Aralık 2026 sadeleştirmesi); kategoriler açılır kapanır
        ForEach(AllCat.allCases, id: \.self) { cat in
            // İbadet kareleri Vakitler › Daha fazla'da (28 Aralık 2026, patronun isteği); Vakitler alt çubukta değilse yalnız
            // Vakitler karesi kalır. Aramada hepsi çıkar.
            let list = AllPrefs.entries.filter { $0.cat == cat && $0.grid && AllPrefs.visible($0) && (member || AllPrefs.memberOK($0)) }
                // 28 Aralık 2026: bu sayfa artık "Ayarlar"; ibadet kareleri Vakitler › Daha fazla'da
                .filter { _ in cat != .faith }
            if !list.isEmpty {
                // Sayfanın kendisi Ayarlar: o grubun başlığı yok
                if cat == .settings {
                    grid(list, fav: false).padding(.top, 8)
                } else {
                    sectionTitle(cat.title, key: "\(cat)").padding(.top, 8)
                    if isOpen("\(cat)") { grid(list, fav: false) }
                }
            }
        }
        // Vakitler kapalıyken görünür giriş (26 Aralık 2026, Ramazan rakip analizi #20): tanıtımda sorulmayan dillerde de
        // namaz vakitleri ve ibadet araçları tek dokunuşla açılır; kimsenin inancı tahmin edilmez, yalnız kapı görünür.
        if !Features.isOn(.prayer) {
            sectionTitle(AllCat.faith.title, key: "\(AllCat.faith)").padding(.top, 8)
            if isOpen("\(AllCat.faith)") {
                VStack(alignment: .leading, spacing: 12) {
                    Text(L("all.faithOff")).font(.subheadline).foregroundStyle(Theme.muted)
                    RoundButton(title: L("all.faithOn"), prominent: true) { Features.set(.prayer, on: true) }
                }
                .padding(16)
                .background(RoundedRectangle(cornerRadius: 22).fill(Theme.surface))
            }
        }
    }

    private func isOpen(_ key: String) -> Bool { !AllPrefs.list(closedRaw).contains(key) }

    @ViewBuilder private var results: some View {
        let found = AllPrefs.search(query)
        if found.isEmpty {
            EmptyState(icon: "magnifyingglass", title: L("settings.noResult"), text: nil)
        } else {
            VStack(spacing: 0) {
                ForEach(Array(found.prefix(40).enumerated()), id: \.offset) { i, pair in
                    resultRow(pair.0, sub: pair.1)
                    if i < min(found.count, 40) - 1 { Divider().padding(.leading, 60) }
                }
            }
            .background(RoundedRectangle(cornerRadius: 14).fill(Theme.surface))
        }
    }

    private func resultRow(_ e: AllEntry, sub: String) -> some View {
        let isSura: Bool = { if case .sura = e.route { return true } else { return false } }()
        return Button { open(e) } label: {
            HStack(spacing: 12) {
                // İki tonlu simge (8 Kasım 2026, DUOTONE.md): satır 32/19, kategori renginde
                IconBox(icon: e.icon, tint: e.cat.color, line: LineIconMap.entry(e.id))
                VStack(alignment: .leading, spacing: 2) {
                    Text(isSura ? sub : AllPrefs.title(e)).foregroundStyle(Theme.text)
                    Text(isSura ? e.title : sub).font(.caption).foregroundStyle(Theme.muted)
                }
                Spacer()
                Image(systemName: "chevron.forward").font(.caption).foregroundStyle(Theme.muted)
            }
            .padding(.horizontal, 12).padding(.vertical, 10)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private func sectionTitle(_ text: String, key: String) -> some View {
        let open = isOpen(key)
        return Button {
            var set = AllPrefs.list(closedRaw)
            if open { set.append(key) } else { set.removeAll { $0 == key } }
            withAnimation(.easeInOut(duration: 0.2)) { closedRaw = set.joined(separator: ",") }
        } label: {
            HStack {
                Text(text).font(.footnote.weight(.semibold)).foregroundStyle(Theme.muted)
                Spacer()
                Image(systemName: open ? "chevron.up" : "chevron.down").font(.caption.weight(.semibold)).foregroundStyle(Theme.muted)
            }
            .padding(.top, 8)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(.isHeader)
    }

    private func grid(_ list: [AllEntry], fav: Bool) -> some View {
        LazyVGrid(columns: columns, spacing: 8) {
            ForEach(list) { e in tile(e, fav: fav) }
        }
    }

    private func tile(_ e: AllEntry, fav: Bool) -> some View {
        return Button { open(e) } label: {
            VStack(spacing: 6) {
                // İki tonlu simge (8 Kasım 2026, DUOTONE.md): kare 42/25, kategori renginde
                IconBox(icon: e.icon, tint: e.cat.color, line: LineIconMap.entry(e.id), box: 42, glyph: 25)
                    .overlay(alignment: .topTrailing) {
                        if fav { Image(systemName: "star.fill").font(.system(size: 9)).foregroundStyle(Theme.accent).offset(x: 4, y: -4) }
                    }
                Text(AllPrefs.title(e))
                    .font(.caption)
                    .foregroundStyle(Theme.text)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
                    .minimumScaleFactor(0.85)
            }
            .frame(maxWidth: .infinity, minHeight: 88)
            .padding(.vertical, 6)
            .background { PaperShape(radius: 16, dark: scheme == .dark) }
            .contentShape(RoundedRectangle(cornerRadius: 16))
        }
        .buttonStyle(PressScaleStyle())
    }

    private func toggle(_ e: AllEntry) {
        switch AllPrefs.toggleFav(e.id) {
        case .some(true): toast = L("all.favAdded")
        case .some(false): toast = L("all.favRemoved")
        case .none: toast = L("all.favFull")
        }
    }

    private func open(_ e: AllEntry) {
        if !e.id.hasPrefix("s:") { AllPrefs.used(e.id) }
        if let f = e.feature, !Features.isOn(f) { Features.set(f, on: true) }
        if let t = e.tab {
            router.tab = t
        } else if let r = AllPrefs.route(e) {
            router.toolsPath.append(r)
        }
    }
}

extension ToolRoute {
    /// Araçlar (Tümü) yolundaki sayfa
    @MainActor @ViewBuilder var view: some View {
        switch self {
        case .alarm: AlarmsView().pageGate("alarm", ["alarm", "mic", "speech"])
        // Zamanlayıcı kalktı (28 Aralık 2026, patronun isteği); eski bağlantılar geri sayımları açar
        case .timer, .countdowns: CountdownsView()
        case .settingsGroup(let g): SettingsView(group: g)
        case .stopwatch: StopwatchView()
        case .pomodoro: PomodoroView().pageGate("pomodoro", ["screenTime"])
        case .study: StudyView()
        case .wakeGame: WakeGameView()
        case .sleep: SleepView()
        case .journal: JournalView()
        case .breath: BreathView()
        case .planner: MeetingPlannerView()
        case .datecalc: DateCalcView()
        case .settings: SettingsView()
        case .about: AboutView()
        case .badges: BadgesView()
        case .qibla: QiblaView()
        case .quran: QuranView()
        case .sura(let n): SuraView(sura: n, start: 1)
        case .duas: ReadingsView(start: "duas")
        case .zikir: ZikirView()
        case .track: TrackerView()
        case .zakat: ZakatView()
        case .reldays: ReligiousDaysView()
        case .greet: GreetingView()
        case .esma: ReadingsView(start: "esma")
        case .hadith: ReadingsView(start: "hadith")
        case .guide: PrayerGuideView()
        case .leaf: CalendarLeafView()
        case .moon: MoonView()
        case .sky: SkyView()
        case .sunpath: SunPathView()
        case .photo: PhotoLightView()
        case .panchang: PanchangView()
        case .kaaba: KaabaView()
        case .greetN: GreetingView(neutral: true)
        case .chess: ChessClockView()
        case .metronome: MetronomeView()
        case .talking: TalkingClockView()
        case .zodiac: ZodiacView()
        case .timecalc: TimeCalcView()
        case .bridge: BridgeView()
        case .retire: RetireView()
        case .exam: ExamTimerView()
        case .classroom: ClassroomView()
        case .appearance: AppearanceView()
        case .color: AccentPickerView()
        case .dials: DialGalleryView()
        case .widgets: WidgetGalleryView()
        case .homeItems: HomeItemsView()
        case .notifications: NotificationsView()
        case .language: LanguageView()
        case .account: AccountView()
        case .profile: ProfileView()
        case .circles: GroupsHub(start: "circles")
        case .groups: GroupsHub(start: "groups")
        }
    }
}
