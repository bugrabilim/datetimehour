import SwiftUI
import UIKit
import SaatCore

/// Vakit bildirimleri: vakitler tek tek, bildirim zamanı, ses, diğer hatırlatmalar. 1 Ocak 2027'den beri ayrı pencere değil,
/// Ayarlar › Bildirimler'in (NotificationsView) içindeki bölümler; Vakitler › Daha fazla › Bildirimler aynı sayfayı açar.
struct PrayerNotifySections: View {
    @Environment(\.openURL) private var openURL
    @AppStorage(NotificationPrefs.enabledKey) private var enabled = true
    /// Kilit ekranında sıradaki vakit (31 Aralık 2026, patronun isteği; varsayılan kapalı, açılınca kilit ekranındaki hava kapanır)
    @AppStorage(LiveActivities.prayerKey) private var livePrayer = false
    @State private var askOne = false
    @State private var confirmedOne = false
    @AppStorage(NotificationPrefs.prayersKey) private var prayersRaw = NotificationPrefs.defaultPrayers
    @AppStorage(NotificationPrefs.leadKey) private var lead = 0
    @AppStorage(SoundMode.key) private var sound = SoundMode.adhan.rawValue
    @AppStorage(AdhanVoice.key) private var adhanVoice = AdhanVoice.medina.rawValue
    @State private var denied = false
    @AppStorage(NotifyFeature.friday.key) private var friday = true
    @AppStorage(NotifyFeature.qibla.key) private var qibla = false
    @AppStorage(NotifyFeature.fasting.key) private var fasting = true
    @AppStorage(NotifyFeature.kamet.key) private var kamet = false
    @AppStorage(NotifyFeature.kametKey) private var kametMin = 10
    @AppStorage(NotifyFeature.prayed.key) private var prayed = true
    /// Kilit ekranında / Dynamic Island'da sıradaki vakit (Live Activity; 2. analiz #199 ile Vakitler'den buraya)

    /// Vaktin ayrıntı sayfası; navigationDestination üst sayfada (Form'un içinde olmaz)
    @Binding var openPrayer: Prayer?
    /// Tam zamanında bildirim yetkisi iOS'ta yok; yalnız bildirim izni satırı var

