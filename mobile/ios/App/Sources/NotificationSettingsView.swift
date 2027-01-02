import SwiftUI
import UIKit
import SaatCore

/// Vakit bildirimleri: vakitler tek tek, bildirim zamanı, ses, diğer hatırlatmalar. 1 Ocak 2027'den beri ayrı pencere değil,
/// Ayarlar › Bildirimler'in (NotificationsView) içindeki bölümler; Vakitler › Daha fazla › Bildirimler aynı sayfayı açar.
struct PrayerNotifySections: View {
    @Environment(\.openURL) private var openURL
    @AppStorage(NotificationPrefs.enabledKey) private var enabled = true
    @AppStorage(NotificationPrefs.prayersKey) private var prayersRaw = NotificationPrefs.defaultPrayers
    @AppStorage(NotificationPrefs.leadKey) private var lead = 0
    @AppStorage(SoundMode.key) private var sound = SoundMode.adhan.rawValue
    @AppStorage(AdhanVoice.key) private var adhanVoice = AdhanVoice.medina.rawValue
    @State private var denied = false

    /// Vaktin ayrıntı sayfası; navigationDestination üst sayfada (Form'un içinde olmaz)
    @Binding var openPrayer: Prayer?
    /// Tam zamanında bildirim yetkisi iOS'ta yok; yalnız bildirim izni satırı var

