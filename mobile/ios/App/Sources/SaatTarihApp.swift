import SwiftUI
import Combine
import SaatCore
import WidgetKit

@main
struct SaatTarihApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @Environment(\.scenePhase) private var scenePhase

    init() {
        // Özellik aç/kapa: ilk iş, önceki kullanıcıda hepsi açık kalsın (Features.migrate)
        Features.migrate()
        // Saat modelleri üç tipe indi (28 Aralık 2026, soru 19)
        ClockModel.migrate()
        // Kaldırılan özelliklerin kalıntıları (28 Aralık 2026)
        Retired.cleanup()
        // 12/24 (10 Kasım 2026, Hindistan araştırması #3): kayıtlı seçim yoksa telefonun ayarına göre (kayda yazılmaz)
        let h12 = DateFormatter.dateFormat(fromTemplate: "j", options: 0, locale: .current)?.contains("a") ?? false
        UserDefaults.standard.register(defaults: ["h12": h12])
        // Başlıklarda Literata (doğal tasarım; Latin ve Kiril dillerinde)
        AppFonts.applyNavigationBar()
        AppFonts.applySegmentedControls()
        // Gün ışığı atmosferi için seçili yerde Güneş (Theme.swift widget'ta da derlendiği için hesap buradan verilir)
        Atmosphere.sun = { date in
            let place = PlaceModel.shared.place
            let alt = AnimatedBackground.sunAltitude(place: place, at: date)
            return (alt, AnimatedBackground.sunAltitude(place: place, at: date.addingTimeInterval(600)) > alt)
        }
        // Apple Watch'a seçili yer (WatchConnectivity)
        WatchSync.shared.start()
        // iPhone, iPad ve Mac arasında ayarlar (iCloud anahtar-değer deposu; sunucu yok)
        CloudSync.start()
        // Kilit ekranı / Dynamic Island hava etkinliği: Denetim Merkezi düğmesi uygulamayı arka planda başlatsa da
        // güncel hava WeatherKit'ten alınır
        LiveWeather.refresher = { await LiveActivities.refreshWeather() }
    }

    var body: some Scene {
        WindowGroup {
            RootView()
        }
        .onChange(of: scenePhase) { _, phase in
            // Her açılışta bildirim listesi yeniden kurulur (iOS'ta en çok 64 bekleyen bildirim)
            // Otomatik konumdaysa konum sessizce yenilenir (değişirse bildirimler de yeniden kurulur)
            if phase == .active {
                BadgeStore.shared.appOpened()
                Digest.markOpened() // sabah/akşam özetlerinin seyrekleşmesi
                CloudSync.start()
                // Hesap açıksa kayıtlar ve rozetler hesapla eşitlenir (iCloud eşitlemesi ayrıca sürer)
                if Account.shared.signedIn { Task { await AccountSync.shared.sync() } }
                Task {
                    await PlaceModel.shared.refresh()
                    await PrayerNotifier.askOnce()
                    await ReviewPrompt.askOnce()
                    await PrayerNotifier.reschedule()
                    await AlarmCenter.refreshSkips()
                    await PrayerAlarms.sync()
                    await RamadanAlarms.sync()
                    await GeoAlarms.refresh()
                }
                // Aralık antrenmanı sürüyorsa sesli duyurular (uygulama yeniden açılmış olabilir)
                HiitRunner.shared.sync()
                // Biten antrenman Apple Sağlık'a (açıksa ve daha önce yazılmadıysa)
                HealthLog.recordHiitIfDone()
                // Pomodoro arka plan sesi (süre uygulama kapalıyken bitmiş olabilir)
                PomoNoise.sync()
                // Odakta engelleme: süre bittiyse kalkan kalkar (#98)
                FocusBlock.sync()
                // Kilit ekranı / Dynamic Island etkinlikleri (sıradaki vakit ileri taşınır, bitenler kapanır;
                // hava etkinliği açıksa güncel hava alınır)
                LiveActivities.sync()
                Task { await LiveActivities.refreshWeather() }
                Self.publishWidgetSky()
                WatchSync.shared.refresh() // saat: sıradaki alarm ve geri sayım (geçenler düşer)
            } else if phase == .background {
                BackgroundRefresh.schedule()
                Self.publishWidgetSky()
            }
        }
        .backgroundTask(.appRefresh(BackgroundRefresh.id)) {
            await BackgroundRefresh.run()
        }
    }

    /// Saat widget'larının gün ışığı zemini (doğal tasarım madde 19): atmosfer seçimi ve seçili yer App Group'a yazılır;
    /// değiştiyse widget'lar yenilenir
    @MainActor
    private static func publishWidgetSky() {
        let p = PlaceModel.shared.place
        let atmo = UserDefaults.standard.string(forKey: Atmosphere.key) ?? ""
        let d = UserDefaults(suiteName: Atmosphere.groupID)
        let changed = d?.string(forKey: Atmosphere.key) != atmo || d?.double(forKey: "place.lat") != p.lat
            || d?.double(forKey: "place.lon") != p.lon
        Atmosphere.publish(atmo: atmo, lat: p.lat, lon: p.lon)
        PrayerMethod.publish()
        Hijri.publish(zone: p.zone)
        if changed { WidgetCenter.shared.reloadAllTimelines() }
    }
}

