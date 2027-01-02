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
    /// "Genel bildirimler" kutusunun anahtarı (2 Ocak 2027, patronun isteği; "Tüm bildirimler" kalktı)
    @AppStorage(NotifyFeature.generalKey) private var generalOn = true
    @AppStorage(NotifyFeature.sky.key) private var sky = true
    @AppStorage(NotifyFeature.photo.key) private var photo = true
    @AppStorage(NotifyFeature.friday.key) private var friday = true
    @AppStorage(NotifyFeature.qibla.key) private var qibla = false
    @AppStorage(NotifyFeature.fasting.key) private var fasting = false
    @AppStorage(Digest.morningKey) private var morningTime = Digest.morningMinutes
    @AppStorage(Digest.eveningKey) private var eveningTime = 1200
    /// Satırın adına dokununca: şu anki özet (1 Ocak 2027, patronun isteği)
    @State private var info: String?
    @State private var infoTitle = ""
    @State private var infoBody = ""
    @State private var openPrayer: Prayer?
    @State private var denied = false

    var body: some View {
        Form {
            // En üstte "Tüm bildirimler": kapalıyken sayfada başka ayar görünmez; açınca önceki ayarlar geri gelir (Android'le aynı)
            // Bildirim izni (2 Ocak 2027, patronun isteği): "Tüm bildirimler"in üstünde; izin verilmişse satır görünmez
            if denied {
                Section {
                    HStack {
                        Text(L("notify.permOff")).font(.subheadline)
                        Spacer()
                        Button(L("notify.permAllow")) { allow() }.fontWeight(.semibold)
                    }
                }
                .listRowBackground(Theme.accent.opacity(0.15))
            }
            settings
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
        .alert(infoTitle, isPresented: Binding(get: { info != nil }, set: { if !$0 { info = nil } })) {
            Button(L("common.close"), role: .cancel) {}
        } message: {
            Text(infoBody)
        }
        .onChange(of: [prayer, generalOn, morning, evening, calendar, seasons, moon, sun, weather, sky, photo, friday, qibla, fasting]) { reschedule() }
        .onChange(of: [morningTime, eveningTime]) { reschedule() }
    }

    @ViewBuilder private var settings: some View {
            // Bütün bildirimler tek kutuda, açıklamasız (28 Aralık 2026, patronun isteği: başlıklar ve notlar kalktı)
            // Vakitler açıkken izin satırı vakit bölümünde (tek satır, iki kez gösterilmez)
            // Sık satırlar (28 Aralık 2026, patronun isteği: aralar geniş)
            // Namaz ve genel bildirimler ayrı kutularda, her birinin başında kendi anahtarı (2 Ocak 2027, patronun isteği)
            Section {
                Toggle(isOn: $generalOn) {
                    Text(L("notify.general")).font(.headline).foregroundStyle(Theme.ink)
                }
                .tint(Theme.ok) // ana anahtar yeşil, öbürlerinden ayrı (2 Ocak 2027, patronun isteği)
                if generalOn {
                    // Günde iki genel bildirim (29 Aralık 2026, patronun kararı): sabah özeti ve akşam günün sözü
                    // Saat seçimi anahtarla aynı satırda (1 Ocak 2027, patronun isteği)
                    timeRow(.morning, $morning, $morningTime) { showInfo("morning") }
                    timeRow(.evening, $evening, $eveningTime) { showInfo("evening") }
                    // Cuma, "Kıldınız mı?", Güneş Kâbe'nin üstünde, sünnet oruçlar, kamet (ve Ramazan'da sahur alarmı) sabah
                    // özetiyle aynı kutuda, genel anahtara bağlı (2 Ocak 2027, patronun isteği); Vakitler kapalıyken görünmez
                    if Features.isOn(.prayer) { PrayerReminderRows() }
                }
                // Yatma saati, saat başı (2 Ocak 2027), uyku alışkanlıkları ve yaz saati değişimi (1 Ocak 2027) kalktı
            }
            // Vakit bildirimleri özetlerin altında (2 Ocak 2027, patronun isteği)
            if Features.isOn(.prayer) { PrayerNotifySections(openPrayer: $openPrayer) }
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

    private func showInfo(_ kind: String) {
        info = kind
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
        denied = !PrayerNotifier.isAllowed(await PrayerNotifier.authorizationStatus())
    }

    private func allow() {
        Task {
            if await PrayerNotifier.authorizationStatus() == .notDetermined {
                _ = await PrayerNotifier.requestAuthorization()
                await refresh()
                reschedule()
            } else if let url = URL(string: UIApplication.openSettingsURLString) {
                openURL(url)
            }
        }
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
