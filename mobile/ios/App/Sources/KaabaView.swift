import SwiftUI
import WebKit

/*
 Kâbe canlı (28 Kasım 2026, patronun isteği: "Kâbe'den canlı yayın, yük bizde olmasın, Cuma hutbeleri olsun"; sitedeki
 /kabe-canli/ sayfası ve Android KaabaScreen ile aynı). Suudi Yayın Kurumu'nun resmî KSA Qur'an TV kanalı YouTube'un
 gelişmiş gizlilik oynatıcısıyla (youtube-nocookie.com); oynatıcı ancak "Canlı yayını göster"e dokununca yüklenir
 (kaaba.ok, telefonda kalır), görüntü YouTube'dan doğrudan gelir. Oynatıcı sitedeki
 /kabe-canli/oynatici/ sayfasında (video kimliği orada güncellenir). Cuma hutbesi: Diyanet'in kendi sayfası (metin kopyalanmaz).
 */
enum Kaaba {
    static let channel = "UCos52azQNBgW63_9uDJoPDA"
    static let youtube = URL(string: "https://www.youtube.com/channel/\(channel)/live")!
    static let mecca = TimeZone(identifier: "Asia/Riyadh") ?? .current
    private static let base = "https://dinhizmetleri.diyanet.gov.tr/kategoriler/yayinlarimiz/hutbeler/"
    /// Hutbe sayfaları: dil kodu, dilin kendi adı, adres (sitedeki KHUTBA ile aynı)
    static let khutba: [(id: String, name: String, url: URL)] = [
        ("tr", "Türkçe", URL(string: base + "t%C3%BCrk%C3%A7e")!),
        ("en", "English", URL(string: base + "english-(ingilizce)")!),
        ("ar", "العربية", URL(string: base + "%D8%B9%D8%B1%D8%A8%D9%8A-(arap%C3%A7a)")!),
    ]
    static let archive = URL(string: base + "hutbe-ar%C5%9Fivi")!
    /// Arayüz diline göre ilk hutbe sayfası: tr/az Türkçe, ar/ur/fa Arapça, öbürleri İngilizce
    static func mainKhutba(_ lang: String) -> Int { ["tr", "az"].contains(lang) ? 0 : ["ar", "ur", "fa"].contains(lang) ? 2 : 1 }

    /// Oynatıcı sayfası sitede (betiksiz, dizinlenmez): YouTube kanal adresiyle gömmeyi oynatmadığı için video kimliğiyle gömer;
    /// yayın yeniden başlayıp kimlik değişince uygulama güncellemesi gerekmez (src/data/kaaba.json, site yayınıyla)
    static let player = URL(string: "https://time.bumba.tr/kabe-canli/oynatici/")!
    /// Medine (26 Aralık 2026, Ramazan rakip analizi #17): aynı kurumun Saudi Sunnah TV kanalı (sitedeki kaaba.json medina)
    static let channelMedina = "UCROKYPep-UuODNwyipe6JMw"
    static let youtubeMedina = URL(string: "https://www.youtube.com/channel/\(channelMedina)/live")!
    static let playerMedina = URL(string: "https://time.bumba.tr/kabe-canli/oynatici-medine/")!
}

struct KaabaPlayer: UIViewRepresentable {
    let url: URL
    func makeUIView(context: Context) -> WKWebView {
        let c = WKWebViewConfiguration()
        c.allowsInlineMediaPlayback = true
        c.allowsPictureInPictureMediaPlayback = true
        c.websiteDataStore = .nonPersistent()
        let w = WKWebView(frame: .zero, configuration: c)
        w.isOpaque = false
        w.backgroundColor = .black
        w.scrollView.isScrollEnabled = false
        w.load(URLRequest(url: url))
        return w
    }
    func updateUIView(_ view: WKWebView, context: Context) {}
}

struct KaabaView: View {
    @AppStorage("kaaba.ok") private var ok = false
    @State private var medina = false
    @Environment(\.openURL) private var openURL

    var body: some View {
        let lang = AppLocale.code
        let main = Kaaba.khutba[Kaaba.mainKhutba(lang)]
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                VStack(alignment: .leading, spacing: 10) {
                    SectionTitle(text: L(medina ? "kaaba.liveHeadingMedina" : "kaaba.liveHeading"))
                    Picker(L("kaaba.pick"), selection: $medina) {
                        Text(L("kaaba.mecca")).tag(false)
                        Text(L("kaaba.medina")).tag(true)
                    }
                    .pickerStyle(.segmented)
                    ZStack {
                        RoundedRectangle(cornerRadius: 14).fill(ok ? Color.black : Theme.surface2)
                        if ok {
                            KaabaPlayer(url: medina ? Kaaba.playerMedina : Kaaba.player).id(medina).clipShape(RoundedRectangle(cornerRadius: 14))
                        } else {
                            VStack(spacing: 10) {
                                Text(L("kaaba.blocked")).font(.footnote).foregroundStyle(Theme.muted).multilineTextAlignment(.center)
                                Button(L("kaaba.show")) { ok = true }.buttonStyle(.borderedProminent)
                            }
                            .padding(16)
                        }
                    }
                    .aspectRatio(16 / 9, contentMode: .fit)
                    Text(L(medina ? "kaaba.sourceMedina" : "kaaba.source")).font(.footnote).foregroundStyle(Theme.muted)
                    Button(L("kaaba.ytLink")) { openURL(medina ? Kaaba.youtubeMedina : Kaaba.youtube) }.font(.subheadline.weight(.medium))
                    Text(L("kaaba.offline")).font(.footnote).foregroundStyle(Theme.muted)
                }
                .card()
                TimelineView(.everyMinute) { ctx in
                    HStack {
                        Text(L("kaaba.meccaTime")).foregroundStyle(Theme.muted)
                        Spacer()
                        Text([Fmt.bare(ctx.date, tz: Kaaba.mecca), Fmt.ampm(ctx.date, tz: Kaaba.mecca)].filter { !$0.isEmpty }.joined(separator: " "))
                            .font(.title2.weight(.semibold)).monospacedDigit().foregroundStyle(Theme.text)
                    }
                    .card()
                }
                VStack(alignment: .leading, spacing: 10) {
                    SectionTitle(text: L("kaaba.fridayHeading"))
                    Text(L("kaaba.khutbaText")).font(.subheadline).foregroundStyle(Theme.text)
                    Button("\(L("kaaba.khutbaLink")) (\(main.name))") { openURL(main.url) }
                        .buttonStyle(.borderedProminent)
                    HStack(spacing: 12) {
                        ForEach(Kaaba.khutba.filter { $0.id != main.id }, id: \.id) { k in
                            Button(k.name) { openURL(k.url) }.font(.subheadline)
                        }
                        Button(L("kaaba.khutbaArchive")) { openURL(Kaaba.archive) }.font(.subheadline)
                    }
                    Text(L("kaaba.meccaKhutba")).font(.footnote).foregroundStyle(Theme.muted)
                }
                .card()
            }
            .padding(16)
        }
        .themedBackground()
        .navigationTitle(L("kaaba.h1"))
        // Vakitler'in alt sayfalarında başlık görünür (28 Aralık 2026, soru 13)
        .navigationBarTitleDisplayMode(.large)
    }
}