/// Sekmeler (sahibin sırası, 18 Ekim 2026): Saat, Hava, Takvim, Dünya saatleri, Mevsimler, Vakitler, Araçlar.
/// iOS'un TabView'i beşten fazlasını "Diğer" altına koyduğu için alt bar uygulamanın kendisidir.
enum AppTab: Int, CaseIterable {
    case clock, weather, calendar, world, seasons, prayer, tools

    var title: String {
        switch self {
        case .clock: L("tab.clock")
        case .weather: L("tab.weather")
        case .calendar: L("tab.calendar")
        case .world: L("tab.world")
        case .seasons: L("tab.seasons")
        case .prayer: L("tab.prayer")
        case .tools: L("tab.tools")
        }
    }

    /// Kayıtlardaki ad (`features` anahtarı; Android'deki Tab.key'in "tab." sonrası)
    var key: String {
        switch self {
        case .clock: "clock"
        case .weather: "weather"
        case .calendar: "calendar"
        case .world: "world"
        case .seasons: "seasons"
        case .prayer: "prayer"
        case .tools: "tools"
        }
    }

    var icon: String {
        switch self {
        case .clock: "clock"
        case .weather: "cloud.sun"
        case .calendar: "calendar"
        case .world: "globe.europe.africa"
        case .seasons: "leaf"
        case .prayer: "moon.stars"
        case .tools: "person.crop.circle"
        }
    }

    /// Alt çubuktaki ad: Araçlar sekmesi "Tümü" olarak görünür (Seçenek B)
    /// 28 Aralık 2026 (patronun isteği): "Tümü" sekmesinin adı "Ayarlar"
    /// 28 Aralık 2026 (ikinci istek): dişli kalktı, son sekme "Profil"
    var barTitle: String { self == .tools ? L("account.profile") : title }
}

/// Araçlar sekmesindeki sayfalar
enum ToolRoute: Hashable {
    case alarm, timer, stopwatch, pomodoro, study, wakeGame, sleep, journal, breath, planner, datecalc, settings, about, badges
    // Geri sayımlar (28 Aralık 2026: zamanlayıcı kalktı, saat ekranındaki düğmeden) ve Tümü'deki Ayarlar grubunun sayfaları
    case countdowns, settingsGroup(String)
    // Tümü'nden açılan sayfalar (Seçenek B, 2. analiz #195): ibadet, Ay, takvim yaprağı ve ayar sayfaları
    case qibla, quran, duas, zikir, track, zakat, reldays, greet, esma, hadith, guide, moon, sky, sunpath, photo
    // Panchang ve Rahu Kaal (10 Kasım 2026, Hindistan araştırması #9); kutlama kartları (nötr vesileler)
    case panchang, greetN
    // Kâbe canlı ve Cuma hutbesi (28 Kasım 2026)
    case kaaba
    case appearance, color, dials, widgets, homeItems, notifications, language
    // Hesap (üyelik aşama 1, 10 Kasım 2026) ve halkalar (aşama 2b, 15 Kasım 2026)
    case account, profile, circles, groups
    // Sitedeki dokuz araç (4 Kasım 2026)
    case chess, metronome, talking, zodiac, timecalc, bridge, retire, exam, classroom
    case sura(Int)
}

/// Sekme ve Araçlar gezintisi; saat ekranındaki alanlar dokununca ilgili sayfayı açar.
@MainActor @Observable
final class Router {
    static let shared = Router()

    /// Ekran görüntüsü için: -startTab 2 ile o sekmede açılır
    var tab = AppTab(rawValue: UserDefaults.standard.integer(forKey: "startTab")) ?? .clock
    var toolsPath: [ToolRoute] = []
    /// Seçili sekmeye yeniden dokunulunca artar: sekme baştan kurulur, alt sayfadan ana sayfaya dönülür (1 Ocak 2027, patronun isteği)
    var home = 0
    /// Alt çubuktan açılan araç (Features.barTools): sayfasında geri düğmesi yok, çubukta onun düğmesi seçili
    var barTool: String?
    /// Saat ekranındaki düğmeden açılan araç (28 Aralık 2026): geri gelince Saat sekmesine dönülür
    var clockTool = false
    /// Takvim sekmesi bu günü açar (saat ekranından)
    var calendarDay: CalendarDay?
    /// Saat ekranındaki dişliden açılan ayarlar (Araçlar kapalıyken de ulaşılsın)
    var sheet: SettingsSheet?
    /// Siri / Kısayollar "Tam ekran saati aç": saat sekmesi tam ekran açılır
    var wantsFullscreen = false