    var body: some View {
        Group {
            // Düzen (27 Aralık 2026, patronun isteği): başlık ve ana anahtar yok; vakitler tek tek açılır (sık liste,
            // vaktin adına dokununca o vaktin süre, ses, günleri), genel bildirim zamanı ve ses, Dinle küçük düğme,
            // en altta kilit ekranında sıradaki vakit. Ezan kaydının atfı Hakkında'da. Android'deki NotificationSettingsScreen ile aynı.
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
                // "Tüm bildirimler" 1 Ocak 2027'de sayfanın en üstüne taşındı (alarmlar dahil hepsini kapatır)
                Section {
                    EmptyView()
                } header: {
                    Text(L("notify.cat.prayer"))
                }
                .task { await refreshDenied() }
                .onReceive(NotificationCenter.default.publisher(for: UIApplication.didBecomeActiveNotification)) { _ in
                    Task { await refreshDenied() }
                }
                .onChange(of: prayersRaw) { Task { await PrayerNotifier.reschedule() } }
                .onChange(of: lead) { Task { await PrayerNotifier.reschedule() } }
                .onChange(of: sound) { Task { await PrayerNotifier.reschedule() } }
                .onChange(of: adhanVoice) { Task { await PrayerNotifier.reschedule() } }
                .onChange(of: [friday, qibla, fasting, kamet, prayed]) { Task { await PrayerNotifier.reschedule() } }
                .onChange(of: kametMin) { Task { await PrayerNotifier.reschedule() } }
                Section {
                    ForEach(Prayer.allCases, id: \.self) { prayer in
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
                    }
                } header: {
                    Text(L("notify.toggleTitle"))
                } footer: {
                    if active { Text(L("notify.perPrayer.tap")) }
                }
                if active {
                    Section {
                        Picker(L("notify.timing"), selection: $lead) {
                            ForEach(PrayerAlerts.Settings.leadChoices, id: \.self) { m in
                                Text(Self.leadLabel(m)).tag(m)
                            }
                        }
                        Picker(L("notify.sound"), selection: $sound) {
                            ForEach(SoundMode.allCases, id: \.rawValue) { Text($0.label).tag($0.rawValue) }
                        }
                        if sound == SoundMode.adhan.rawValue {
                            Picker(L("notify.adhanVoice"), selection: $adhanVoice) {
                                ForEach(AdhanVoice.allCases, id: \.rawValue) { Text($0.label).tag($0.rawValue) }
                            }
                            if adhanVoice == AdhanVoice.full.rawValue {
                                Text(L("notify.adhan.fullNote")).font(.footnote).foregroundStyle(Theme.muted)
                            }
                        }
                        HStack {
                            Spacer()
                            Button {
                                Task { await NotificationSounds.preview(mode: SoundMode(rawValue: sound) ?? .adhan, lead: lead,
                                                                         voice: AdhanVoice(rawValue: adhanVoice) ?? .medina) }
                            } label: {
                                Label(L("notify.sound.preview"), systemImage: "play.circle.fill").font(.subheadline.weight(.semibold))
                            }
                            .buttonStyle(.bordered)
                            .buttonBorderShape(.capsule)
                        }
                    } footer: {
                        if sound == SoundMode.voice.rawValue && NotificationSounds.hasOnlyBasicVoice {
                            Text(L("notify.sound.better"))
                        }
                    }
                }
                // Diğer hatırlatmalar (27 Aralık 2026, patronun isteği; Ayarlar › Bildirimler'den taşındı): Ramazan'da ve
                // önceki hafta sahur alarmı, Cuma, Rashdul Qiblat, sünnet oruçlar. Android'deki NotificationSettingsScreen ile aynı.
                Section(L("notify.otherTitle")) {
                    Toggle(isOn: $livePrayer) { BoxLabel(L("live.prayer.toggle"), duo: "mosque", tint: Theme.accent) }
                        .tint(Theme.accent)
                        .onChange(of: livePrayer) { _, on in
                            // Kilit ekranında hava açıksa önce sorulur (1 Ocak 2027, patronun isteği)
                            if on, !confirmedOne, LiveWeather.lockOn { livePrayer = false; askOne = true; return }
                            confirmedOne = false
                            Task {
                                if on { await LiveWeather.apply(false, key: LiveWeather.key) }
                                LiveActivities.sync()
                            }
                        }
                        .liveOneAlert(isPresented: $askOne, toPrayer: true) { confirmedOne = true; livePrayer = true }
                    let phase = Ramadan.state(CalendarDay(Date(), timeZone: PlaceModel.shared.place.zone)).phase
                    if phase == .soon || phase == .during { SahurAlarmPicker() }
                    featureRow(.friday, $friday)
                    featureRow(.qibla, $qibla)
                    featureRow(.fasting, $fasting)
                    if fasting { FastingOptionsView { Task { await PrayerNotifier.reschedule() } } }
                    featureRow(.kamet, $kamet)
                    if kamet {
                        Picker(L("notify.cat.kamet"), selection: $kametMin) {
                            ForEach(NotifyFeature.kametChoices, id: \.self) { Text(T("notify.kamet.after", $0)).tag($0) }
                        }
                        .padding(.leading, 12)
                    }
                    featureRow(.prayed, $prayed)
                }
        }
    }

    private func featureRow(_ f: NotifyFeature, _ on: Binding<Bool>) -> some View {
        Toggle(isOn: on) {
            VStack(alignment: .leading, spacing: 2) {
                BoxLabel(f.title, duo: f.duo, tint: f.tint)
                Text(f.note).font(.caption).foregroundStyle(Theme.muted)
            }
        }
    }

    static func leadLabel(_ m: Int) -> String {
        m == 0 ? L("notify.lead.zero") : String(format: L("notify.lead.minutes"), String(m))
    }

    /// Ana anahtar yok: kapalıysa (kurulumda "Hayır") bütün vakitler kapalı görünür
    private var active: Bool { enabled && !NotificationPrefs.decode(prayersRaw).isEmpty }
    private var anyOn: Bool { active || friday || qibla || fasting || kamet || prayed }

    /// Hepsini kapatır; açınca beş vakit ve varsayılan hatırlatmalar (Cuma, sünnet oruçlar, "Kıldınız mı?") gelir
    private func setAll(_ on: Bool) {
        friday = on; fasting = on; prayed = on
        if !on { qibla = false; kamet = false; enabled = false; return }
        if NotificationPrefs.decode(prayersRaw).filter({ $0 != .sunrise }).isEmpty { prayersRaw = NotificationPrefs.defaultPrayers }
        toggle(.fajr, true)
    }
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
            await PrayerNotifier.reschedule()
        }
    }

    private func allow() {
        Task {
            if await PrayerNotifier.authorizationStatus() == .notDetermined {
                denied = !(await PrayerNotifier.requestAuthorization())
                await PrayerNotifier.reschedule()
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
        Task { await PrayerNotifier.reschedule() }
    }
}