    var body: some View {
        Group {
            // Düzen (27 Aralık 2026, patronun isteği): başlık ve ana anahtar yok; vakitler tek tek açılır (sık liste,
            // vaktin adına dokununca o vaktin süre, ses, günleri), genel bildirim zamanı ve ses, Dinle küçük düğme,
            // en altta kilit ekranında sıradaki vakit. Ezan kaydının atfı Hakkında'da. Android'deki NotificationSettingsScreen ile aynı.
                // Bildirim izni satırı 2 Ocak 2027'den beri sayfanın en üstünde (NotificationsView)
                // "Tüm bildirimler" 1 Ocak 2027'de sayfanın en üstüne taşındı (alarmlar dahil hepsini kapatır)
                // "Namaz vakitleri" ayrı başlık değil, vakitler bölümünün başlığı (2 Ocak 2027, patronun isteği)
                Section {
                    // Başlıktaki ana anahtar (2 Ocak 2027, patronun isteği): açıkken vakitler görünür
                    Toggle(isOn: Binding(get: { enabled }, set: { master($0) })) {
                        Text(L("notify.cat.prayer")).font(.headline).foregroundStyle(Theme.ink)
                    }
                    .tint(Theme.ok) // ana anahtar yeşil
                    if enabled { ForEach(Prayer.allCases, id: \.self) { prayer in
                        HStack {
                            Button { if isOn(prayer) { openPrayer = prayer } } label: {
                                VStack(alignment: .leading, spacing: 1) {
                                    Text(prayer.localizedName).foregroundStyle(Theme.ink)
                                    if let s = custom(prayer) { Text(s).font(.caption).foregroundStyle(Theme.muted) }
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .contentShape(Rectangle())
                            }
                            .buttonStyle(.borderless)
                            Toggle("", isOn: Binding(get: { isOn(prayer) }, set: { toggle(prayer, $0) }))
                                .labelsHidden()
                                .scaleEffect(0.85)
                        }
                        .listRowInsets(EdgeInsets(top: 2, leading: 20, bottom: 2, trailing: 16))
                    } }
                } footer: {
                    if active { Text(L("notify.perPrayer.tap")) }
                }
                .task { await refreshDenied() }
                .onReceive(NotificationCenter.default.publisher(for: UIApplication.didBecomeActiveNotification)) { _ in
                    Task { await refreshDenied() }
                }
                .onChange(of: prayersRaw) { Task { await PrayerNotifier.rescheduleSoon() } }
                .onChange(of: lead) { Task { await PrayerNotifier.rescheduleSoon() } }
                .onChange(of: sound) { Task { await PrayerNotifier.rescheduleSoon() } }
                .onChange(of: adhanVoice) { Task { await PrayerNotifier.rescheduleSoon() } }
                // Zaman ve ses; Cuma ve öbür hatırlatmalar sabah özetinin kutusunda (2 Ocak 2027, patronun isteği)
                if active {
                    Section {
                      if active {
                        Picker(L("notify.timing"), selection: $lead) {
                            ForEach(PrayerAlerts.Settings.leadChoices, id: \.self) { m in
                                Text(Self.leadLabel(m)).tag(m)
                            }
                        }
                        // Ses seçimi (2 Ocak 2027, patronun isteği): "Dinle" yerine basılabilir satırlar; seçilen ses hemen
                        // çalar. 1–3 sesli duyuru, kısa zil, telefonun sesi; 4 ezan; 5 diğer sesler (içi sonra dolacak).
                        Text(L("notify.sound")).font(.footnote).foregroundStyle(Theme.muted)
                        ForEach(Self.soundButtons, id: \.rawValue) { m in
                            SoundOptionRow(label: m.label, selected: sound == m.rawValue) {
                                sound = m.rawValue
                                Task { await NotificationSounds.preview(mode: m, lead: m == .adhan ? 0 : lead,
                                                                         voice: AdhanVoice(rawValue: adhanVoice) ?? .medina) }
                            }
                        }
                        SoundOptionRow(label: L("notify.sound.more"), selected: false, enabled: false) {}
                        if sound == SoundMode.adhan.rawValue {
                            Text(L("notify.adhanVoice")).font(.footnote).foregroundStyle(Theme.muted)
                            ForEach(AdhanVoice.allCases, id: \.rawValue) { v in
                                SoundOptionRow(label: v.label, selected: adhanVoice == v.rawValue) {
                                    adhanVoice = v.rawValue
                                    Task { await NotificationSounds.preview(mode: .adhan, lead: 0, voice: v) }
                                }
                            }
                            if adhanVoice == AdhanVoice.full.rawValue {
                                Text(L("notify.adhan.fullNote")).font(.footnote).foregroundStyle(Theme.muted)
                            }
                        }
                      }
                    } footer: {
                        if sound == SoundMode.voice.rawValue && NotificationSounds.hasOnlyBasicVoice {
                            Text(L("notify.sound.better"))
                        }
                    }
                }
                // Diğer hatırlatmalar (Cuma, "Kıldınız mı?"…) namaz kutusunun altında, namaz anahtarı açıkken (2 Ocak 2027)

        }
    }

    static func leadLabel(_ m: Int) -> String {
        m == 0 ? L("notify.lead.zero") : String(format: L("notify.lead.minutes"), String(m))
    }

    /// Ana anahtar yok: kapalıysa (kurulumda "Hayır") bütün vakitler kapalı görünür
    private var active: Bool { enabled && !NotificationPrefs.decode(prayersRaw).isEmpty }
    private func isOn(_ prayer: Prayer) -> Bool { enabled && NotificationPrefs.decode(prayersRaw).contains(prayer) }

    /// Vakte özel ayar varsa satırın altındaki not ("15 dk önce · Özel"), yoksa nil
    private func custom(_ prayer: Prayer) -> String? {
        guard isOn(prayer) else { return nil }
        let ud = UserDefaults.standard
        let own = ud.object(forKey: NotificationPrefs.perLeadKey(prayer)) as? Int ?? -1
        let snd = ud.string(forKey: NotificationPrefs.perSoundKey(prayer)) ?? ""
        guard own >= 0 || !snd.isEmpty || !NotificationPrefs.daysOf(prayer).isEmpty else { return nil }
        return Self.leadLabel(own >= 0 ? own : lead) + " · " + L("notify.perPrayer.custom")
    }

    /// Vakit açılırken izin istenir (ilk seferde iOS sorar). Bildirimler kapalıysa yalnız o vakit seçilir.
    private func toggle(_ prayer: Prayer, _ on: Bool) {
        var set = enabled ? NotificationPrefs.decode(prayersRaw) : []
        guard on else {
            set.remove(prayer)
            prayersRaw = NotificationPrefs.encode(set)
            return
        }
        set.insert(prayer)
        prayersRaw = NotificationPrefs.encode(set)
        enabled = true
        Task {
            let status = await PrayerNotifier.authorizationStatus()
            var ok = PrayerNotifier.isAllowed(status)
            if status == .notDetermined { ok = await PrayerNotifier.requestAuthorization() }
            denied = !ok
            await PrayerNotifier.rescheduleSoon()
        }
    }

    /// Ses düğmelerinin sırası: üç basit ses, sonra ezan (Android'le aynı)
    static let soundButtons: [SoundMode] = [.voice, .chime, .system, .adhan]

    /// Ana anahtar: açılınca hiç vakit seçili değilse beş vakit gelir, izin istenir
    private func master(_ on: Bool) {
        guard on else { enabled = false; Task { await PrayerNotifier.rescheduleSoon() }; return }
        if NotificationPrefs.decode(prayersRaw).isEmpty { prayersRaw = NotificationPrefs.defaultPrayers }
        enabled = true
        Task {
            let status = await PrayerNotifier.authorizationStatus()
            var ok = PrayerNotifier.isAllowed(status)
            if status == .notDetermined { ok = await PrayerNotifier.requestAuthorization() }
            denied = !ok
            await PrayerNotifier.rescheduleSoon()
        }
    }

    private func allow() {
        Task {
            if await PrayerNotifier.authorizationStatus() == .notDetermined {
                denied = !(await PrayerNotifier.requestAuthorization())
                await PrayerNotifier.rescheduleSoon()
            } else if let url = URL(string: UIApplication.openSettingsURLString) {
                openURL(url)
            }
        }
    }

    private func refreshDenied() async {
        let status = await PrayerNotifier.authorizationStatus()
        denied = !PrayerNotifier.isAllowed(status) && active
    }
}

/// Vakte göre ayar (2. analiz #54): bu vakit için önceden bildirim süresi, ses ve günler; boşsa genel ayar
/// Vakitlere bağlı diğer hatırlatmalar (2 Ocak 2027, patronun isteği): Ayarlar › Bildirimler'de sabah ve akşam özetinin
/// altında, aynı kutuda. Ramazan'da ve önceki hafta sahur alarmı; Cuma ve "Kıldınız mı?" varsayılan açık, Güneş Kâbe'nin
/// üstünde, sünnet oruçlar kapalı. Kilit ekranında sıradaki vakit ve kamet kalktı. Android'deki PrayerReminderRows ile aynı.
struct PrayerReminderRows: View {
    @AppStorage(NotifyFeature.friday.key) private var friday = true
    @AppStorage(NotifyFeature.qibla.key) private var qibla = false
    @AppStorage(NotifyFeature.fasting.key) private var fasting = false
    @AppStorage(NotifyFeature.prayed.key) private var prayed = true