    /// saattarih://<yol> (Denetim Merkezi düğmeleri): fullscreen, timer, stopwatch, alarm, prayer, weather.
    /// Widget ve kilit ekranındaki https bağlantıları (Apple Hava Durumu yasal sayfası) uygulamaya gelir, Safari'de açılır.
    func handle(_ url: URL) {
        if url.scheme == "https" {
            UIApplication.shared.open(url)
            return
        }
        guard url.scheme == "saattarih" else { return }
        sheet = nil
        switch url.host() ?? "" {
        case "fullscreen": openFullscreen()
        // Zamanlayıcı kalktı (28 Aralık 2026, patronun isteği): eski widget bağlantıları geri sayımları açar
        case "timer", "pomodoro": clockTool = true; tab = .tools; toolsPath = [.countdowns]
        case "stopwatch": tab = .tools; toolsPath = [.stopwatch]
        // Fotoğraf ışığı bildirimi (9 Kasım 2026)
        // Fotoğraf ışığı, Ay ve gece gökyüzü Mevsimler'le birlikte kalktı (28 Aralık 2026): eski bağlantılar Saat'i açar
        case "photo", "moon", "sky", "seasons", "panchang": tab = .clock
        // Özel gün bildirimi ya da açılıştaki soru: tebrik kartları
        case "greet": Greetings.markPrompted(); tab = .tools; toolsPath = [.greet]
        // Bildirimlerden (NotificationRoute)
        case "qibla": tab = .tools; toolsPath = [.qibla]
        case "sleep": tab = .tools; toolsPath = [.sleep]
        case "kaaba": tab = .tools; toolsPath = [.kaaba]
        case "alarm": tab = .tools; toolsPath = [.alarm]
        case "prayer": tab = .prayer
        case "track": tab = .tools; toolsPath = [.track] // "Kıldınız mı?" bildirimi
        // Kilit ekranındaki ve Dynamic Island'daki hava etkinliği
        case "weather": tab = .weather
        // Widget'a dokununca açılacak ekran (2. analiz #168)
        case "clock": tab = .clock
        case "calendar": tab = .calendar
        case "world": tab = .world
        // Sitedeki "Uygulamaya ekle" ya da paylaşılan geri sayım (2. analiz #138)
        case "countdown":
            if CountdownItem.importURL(url) { clockTool = true; tab = .tools; toolsPath = [.countdowns] }
        // Halka daveti (üyelik aşama 2c): saattarih://davet?kod=KOD; Halkalar › Kodla katıl kodla açılır
        case "davet":
            if let code = Circles.code(from: url) {
                if Circles.isGroup(url) { Groups.pendingCode = code; tab = .tools; toolsPath = [.groups] }
                else { Circles.pendingCode = code; tab = .tools; toolsPath = [.circles] }
            }
        default: break
        }
    }

    static func queryInt(_ url: URL, _ name: String) -> Int? {
        URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems?.first { $0.name == name }?.value.flatMap { Int($0) }
    }

    /// Rozet bildirimine dokununca (28 Aralık 2026): tam ekran ve ayar sayfası kapanır, Ayarlar › Rozetler açılır
    func openBadges() {
        sheet = nil
        wantsFullscreen = false
        clockTool = false
        barTool = nil
        tab = .tools
        toolsPath = [.badges]
        NotificationCenter.default.post(name: .closeFullscreen, object: nil)
    }

    func openFullscreen() {
        sheet = nil
        tab = .clock
        wantsFullscreen = true
    }

    func open(_ item: HomeItem) {
        switch item {
        case .date, .week, .hijri, .month:
            calendarDay = CalendarDay(Date())
            tab = .calendar
        case .upcoming:
            let today = CalendarDay(Date(), timeZone: PrayerSchedule.zone)
            calendarDay = calUpcoming(from: today, limit: 1).first?.day ?? today
            tab = .calendar
        case .next, .prayers:
            tab = .prayer
        case .weather, .weekWeather:
            tab = .weather
        case .world, .globe:
            tab = .world
        case .sun:
            tab = .seasons
        case .alarm:
            tab = .tools
            toolsPath = [.alarm]
        case .battery:
            break
        }
    }
}

