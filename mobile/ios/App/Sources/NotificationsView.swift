import SwiftUI
import UIKit
import SaatCore

/// Ayarlar › Bildirimler: her özelliğin bildirimi (varsayılan açık) tek sayfada; vakit bildirimleri (PrayerNotifySections) 1 Ocak 2027'den
/// beri en üstte, Vakitler açıkken. Vakitler › Daha fazla › Bildirimler de bu sayfayı açar.
struct NotificationsView: View {
    @Environment(\.openURL) private var openURL
    @AppStorage(NotificationPrefs.enabledKey) private var prayer = true
    @AppStorage(NotifyFeature.morning.key) private var morning = true
    @AppStorage(NotifyFeature.evening.key) private var evening = true
    @AppStorage(NotifyFeature.calendar.key) private var calendar = true
    @AppStorage(NotifyFeature.seasons.key) private var seasons = true
    @AppStorage(NotifyFeature.moon.key) private var moon = true
    @AppStorage(NotifyFeature.sun.key) private var sun = true
    @AppStorage(NotifyFeature.weather.key) private var weather = true
    @AppStorage(NotifyFeature.hourly.key) private var hourly = false
    @AppStorage(NotifyFeature.bedtime.key) private var bedtime = true
    /// "Tüm bildirimler" (1 Ocak 2027, patronun isteği): kapalıyken alarmlar dahil hiçbir bildirim kurulmaz
    @AppStorage(NotifyAll.key) private var allOn = true
    @AppStorage(NotifyFeature.sky.key) private var sky = true
    @AppStorage(NotifyFeature.photo.key) private var photo = true
    @AppStorage(NotifyFeature.friday.key) private var friday = true
    @AppStorage(NotifyFeature.qibla.key) private var qibla = true
    @AppStorage(NotifyFeature.fasting.key) private var fasting = false
    @AppStorage(Digest.morningKey) private var morningTime = Digest.morningMinutes
    @AppStorage(Digest.eveningKey) private var eveningTime = 1200
    /// Satırın adına dokununca: şu anki özet ya da yatma saati bildiriminin ne olduğu (1 Ocak 2027, patronun isteği)
    @State private var info: String?
    @State private var infoTitle = ""
    @State private var infoBody = ""
    @AppStorage(NotifyFeature.hourlyFromKey) private var hourlyFrom = 9
    @AppStorage(NotifyFeature.hourlyToKey) private var hourlyTo = 21
    @AppStorage(HourlyChime.everyKey) private var hourlyEvery = 60
    @AppStorage(HourlyChime.soundKey) private var hourlySound = "system"
    @AppStorage(HourlyChime.daysKey) private var hourlyDays = ""
    @State private var openPrayer: Prayer?
    @State private var denied = false