    var body: some View {
        Group {
            let phase = Ramadan.state(CalendarDay(Date(), timeZone: PlaceModel.shared.place.zone)).phase
            if phase == .soon || phase == .during { SahurAlarmPicker() }
            row(.friday, $friday)
            row(.prayed, $prayed)
            row(.qibla, $qibla)
            row(.fasting, $fasting)
            if fasting { FastingOptionsView { Task { await PrayerNotifier.rescheduleSoon() } } }
        }
        .onChange(of: [friday, qibla, fasting, prayed]) { Task { await PrayerNotifier.rescheduleSoon() } }
    }

    private func row(_ f: NotifyFeature, _ on: Binding<Bool>) -> some View {
        Toggle(isOn: on) { BoxLabel(f.title, duo: f.duo, tint: f.tint) }
            .listRowInsets(EdgeInsets(top: 3, leading: 16, bottom: 3, trailing: 16))
    }
}

struct PerPrayerSettings: View {
    let prayer: Prayer
    @State private var lead = -1
    @State private var sound = ""
    @State private var days: Set<Int> = []

    var body: some View {
        Form {
            Picker(L("notify.timing"), selection: $lead) {
                Text(L("notify.perPrayer.general")).tag(-1)
                ForEach(PrayerAlerts.Settings.leadChoices, id: \.self) { m in
                    Text(m == 0 ? L("notify.lead.zero") : String(format: L("notify.lead.minutes"), String(m))).tag(m)
                }
            }
            Picker(L("notify.sound"), selection: $sound) {
                Text(L("notify.perPrayer.general")).tag("")
                ForEach(SoundMode.allCases, id: \.rawValue) { Text($0.label).tag($0.rawValue) }
            }
            Section(L("notify.perPrayer.days")) {
                ForEach(1...7, id: \.self) { d in
                    Toggle(L("tools.alarm.dayNames.\(d - 1)"), isOn: dayBinding(d))
                }
            }
        }
        .themedBackground()
        .navigationTitle(prayer.localizedName)
        .onAppear(perform: load)
        .onChange(of: lead) { save() }
        .onChange(of: sound) { save() }
        .onChange(of: days) { save() }
    }

    private func dayBinding(_ d: Int) -> Binding<Bool> {
        Binding(get: { days.contains(d) }, set: { on in
            if on { days.insert(d) } else { days.remove(d) }
        })
    }

    private func load() {
        let ud = UserDefaults.standard
        lead = (ud.object(forKey: NotificationPrefs.perLeadKey(prayer)) as? Int) ?? -1
        sound = ud.string(forKey: NotificationPrefs.perSoundKey(prayer)) ?? ""
        days = NotificationPrefs.daysOf(prayer)
    }

    private func save() {
        let ud = UserDefaults.standard
        ud.set(lead, forKey: NotificationPrefs.perLeadKey(prayer))
        ud.set(sound, forKey: NotificationPrefs.perSoundKey(prayer))
        ud.set(days.sorted().map(String.init).joined(separator: ","), forKey: NotificationPrefs.perDaysKey(prayer))
        Task { await PrayerNotifier.rescheduleSoon() }
    }
}

/// Basılabilir ses satırı: seçili olan vurgulu ve işaretli (Android `SoundOption`)
struct SoundOptionRow: View {
    let label: String
    let selected: Bool
    var enabled = true
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack {
                Text(label)
                    .font(.body.weight(selected ? .semibold : .regular))
                    .foregroundStyle(!enabled ? Theme.faint : selected ? Theme.accent : Theme.ink)
                Spacer()
                if selected { Image(systemName: "checkmark").foregroundStyle(Theme.accent) }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .listRowBackground(selected ? Theme.accentSoft : nil)
    }
}