struct RootView: View {
    @AppStorage("appearance") private var appearance = "system"
    /// Uygulama rengi (Ayarlar); değişince sekmeler yeni renkle yeniden çizilir
    @AppStorage("accent") private var accent = AccentPalette.defaultID
    /// Atmosfer (renk geçişli zemin; 2. analiz #78): değişince sekmeler yeniden çizilir
    @AppStorage(Atmosphere.key) private var atmo = ""
    /// Açık özellikler: alt barda yalnız bunlar (ve geçici olarak şu anki sekme); yalnız Saat kalırsa bar yok
    @AppStorage(Features.key) private var features = ""
    @AppStorage(Features.barKey) private var bar = ""
    /// Geçilen kurulum: alt çubuğun ortasında "Kuruluma devam et" (5 Kasım 2026, sahibin isteği)
    @State private var router = Router.shared
    /// Klavye açıkken alt bar gizlenir (sistemin sekme çubuğu gibi; klavyenin üstüne binmez)
    @State private var keyboard = false
    /// Yan çevrilince (iPhone yatayda yüksekliği "compact") alt bar, durum çubuğu ve ana ekran çizgisi gizlenir:
    /// içerik sıkışmasın (30 Ekim 2026, sahibin isteği). Sekme değiştirmek için telefon dik tutulur.
    @Environment(\.verticalSizeClass) private var vsc
    @Environment(\.horizontalSizeClass) private var hsc
    private var landscape: Bool { vsc == .compact }
    /// iPad'de (geniş pencere) kenar çubuğu; telefonda alt çubuk
    private var isPad: Bool { UIDevice.current.userInterfaceIdiom == .pad && hsc == .regular }
    /// iPad'de (geniş pencere) sayfalar okunur genişlikte ortalanır; kenarlar temanın zemin rengiyle dolar
    private var readable: CGFloat { UIDevice.current.userInterfaceIdiom == .pad && hsc == .regular ? 900 : .infinity }
    /// Alarm son iki saatte çaldıysa açılışta günaydın kartı (MorningCheck)
    @State private var morning = false
    /// Özel günde (kandil, bayram…) ilk açılışta tebrik kartı sorusu (10 Aralık 2026, patronun isteği)
    @State private var greetPrompt: String?
    /// Görevli alarm durduruldu: görev ekranı (çözülmeden kapanmaz; WakeTasks)
    @State private var checking = false
    @State private var checkUntil = Date()
    @State private var wakeTask: PendingWakeTask?
    /// Yeni kurulumda ilk açılış sihirbazı (Onboarding; 2. analiz #4)
    @State private var onboarding = Onboarding.pending
    /// Alt barda olmayan bir sayfadan geri dönülecek sekme (2. analiz #203)
    @State private var backTab: AppTab = .clock