    var body: some View {
        Form {
            // En üstte "Tüm bildirimler": kapalıyken sayfada başka ayar görünmez; açınca önceki ayarlar geri gelir (Android'le aynı)
            Section {
                Toggle(isOn: $allOn) { BoxLabel(L("notify.master"), duo: "bell", tint: Theme.accent) }
                    .listRowInsets(EdgeInsets(top: 3, leading: 16, bottom: 3, trailing: 16))
            }
            if allOn { settings }
        }
        // Sık satırlar (28 Aralık 2026, patronun isteği): en küçük satır yüksekliği ve dikey boşluk azaldı
        .environment(\.defaultMinListRowHeight, 34)
        .listSectionSpacing(.compact)
        .themedBackground()
        .tint(Theme.accent)
        .navigationTitle(L("settings.notifications"))
        .navigationBarTitleDisplayMode(.large)
        .navigationDestination(item: $openPrayer) { PerPrayerSettings(prayer: $0) }
        .task { await refresh() }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.didBecomeActiveNotification)) { _ in
            Task { await refresh() }
        }
        .onChange(of: allOn) { Task { await NotifyAll.apply() } }
        .alert(infoTitle, isPresented: Binding(get: { info != nil }, set: { if !$0 { info = nil } })) {
            if info == "bedtime" {
                Button(L("sleep.plan")) {
                    let r = Router.shared
                    r.sheet = nil; r.clockTool = true; r.tab = .tools; r.toolsPath = [.sleep]
                }
            }
            Button(L("common.close"), role: .cancel) {}
        } message: {
            Text(infoBody)
        }
        .onChange(of: [prayer, morning, evening, calendar, seasons, moon, sun, weather, hourly, bedtime, sky, photo, friday, qibla, fasting]) { reschedule() }
        .onChange(of: [morningTime, eveningTime, hourlyFrom, hourlyTo, hourlyEvery]) { reschedule() }
        .onChange(of: [hourlySound, hourlyDays]) { reschedule() }
    }

    @ViewBuilder private var settings: some View {
            // Bütün bildirimler tek kutuda, açıklamasız (28 Aralık 2026, patronun isteği: başlıklar ve notlar kalktı)
            // Vakitler açıkken izin satırı vakit bölümünde (tek satır, iki kez gösterilmez)
            if denied && !Features.isOn(.prayer) {
                Section {
                    Text(L("notify.denied"))
                    Button(L("notify.openSettings")) {
                        if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                    }
                }
            }
            // Vakit bildirimleri en üstte (1 Ocak 2027, patronun isteği: Vakitler'deki bildirim sayfası buraya taşındı)
            if Features.isOn(.prayer) { PrayerNotifySections(openPrayer: $openPrayer) }
            // Sık satırlar (28 Aralık 2026, patronun isteği: aralar geniş)
            Section {
                // Günde iki genel bildirim (29 Aralık 2026, patronun kararı): sabah özeti ve akşam günün sözü
                // Saat seçimi anahtarla aynı satırda (1 Ocak 2027, patronun isteği)
                timeRow(.morning, $morning, $morningTime) { showInfo("morning") }
                timeRow(.evening, $evening, $eveningTime) { showInfo("evening") }
                infoRow(.bedtime, $bedtime) { showInfo("bedtime") }
                // Uyku alışkanlıkları ve yaz saati değişimi 1 Ocak 2027'de kalktı (patronun isteği)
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
                }
            } header: {
                if Features.isOn(.prayer) { Text(L("settings.color.general")) }
            }
            // Gök ve dünya bildirimleri kalktı (28 Aralık 2026, patronun isteği: Mevsimler sayfasıyla birlikte)
    }

    private func row(_ f: NotifyFeature, _ on: Binding<Bool>) -> some View {
        row(f.title, f.note, f.duo, f.tint, on)
    }

    /// Satır: iki tonlu simge (ad ve konu rengi açıkça; DUOTONE.md), başlık ve not
    private func row(_ title: String, _ note: String, _ duo: String, _ tint: Color, _ on: Binding<Bool>) -> some View {
        Toggle(isOn: on) { BoxLabel(title, duo: duo, tint: tint) }
            .listRowInsets(EdgeInsets(top: 3, leading: 16, bottom: 3, trailing: 16))
    }

    /// Satır adı dokunulur (bilgi açar), yanında küçük "i"; anahtar ayrı
    private func infoLabel(_ f: NotifyFeature, _ onInfo: @escaping () -> Void) -> some View {
        Button(action: onInfo) {
            HStack(spacing: 6) {
                BoxLabel(f.title, duo: f.duo, tint: f.tint)
                Image(systemName: "info.circle").font(.footnote).foregroundStyle(Theme.muted)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private func infoRow(_ f: NotifyFeature, _ on: Binding<Bool>, _ onInfo: @escaping () -> Void) -> some View {
        HStack(spacing: 8) {
            infoLabel(f, onInfo)
            Spacer(minLength: 4)
            Toggle("", isOn: on).labelsHidden()
        }
        .listRowInsets(EdgeInsets(top: 3, leading: 16, bottom: 3, trailing: 16))
    }

    private func showInfo(_ kind: String) {
        info = kind
        if kind == "bedtime" {
            infoTitle = L("notify.cat.bedtime")
            let status: String
            if SleepPlan.on, !SleepPlan.days.isEmpty {
                let bed = SleepPlan.wake - SleepPlan.duration
                status = T("notify.bedtime.next", SleepPlan.hm(bed), SleepPlan.hm(bed - SleepPlan.remind))
            } else {
                status = L("notify.bedtime.off")
            }
            infoBody = L("notify.bedtime.how") + "\n\n" + status
            return
        }
        infoTitle = L("notify.cat.\(kind)")
        infoBody = L("notify.preview.loading")
        Task {
            let p = await Digest.preview(evening: kind == "evening")
            guard info == kind else { return }
            if let p { infoTitle = p.title; infoBody = p.body } else { infoBody = L("notify.cat.\(kind).note") }
        }
    }

    /// "Sabah özeti   07:30  [anahtar]": saat yalnız açıkken seçilir
    private func timeRow(_ f: NotifyFeature, _ on: Binding<Bool>, _ time: Binding<Int>, _ onInfo: @escaping () -> Void) -> some View {
        HStack(spacing: 8) {
            infoLabel(f, onInfo)
            Spacer(minLength: 4)
            if on.wrappedValue {
                DatePicker("", selection: minutes(time), displayedComponents: .hourAndMinute).labelsHidden()
            }
            Toggle("", isOn: on).labelsHidden()
        }
        .listRowInsets(EdgeInsets(top: 3, leading: 16, bottom: 3, trailing: 16))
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
