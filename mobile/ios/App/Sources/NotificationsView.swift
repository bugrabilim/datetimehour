import SwiftUI
import UIKit

/// Ayarlar › Bildirimler: her özelliğin bildirimi (varsayılan açık) tek sayfada; vakitlerin ayrıntısı kendi penceresinde.
struct NotificationsView: View {
    @Environment(\.openURL) private var openURL
    @AppStorage(NotificationPrefs.enabledKey) private var prayer = true
    @AppStorage(NotifyFeature.calendar.key) private var calendar = true
    @AppStorage(NotifyFeature.seasons.key) private var seasons = true
    @AppStorage(NotifyFeature.moon.key) private var moon = true
    @AppStorage(NotifyFeature.sun.key) private var sun = true
    @AppStorage(NotifyFeature.weather.key) private var weather = true
    @AppStorage(NotifyFeature.hourly.key) private var hourly = false
    @AppStorage(NotifyFeature.dst.key) private var dst = true
    @AppStorage(NotifyFeature.bedtime.key) private var bedtime = true
    @AppStorage(NotifyFeature.habits.key) private var habits = true
    @AppStorage(NotifyFeature.sky.key) private var sky = true
    @AppStorage(NotifyFeature.photo.key) private var photo = true
    @AppStorage(NotifyFeature.friday.key) private var friday = true
    @AppStorage(NotifyFeature.qibla.key) private var qibla = true
    @AppStorage(NotifyFeature.fasting.key) private var fasting = false
    @AppStorage(NotifyFeature.weatherTimeKey) private var weatherTime = 450
    @AppStorage("notify.weather.alerts") private var weatherAlerts = true
    @AppStorage(NotifyFeature.hourlyFromKey) private var hourlyFrom = 9
    @AppStorage(NotifyFeature.hourlyToKey) private var hourlyTo = 21
    @AppStorage(HourlyChime.everyKey) private var hourlyEvery = 60
    @AppStorage(HourlyChime.soundKey) private var hourlySound = "system"
    @AppStorage(HourlyChime.daysKey) private var hourlyDays = ""
    @State private var showPrayer = false
    @State private var denied = false