    var body: some View {
        // Bar sayfanın altında ayrı bir satır: sayfanın son satırları barın altında kalmaz
        // (safeAreaInset NavigationStack içindeki listelere geçmiyordu; yazılar barın altına giriyordu)
        let tabs = Features.barTabs(raw: features, bar: bar)
        let offBar = !tabs.contains(router.tab)
        Group {
            if isPad {
                // iPad ve Mac'te kenar çubuğu (Seçenek B, 2. analiz #194): alt çubuk yerine bütün açık özellikler ve
                // Tümü'nün kategorileri bölüm olarak
                NavigationSplitView {
                    Sidebar()
                } detail: {
                    content
                        .id(router.tab == .tools ? "tools" : "\(router.tab.rawValue)-\(accent)-\(atmo)")
                        .frame(maxWidth: readable, maxHeight: .infinity)
                        .frame(maxWidth: .infinity)
                        .background(AppBackdrop().ignoresSafeArea())
                }
            } else {
                VStack(spacing: 0) {
                    // Alt barda olmayan sayfa (kapalı özellik): üstte döneceği sekmenin adıyla geri düğmesi (2. analiz #203)
                    if offBar && !landscape {
                        Button { router.tab = backTab } label: {
                            Label(backTab.barTitle, systemImage: "chevron.backward")
                                .font(.body)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(.horizontal, 14).padding(.vertical, 8)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .foregroundStyle(Theme.accent)
                        .background(AppBackdrop().ignoresSafeArea())
                    }
                    content
                        .id(router.tab == .tools ? "tools" : "\(router.tab.rawValue)-\(accent)-\(atmo)")
                        .frame(maxWidth: readable, maxHeight: .infinity)
                        .frame(maxWidth: .infinity)
                        .background(AppBackdrop().ignoresSafeArea())
                    if !keyboard && !landscape && tabs.count > 1 {
                        TabBar(tabs: tabs, selection: $router.tab)
                    }
                }
            }
        }
        .onChange(of: router.tab) { old, new in
            if Features.barTabs(raw: features, bar: bar).contains(old) { backTab = old }
            if new != .tools { router.clockTool = false }
            // Mevsimler sayfası kalktı (28 Aralık 2026, patronun isteği): eski widget bağlantıları Saat'i açar
            if new == .seasons { router.tab = .clock }
        }
        .statusBarHidden(landscape)
        .persistentSystemOverlays(landscape ? .hidden : .automatic)
        .overlay(alignment: .top) { BadgeToast() }
        .onOpenURL { router.handle($0) }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillShowNotification)) { _ in keyboard = true }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillHideNotification)) { _ in keyboard = false }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.didBecomeActiveNotification)) { _ in
            if WakeTasks.onActive() {
                wakeTask = WakeTasks.pending
            } else if let end = WakeTasks.checkDeadline() {
                // Uyanma denetimi halkası (2. analiz #45)
                checkUntil = end
                checking = true
            } else if MorningCheck.due() {
                morning = true
            }
            // Bildirimden gelindiyse önce yönlendirme işlensin (sorulmaz); kısa gecikme
            Task { @MainActor in
                try? await Task.sleep(for: .milliseconds(800))
                if !morning, wakeTask == nil, !checking, let o = Greetings.promptDue() { greetPrompt = o.name }
            }
        }
        .alert(greetPrompt ?? "", isPresented: Binding(get: { greetPrompt != nil }, set: { if !$0 { greetPrompt = nil } })) {
            Button(L("greet.prompt.make")) { greetPrompt = nil; router.sheet = nil; router.handle(URL(string: "saattarih://greet")!) }
            Button(L("perm.notNow"), role: .cancel) { greetPrompt = nil }
        } message: { Text(L("greet.prompt.text")) }
        .fullScreenCover(isPresented: $checking) {
            WakeCheckView(deadline: checkUntil, onAwake: {
                WakeTasks.awake()
                checking = false
                if MorningCheck.due() { morning = true }
            }, onTimeout: { checking = false })
            .preferredColorScheme(scheme)
        }
        .sheet(isPresented: $morning) { MorningCard().preferredColorScheme(scheme) }
        // Ayarlar › Destek › Tanıtımı yeniden göster: açık sayfa kapanır, sonra sihirbaz açılır
        .onReceive(NotificationCenter.default.publisher(for: Onboarding.replayNote)) { _ in
            router.sheet = nil
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { onboarding = true }
        }
        .fullScreenCover(isPresented: $onboarding) {
            // Sihirbaz bitince ya da geçilince (Onboarding.finish/skip görünümün içinde)
            OnboardingView {
                onboarding = false
                Task { await PrayerNotifier.reschedule() }
            }
            .preferredColorScheme(scheme)
            .appFontScale()
        }
        .fullScreenCover(item: $wakeTask) { t in
            WakeTaskView(task: t) {
                Task {
                    await WakeTasks.solved()
                    wakeTask = nil
                    if MorningCheck.due() { morning = true }
                }
            }
            .preferredColorScheme(scheme)
        }
        .tint(Theme.accent)
        .preferredColorScheme(scheme)
        // Uygulama içi yazı boyutu (Ayarlar; 2. analiz #77)
        .appFontScale()
        .task {
            // CI ekran görüntüsü: -landscape ile uygulama yatay açılır
            guard ProcessInfo.processInfo.arguments.contains("-landscape"),
                  let scene = UIApplication.shared.connectedScenes.first(where: { $0 is UIWindowScene }) as? UIWindowScene
            else { return }
            scene.requestGeometryUpdate(.iOS(interfaceOrientations: .landscapeRight))
        }
        .fullScreenCover(item: $screen) { s in
            NavigationStack { s.view }
                .preferredColorScheme(scheme)
        }
        .sheet(item: $router.sheet) { s in
            NavigationStack {
                s.view
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) { Button(L("common.done")) { router.sheet = nil } }
                    }
            }
            .tint(Theme.accent)
            .preferredColorScheme(scheme)
        }
    }

    private var content: some View {
        tabContent.id("\(router.tab.rawValue)-\(router.home)")
    }

    @ViewBuilder private var tabContent: some View {
        switch router.tab {
        case .clock: ClockTab()
        case .weather: NavigationStack { WeatherView() }
        case .calendar: CalendarTab().pageGate("calendar", ["calendar"])
        case .world: NavigationStack { WorldClockView() }
        case .seasons: NavigationStack { SeasonsView() }
        case .prayer: PrayerTab()
        case .tools: ToolsTab()
        }
    }

    private var scheme: ColorScheme? { appearance == "light" ? .light : appearance == "dark" ? .dark : nil }

    /// Ekran görüntüsü için: -openScreen weather gibi bir argümanla alt ekran doğrudan açılır (CI)
    @State private var screen = UserDefaults.standard.string(forKey: "openScreen").flatMap(DebugScreen.init(rawValue:))
}

/// iPad ve Mac kenar çubuğu (Seçenek B): Saat ve açık özellikler, sonra Tümü ve kategorileri, en sonda Ayarlar
private struct Sidebar: View {
    @State private var router = Router.shared
    @AppStorage(Features.key) private var features = ""

    var body: some View {
        let _ = features // değişince yeniden çizilir
        let on = Set(Features.barOptions.filter(Features.isOn))
        List {
            Section {
                ForEach([AppTab.clock] + Features.barOptions.filter(on.contains), id: \.self) { t in
                    row(t.title, LineIconMap.tab(t), LineIconMap.tabColor(t), selected: router.tab == t) {
                        router.toolsPath = []; router.tab = t
                    }
                }
                if !on.isEmpty {
                    row(L("tab.all"), LineIconMap.tab(.tools), LineIconMap.tabColor(.tools),
                        selected: router.tab == .tools && router.toolsPath.isEmpty) {
                        router.toolsPath = []; router.tab = .tools
                    }
                }
            }
            if !on.isEmpty {
                ForEach(AllCat.allCases, id: \.self) { cat in
                    let list = AllPrefs.entries.filter { $0.cat == cat && $0.route != nil && AllPrefs.visible($0) }
                    if !list.isEmpty {
                        Section(cat.title) {
                            ForEach(list) { e in entryRow(e) }
                        }
                    }
                }
            }
            Section {
                row(L("account.profile"), "person.crop.circle", Theme.sage, selected: router.tab == .tools && router.toolsPath.isEmpty) {
                    router.tab = .tools; router.toolsPath = []
                }
                row(L("settings.title"), "gear", Theme.dusk, selected: router.tab == .tools && router.toolsPath.first == .settings) {
                    router.tab = .tools; router.toolsPath = [.settings]
                }
            }
        }
        .listStyle(.sidebar)
        .navigationTitle(L("app.displayName"))
    }

    private func entryRow(_ e: AllEntry) -> some View {
        row(e.title, LineIconMap.entry(e.id) ?? "grid", e.cat.color, selected: router.tab == .tools && router.toolsPath.first == e.route) {
            AllPrefs.used(e.id)
            router.tab = .tools
            if let r = e.route { router.toolsPath = [r] }
        }
    }

    /// Kenar çubuğu satırı: iki tonlu simge (22 pt, daire yok; DUOTONE.md), konu renginde
    private func row(_ title: String, _ icon: String, _ color: Color, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Label { Text(title).foregroundStyle(Theme.text) } icon: { DuoIcon(name: icon, size: 22, color: color) }
        }
        .listRowBackground(selected ? Theme.accentSoft : Color.clear)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// Alt bar: açık özelliklerin düğmeleri (simge + kısa ad; seçili olan uygulama renginde). 24 Aralık 2026'dan beri (patronun isteği)
/// boş yer varsa Tümü'nden önce "Ekle": menüden Vakitler, Dünya saatleri, Uyku ve Tebrik/Kutlama kartları (sıra her dilde aynı;
/// çubuktan çıkarılmışsa Hava ve Takvim de). Uzun basınca "Alt çubuktan kaldır". Android'deki TabBar ile aynı.
private struct TabBar: View {
    let tabs: [AppTab]
    @Binding var selection: AppTab
    @State private var router = Router.shared
    @AppStorage(Features.key) private var features = ""
    @AppStorage(Features.barKey) private var bar = ""
    @AppStorage(Features.toolsKey) private var barTools = ""
    /// Basılı tutup sağa sola sürükleyerek sıralama (28 Aralık 2026, patronun isteği)
    @State private var dragging: AppTab?
    @State private var dx: CGFloat = 0
    @State private var dragShift: CGFloat = 0
    @State private var slotW: CGFloat = 0
    @State private var removeAsk: AppTab?

    private var tools: [String] { Features.parseTools(barTools) }
    /// Çubuktan açılan araç gösteriliyorsa onun düğmesi seçili (Tümü değil)
    private var activeTool: String? {
        guard selection == .tools, let t = router.barTool, router.toolsPath.first == Features.toolRoute(t) else { return nil }
        return t
    }
    /// Saat ekranındaki düğmeden açılan araç: Saat seçili görünür
    private var clockTool: Bool { selection == .tools && router.clockTool }