    var body: some View {
        Form {
            // Kısa giriş ve başlıklar altında kategoriler (25 Aralık 2026 sadeleştirmesi)
            Section {
                Text(L("notify.all.short")).font(.footnote)
            }
            if denied {
                Section {
                    Text(L("notify.denied"))
                    Button(L("notify.openSettings")) {
                        if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                    }
                }
            }
            Section(L("tab.prayer")) {
                row(L("notify.cat.prayer"), L("notify.cat.prayer.note"), "mosque", Theme.gold, $prayer)
                if prayer {
                    Button(L("notify.heading")) { showPrayer = true }
                }
            }
            // Vakitler'e bağlı bildirimler (10 Kasım 2026): yalnız Vakitler açıkken görünür ve gelir
            if Features.isOn(.prayer) {
                Section {
                    row(.friday, $friday)
                    row(.qibla, $qibla)
                    row(.fasting, $fasting)
                    if fasting { FastingOptionsView { reschedule() } }
                }
            }
            Section(L("tab.weather")) {
                row(.weather, $weather)
                if weather {
                    DatePicker(L("notify.cat.weather.time"), selection: minutes($weatherTime), displayedComponents: .hourAndMinute)
                    // Yarın belirgin soğuk/sıcak ve yağmur yaklaşıyor (2. analiz #110)
                    Toggle(isOn: $weatherAlerts) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(L("notify.weatherAlerts"))
                            Text(L("notify.weatherAlerts.note")).font(.caption).foregroundStyle(Theme.muted)
                        }
                    }
                    .tint(Theme.accent)
                }
            }
            Section(L("tab.calendar")) {
                row(.calendar, $calendar)
                row(.bedtime, $bedtime)
                row(.habits, $habits)
            }
            Section {
                row(.hourly, $hourly)
                if hourly {
                    hourPicker(L("notify.cat.hourly.from"), $hourlyFrom)
                    hourPicker(L("notify.cat.hourly.to"), $hourlyTo)
                    // Sıklık, günler ve sesli saat/hava (16 Kasım 2026, sahibin isteği)
                    Picker(L("notify.cat.hourly.every"), selection: $hourlyEvery) {
                        ForEach(HourlyChime.everyOptions, id: \.self) { Text(L("notify.cat.hourly.every.\($0)")).tag($0) }
                    }
                    Picker(L("notify.cat.hourly.sound"), selection: $hourlySound) {
                        ForEach(HourlyChime.soundOptions, id: \.self) { Text(L("notify.cat.hourly.sound.\($0)")).tag($0) }
                    }
                    VStack(alignment: .leading, spacing: 8) {
                        Text(L("alarm.days"))
                        HStack(spacing: 6) {
                            ForEach(1...7, id: \.self) { d in
                                let _ = hourlyDays
                                let on = HourlyChime.days.contains(d)
                                Button {
                                    var s = HourlyChime.days
                                    if on { s.remove(d) } else { s.insert(d) }
                                    if s.isEmpty { return } // en az bir gün
                                    hourlyDays = s.count == 7 ? "" : s.sorted().map(String.init).joined(separator: ",")
                                } label: {
                                    Text(L("calendar.weekdaysShort.\(d - 1)"))
                                        .font(.footnote.weight(on ? .semibold : .regular))
                                        .frame(maxWidth: .infinity, minHeight: 32)
                                        .background(on ? Theme.accentSoft : Theme.surface2, in: Capsule())
                                        .foregroundStyle(on ? Theme.accent : Theme.muted)
                                }
                                .buttonStyle(.borderless)
                                .accessibilityLabel(L("tools.alarm.dayNames.\(d - 1)"))
                                .accessibilityAddTraits(on ? .isSelected : [])
                            }
                        }
                    }
                    if hourlySound != "system" {
                        Text(L("notify.cat.hourly.speakNote")).font(.caption).foregroundStyle(Theme.muted)
                    }
                }
                row(.dst, $dst)
            } header: {
                Text(L("tab.clock"))
            } footer: {
                Text(L("notify.all.limit"))
            }
            Section(L("all.cat.sky")) {
                row(.seasons, $seasons)
                row(.moon, $moon)
                // Olay seçimi ve önceden haber verme (2. analiz #152)
                if moon { SunMoonOptionsView(moon: true) { reschedule() } }
                row(.sun, $sun)
                if sun { SunMoonOptionsView(moon: false) { reschedule() } }
                row(.sky, $sky)
                // Fotoğraf ışığı (9 Kasım 2026): yalnız ekran bir kez açıldıysa kurulur (notta yazar)
                row(.photo, $photo)
                if photo { PhotoOptionsView { reschedule() } }
            }
        }
        .themedBackground()
        .tint(Theme.accent)
        .navigationTitle(L("settings.notifications"))
        .navigationBarTitleDisplayMode(.large)
        .sheet(isPresented: $showPrayer) { NotificationSettingsView() }
        .task { await refresh() }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.didBecomeActiveNotification)) { _ in
            Task { await refresh() }
        }
        .onChange(of: [prayer, calendar, seasons, moon, sun, weather, hourly, dst, bedtime, habits, sky, photo, friday, qibla, fasting]) { reschedule() }
        .onChange(of: [weatherTime, hourlyFrom, hourlyTo, hourlyEvery]) { reschedule() }
        .onChange(of: [hourlySound, hourlyDays]) { reschedule() }
        .onChange(of: weatherAlerts) { reschedule() }
    }

    private func row(_ f: NotifyFeature, _ on: Binding<Bool>) -> some View {
        row(f.title, f.note, f.duo, f.tint, on)
    }

    /// Satır: iki tonlu simge (ad ve konu rengi açıkça; DUOTONE.md), başlık ve not
    private func row(_ title: String, _ note: String, _ duo: String, _ tint: Color, _ on: Binding<Bool>) -> some View {
        Toggle(isOn: on) {
            VStack(alignment: .leading, spacing: 2) {
                BoxLabel(title, duo: duo, tint: tint)
                Text(note).font(.caption).foregroundStyle(Theme.muted)
            }
        }
    }

    private func hourPicker(_ title: String, _ value: Binding<Int>) -> some View {
        Picker(title, selection: value) {
            ForEach(0..<24, id: \.self) { h in
                let at = Calendar.current.date(bySettingHour: h, minute: 0, second: 0, of: Date()) ?? Date()
                Text([Fmt.bare(at), Fmt.ampm(at)].filter { !$0.isEmpty }.joined(separator: " ")).tag(h)
            }
        }
    }

    /// Gece yarısından dakika ↔ saat seçici
    private func minutes(_ value: Binding<Int>) -> Binding<Date> {
        Binding {
            Calendar.current.startOfDay(for: Date()).addingTimeInterval(Double(value.wrappedValue * 60))
        } set: { date in
            let c = Calendar.current.dateComponents([.hour, .minute], from: date)
            value.wrappedValue = (c.hour ?? 7) * 60 + (c.minute ?? 30)
        }
    }

    private func reschedule() {
        Task {
            // İzin hiç sorulmadıysa açarken sorulur
            if await PrayerNotifier.authorizationStatus() == .notDetermined { _ = await PrayerNotifier.requestAuthorization() }
            await PrayerNotifier.reschedule()
            await refresh()
        }
    }

    private func refresh() async {
        denied = await PrayerNotifier.authorizationStatus() == .denied
    }
}

/// Sünnet oruç bildirimi ayrıntısı (10 Kasım 2026; Android'deki FastingOptions ile aynı): hangi oruçlar
struct FastingOptionsView: View {
    let changed: () -> Void
    @State private var kinds: Set<String> = []

    var body: some View {
        Group {
            ForEach(SunnahFasts.all, id: \.self) { k in
                Toggle(L("fast.\(k)"), isOn: Binding(get: { kinds.contains(k) }, set: { on in
                    if on { kinds.insert(k) } else { kinds.remove(k) }
                    SunnahFasts.setKinds(kinds)
                    changed()
                }))
                .padding(.leading, 12)
            }
        }
        .onAppear { kinds = SunnahFasts.kinds(place: PlaceModel.shared.place) }
    }
}