    var body: some View {
        let room = Features.barRoom(bar: bar, tools: barTools)
        let middle = tabs.filter { $0 != .tools }
        HStack(spacing: 0) {
            ForEach(middle, id: \.self) { tab in
                let on = tab == .clock ? (selection == .clock || clockTool) : (tab == selection && activeTool == nil && !clockTool)
                let movable = tab != .clock
                item(DuoIcon(name: LineIconMap.tab(tab), size: 24, color: on ? Theme.accent : Theme.muted),
                     title: tab.barTitle, on: on) {
                    // Seçili sekmeye yeniden dokununca o sekmenin ana sayfası (ör. Takvim'in alt sayfasından takvime; 1 Ocak 2027)
                    if on && !clockTool { router.home += 1 }
                    selection = tab
                    router.barTool = nil
                    router.clockTool = false
                }
                .offset(x: dragging == tab ? dx - dragShift : 0)
                .scaleEffect(dragging == tab ? 1.1 : 1)
                .zIndex(dragging == tab ? 1 : 0)
                .simultaneousGesture(dragGesture(tab), including: movable ? .all : .subviews)
            }
            if room > 0 { addMenu }
            item(DuoIcon(name: LineIconMap.tab(.tools), size: 24, color: selection == .tools && activeTool == nil && !clockTool ? Theme.accent : Theme.muted),
                 title: AppTab.tools.barTitle, on: selection == .tools && activeTool == nil && !clockTool) {
                // Seçili sekmeye yeniden dokununca Tümü'nün listesine dönülür
                if selection == .tools && activeTool == nil && !clockTool { router.toolsPath = []; router.home += 1 }
                router.barTool = nil
                router.clockTool = false
                selection = .tools
            }
        }
        .padding(.horizontal, 2)
        .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { w in
            slotW = w / CGFloat(max(1, middle.count + (room > 0 ? 1 : 0) + 1))
        }
        .background(.bar)
        .overlay(alignment: .top) { Divider() }
        // Sürüklemeden bırakılınca (Saat, Dünya ve Tümü dışında) "Alt çubuktan kaldır"
        .confirmationDialog(removeAsk?.barTitle ?? "", isPresented: Binding(get: { removeAsk != nil }, set: { if !$0 { removeAsk = nil } }),
                            titleVisibility: .visible) {
            Button(L("bar.remove"), role: .destructive) {
                if let t = removeAsk {
                    Features.toggleBar(t)
                    if selection == t { selection = .clock }
                }
                removeAsk = nil
            }
        }
    }

    private func dragGesture(_ tab: AppTab) -> some Gesture {
        LongPressGesture(minimumDuration: 0.4)
            .sequenced(before: DragGesture(minimumDistance: 0))
            .onChanged { v in
                guard case .second(true, let d) = v else { return }
                if dragging != tab { dragging = tab; dragShift = 0; UIImpactFeedbackGenerator(style: .medium).impactOccurred() }
                dx = d?.translation.width ?? 0
                let shown = dx - dragShift
                let list = Features.parseBar(bar)
                guard slotW > 0, let i = list.firstIndex(of: tab) else { return }
                if shown > slotW / 2, i < list.count - 1 { Features.moveBar(tab, 1); dragShift += slotW }
                else if shown < -slotW / 2, i > 0 { Features.moveBar(tab, -1); dragShift -= slotW }
            }
            .onEnded { v in
                if case .second(true, let d) = v, abs(d?.translation.width ?? 0) < 12 { removeAsk = tab }
                dragging = nil; dx = 0; dragShift = 0
            }
    }

    private func open(_ t: String) {
        router.barTool = t
        router.toolsPath = [Features.toolRoute(t)]
        selection = .tools
    }

    /// "Ekle": menü "Alt çubuğa ekle"
    private var addMenu: some View {
        let inBar = Features.parseBar(bar)
        let tabChoices = [AppTab.weather, .calendar, .prayer, .world].filter { !inBar.contains($0) }
        let toolChoices: [String] = []
        return Menu {
            Section(L("bar.addTitle")) {
                ForEach(tabChoices, id: \.self) { t in
                    Button {
                        if !Features.isOn(t) { Features.set(t, on: true) }
                        if !Features.parseBar(UserDefaults.standard.string(forKey: Features.barKey) ?? "").contains(t) { Features.toggleBar(t) }
                        router.barTool = nil
                        selection = t
                    } label: {
                        // Dünya saatleri tam adıyla (patronun isteği: "Dünya" anlaşılmayabilir)
                        Text(t == .world ? L("world.h1") : t.title)
                    }
                }
                ForEach(toolChoices, id: \.self) { id in
                    Button {
                        Features.addBarTool(id)
                        open(id)
                    } label: { Text(Features.toolTitle(id)) }
                }
            }
        } label: {
            VStack(spacing: 3) {
                Image(systemName: "plus").font(.system(size: 16, weight: .semibold))
                    .frame(width: 44, height: 28)
                    .overlay(Capsule().strokeBorder(Theme.accent.opacity(0.7), lineWidth: 1.5))
                Text(L("bar.add")).font(.system(size: 11)).lineLimit(1).minimumScaleFactor(0.7)
            }
            .foregroundStyle(Theme.accent)
            .frame(maxWidth: .infinity)
            .padding(.top, 5).padding(.bottom, 3)
            .contentShape(Rectangle())
        }
        .accessibilityLabel(L("bar.addTitle"))
    }

    private func item(_ icon: some View, title: String, on: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 3) {
                // Seçili sekmede simgenin arkasında ana rengin açık tonunda hap (sitedeki .nav gibi; 2. analiz #95)
                icon
                    .frame(width: 56, height: 30)
                    .background(Capsule().fill(on ? Theme.accentSoft : Color.clear))
                Text(title)
                    .font(.system(size: 11, weight: on ? .medium : .regular))
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
            }
            .frame(maxWidth: .infinity)
            .padding(.top, 5)
            .padding(.bottom, 3)
            .contentShape(Rectangle())
            .foregroundStyle(on ? Theme.accent : Theme.muted)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(title)
        .accessibilityAddTraits(on ? [.isSelected, .isButton] : .isButton)
    }
}

enum DebugScreen: String, Identifiable {
    case monthly, imsakiye, alarm, timer, stopwatch, pomodoro, datecalc, world, weather, seasons, settings, homeItems,
         privacy, about, list, globe, google, badges, notifications, morning, moon, look, qibla, mosques, night, sleep,
         wake, quran, sura, duas, zikir, track, zakat, esma, hadith, guide, method, journal, planner, breath, reldays, greet,
         qr, colors, wall, study, wakegame, language, dials, chess, metronome, talking, zodiac, timecalc, bridge, retire, exam, classroom, permissions,
         photo, account, profile, widgets, panchang, kaaba
    var id: String { rawValue }

    @MainActor @ViewBuilder var view: some View {
        let place = AppPlace.stored()
        switch self {
        case .monthly: MonthlyPrayerView(place: place)
        case .imsakiye:
            if let r = CalendarData.shared.nextRamadan(from: CalendarDay(Date())) { ImsakiyeView(place: place, ramadan: r) }
        case .alarm: AlarmsView()
        case .timer: TimerView()
        case .stopwatch: StopwatchView()
        case .pomodoro: PomodoroView()
        case .sleep: SleepView()
        case .wake:
            // Görev ekranı örneği (CI ekran görüntüsü): orta zorlukta matematik
            WakeTaskView(task: PendingWakeTask(task: "math", level: 2, code: "", wakeCheck: true, title: L("sleep.alarmLabel"),
                                               rise: false, rings: 0, repeatID: nil)) {}
        case .wall:
            // Alarm duvar kâğıdıyla görev ekranı (2. analiz #2): gün batımı zemini
            WakeTaskView(task: PendingWakeTask(task: "math", level: 1, code: "", wakeCheck: false, title: L("sleep.alarmLabel"),
                                               rise: false, rings: 0, repeatID: nil, wall: "sunset")) {}
        case .datecalc: DateCalcView()
        case .journal: JournalView()
        case .breath: BreathView()
        case .study: StudyView()
        case .wakegame: WakeGameView()
        case .language: LanguageView()
        case .dials: DialGalleryView()
        case .chess: ChessClockView()
        case .metronome: MetronomeView()
        case .talking: TalkingClockView()
        case .zodiac: ZodiacView()
        case .timecalc: TimeCalcView()
        case .bridge: BridgeView()
        case .retire: RetireView()
        case .exam: ExamTimerView()
        case .classroom: ClassroomView()
        case .permissions: NotificationsView() // İzinler sayfası kalktı (28 Aralık 2026)
        case .account: AccountView()
        case .profile: ProfileView()
        case .photo: PhotoLightView()
        // Özel ürün sayfası görselleri (15 Kasım 2026)
        case .widgets: WidgetGalleryView()
        case .panchang: PanchangView()
        case .kaaba: KaabaView()
        case .planner: MeetingPlannerView()
        case .world: WorldClockView()
        case .weather: WeatherView()
        case .seasons: SeasonsView()
        case .settings: SettingsView()
        case .homeItems: HomeItemsView()
        case .privacy: PrivacyView()
        case .about: AboutView()
        case .list: AboutView() // e-posta listesi uygulamadan kalktı (28 Aralık 2026)
        case .google: GoogleCalendarGuide()
        case .badges: BadgesView()
        case .notifications: NotificationsView()
        case .morning: MorningCard()
        case .moon: MoonView()
        case .look: AppearanceView()
        case .qibla: QiblaView()
        case .quran: QuranView()
        case .sura: SuraView(sura: 36, start: 1)
        case .duas: DuasView()
        case .esma: EsmaView()
        case .hadith: HadithView()
        case .guide: PrayerGuideView()
        case .method: PrayerMethodView()
        case .zikir: ZikirView()
        case .track: TrackerView()
        case .zakat: ZakatView()
        case .reldays: ReligiousDaysView()
        case .greet: GreetingView()
        case .qr: AboutView() // QR kodla paylaşma kalktı (28 Aralık 2026)
        case .colors: AccentPickerView()
        case .mosques: NearbyMosquesView(place: place)
        case .night: FullscreenClock() // -nightMode on ile gece modu
        case .globe:
            // App Store önizleme videosu için: tam ekran dönen dünya
            GlobeView(fullscreen: true)
                .ignoresSafeArea()
                .toolbar(.hidden, for: .navigationBar)
                .statusBarHidden()
        }
    }
}

extension Notification.Name {
    /// Tam ekran saati kapatır (rozet bildirimine dokununca)
    static let closeFullscreen = Notification.Name("saattarih.closeFullscreen")
}
