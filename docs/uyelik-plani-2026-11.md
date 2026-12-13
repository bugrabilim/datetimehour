# Üyelik planı (10 Kasım 2026; sahibin kararlarıyla)

Sahibin kararları: üyelikle gelecek işler **ücretsizdir, yalnız üyelik ister** (10 Kasım 2026); bağış ayrı
değerlendirilir; **sitede üyelik yok** (#102, standart da statik sitede yasaklar). Üyelik yalnız iOS ve Android
uygulamalarında. Sahibin yanıtları (10 Kasım 2026): sıra uygun; **giriş e-posta ve şifreyle, Google, Apple ya da
başka giriş yok**; aydınlatma ve açık rıza metinlerini Claude yazar; şikâyetlere sahip bakar. Aşama 1'in sunucusu
`server/`'da yazıldı (aşağıda "Durum").

## Üyelikle gelecek işler
| Aşama | İş | Kaynak |
|---|---|---|
| 1 | **Hesap:** kayıt/giriş, görünen ad, çıkış, e-posta değiştirme, verilerimi indir, hesabı sil | Standart madde 7 |
| 2 | **Ortak zikir ve hatim halkaları:** davetle kurulan küçük gruplar; ortak hedefli zikir (her üye kendi sayacından ekler, canlı toplam, bitiş tarihi) ve 30 cüzün paylaştırıldığı hatim (cüz al, bitince işaretle, hatim bitince yenisi) | 2. analiz #75 |
| 3 | **Arkadaşlarla uyanma grupları:** 2–10 kişi; alarmı kapatınca "uyandım" saati gruba gider (grup başına aç/kapa), grubun ortak serisi; sanal para yok | 2. analiz #53 |
| 4 | **Favori camilere yazılan notların paylaşımı:** kişi notunu paylaşmayı seçerse aynı camiyi açan başkaları görür | 4 Kasım 2026 kararı |

Bilerek yok: herkese açık sohbet/akış, mesajlaşma, radyo, fetva araması, kişinin namaz/oruç takibinin ya da
konumunun sunucuya gitmesi (bunlar telefonda kalır).

## Mimari
- **Yeni sunuculu uygulama** (Coolify, ana altyapının kurduğu): aynı depoda `server/` klasörü, Node 22.23.4,
  çerçevesiz `node:http` ve **Better Auth** 1.7.20 (MIT; e-posta + şifre, e-posta doğrulama, şifre sıfırlama,
  mobil için taşıyıcı belirteç, giriş denemesi sınırı; şifre özeti ve oturum mantığı elle yazılmaz, standart
  madde 7) ve `pg` 8.23.1; iki bağımlılık, sürümler sabit.
  Adres önerisi `hesap.time.bumba.tr` (`time.bumba.tr/api/v1/` zaten açık veri olduğu için ayrı alt alan).
  Site statik kalır; sitenin Coolify izleme yolları `server/**`'u kapsamaz.
- **Veritabanı:** merkezi PostgreSQL 18, ayrı veritabanı ve rol, `DATABASE_URL` ortamda; gece R2 yedeği. Yalnız
  ekleyici değişiklik (yeni tablo/sütun).
- **E-posta:** doğrulama, şifre sıfırlama, adres değişikliği onayı, "bu adresle hesabınız var", kullanılmayan
  hesap uyarısı ve silme bildirimi; Resend ile `bilgi@bumbagroup.com`'dan, gönderen adı "Saat Tarih", 19 dilde
  (`server/i18n/mail.json`). Tanıtım e-postası yok (ortak liste ayrı; "üye olmak listeye katılmak değildir").
- **Giriş (madde 7 tam):** e-posta + şifre (8–128 karakter); kayıt e-posta doğrulaması ister (bağlantı 24 saat),
  doğrulanmadan giriş yok; şifre sıfırlama (bağlantı 1 saat, tek kullanım, bütün oturumlar kapanır); aynı adresle
  yeniden kayıt hesabın varlığını ele vermez (yanıt aynı, sahibine e-posta gider). Google ve Apple ile giriş yok
  (sahibin kararı); Apple'ın 4.8 kuralı yalnız üçüncü taraf girişi sunan uygulamalara Apple ile girişi şart koşar.
- **E-postadaki bağlantılar sitede açılır** (statik, noindex): şifre sıfırlama formu `time.bumba.tr/hesap/sifre/`
  (diğer dillerde `/<dil>/account/password/`) betiksiz `hesap.time.bumba.tr/sifre`'ye gönderir ve sonuçla döner;
  doğrulama sonucu `/hesap/dogrulandi/` (`/<dil>/account/verified/`). Sitenin CSP `form-action`'ına
  `https://hesap.time.bumba.tr` eklenir. Sunucu kullanıcıya sayfa göstermez (çerez bandı ve 19 dil sitede var).
- **Mobil:** belirteç iOS'ta Anahtar Zinciri'nde, Android'de Keystore ile şifreli; hesap ekranı Ayarlar › Hesap
  (görünen ad, e-posta, dil ve tema [uygulamadaki ayarlar], e-posta listesi formu, verilerimi indir, çıkış, hesabı
  sil). Hesap yoksa uygulamanın bugünkü her özelliği aynen çalışır; giriş yalnız grup özelliklerinde istenir.
- **Davet bağlantısı:** `https://time.bumba.tr/davet/#KOD` (statik, noindex sayfa; uygulama kuruluysa evrensel
  bağlantıyla uygulamada açılır, değilse mağaza bağlantıları). Sitede `/.well-known/apple-app-site-association` ve
  `assetlinks.json`. Kod adresin `#` kısmında olduğu için sunucuya gitmez.
- **Anlık bildirim (APNs/FCM):** aşama 3'e kadar yok; grup verisi uygulama açılınca ve arka plan yenilemesinde
  gelir. Uyanma grupları için "Ayşe uyandı" bildirimi APNs anahtarı ister (sahipte).
- **Yönetim paneli (madde 10):** `hesap.time.bumba.tr/panel`, yalnız yönetici (bilgi@bumbagroup.com; hesap
  uygulamadan açılıp doğrulanınca yönetici olur, panele e-posta ve şifreyle girilir; httpOnly oturum çerezi). İstek sayısı, yanıt süresi, hata oranı, veritabanı boyutu, üye sayısı ve yeni kayıtlar, grup sayıları
  (toplu), sitenin Umami özeti (anahtar sunucuda), servis durumu, durum.bumba.tr bağlantısı; iki dil, iki tema,
  noindex. Ölçülemeyen satırda "bu ortamda ölçülemiyor" (ör. sitede arama sözcüğü tutulmuyor).

## Veri (en az)
- Hesap: e-posta, şifre özeti (scrypt; şifrenin kendisi tutulmaz), görünen ad (takma ad olabilir), arayüz dili,
  kayıt günü, son kullanım günü. Oturumlarda IP adresi ve cihaz/uygulama sürümü (güvenlik ve giriş denemesi sınırı
  için; oturum bitince silinir). Konum, reklam kimliği yok; Umami ve istatistik uygulamada yok.
- Halka: ad, kurucu, üyeler (görünen adlarıyla), zikir hedefi ve toplamlar, hatim cüz durumları. Kişinin zikir
  sayısı halkadaki payı kadar tutulur; günlük dökümü yok.
- Uyanma grubu: üyenin o sabahki uyanma saati (yerel, dakika), 30 gün tutulur, sonra silinir.
- Cami notu: not metni, caminin kimliği (OSM ya da Apple Haritalar) ve yuvarlatılmış konumu; yazarın görünen adı
  isteğe bağlı.
- **Silme:** hesabı silince her şey hemen silinir (gece yedeklerinde en geç 30 gün kalır, gizlilikte
  yazar). 7 gün içinde doğrulanmayan hesap silinir. 24 ay kullanılmayan hesaba silmeden 30 gün önce e-posta
  gider; o sürede giriş yapılmazsa silinir (`server/src/cleanup.mjs`; Coolify zamanlanmış görevi 6 saatte bir,
  `CRON_SECRET`'la korunan `POST /gorev/temizlik`).
- **Din verisi:** zikir/hatim halkasına katılmak KVKK'da özel nitelikli kişisel veri (din ve inanç) sayılabilir.
  Önerim: halkaya ilk katılışta ayrı ve açık bir onay ("Bu halkaya katılmanız inancınızla ilgili bilgi
  sayılabilir; …"), takma ad kullanılabilmesi, halka listelerinin herkese açık olmaması, sunucuda şifreli disk.
  Aydınlatma ve açık rıza metinlerini Claude yazar (sahibin kararı), yayından önce sahip bakar.

## Mağaza ve yasal
- **Apple:** uygulama içinde hesabı silme (5.1.1(v)); kullanıcı içeriği için süzgeç, şikâyet, engelleme ve
  iletişim (1.2): grup adı, görünen ad ve cami notu bunun içinde; şikâyetlere sahip bakar. Apple ile giriş zorunlu
  değil (yalnız kendi hesabımız var, 4.8). Gizlilik etiketleri değişir (e-posta, kullanıcı kimliği, diğer kullanıcı
  içeriği; kimlikle bağlantılı, izleme yok). Yaş derecelendirme soruları (kullanıcı içeriği) yeniden yanıtlanır,
  derece değişebilir. İnceleme için deneme hesabı App Store Connect › App Review Information › Sign-In Information'a
  girilir; e-posta ve şifre depoya yazılmaz (`APP_REVIEW_NOTES.md`'de yalnız "demo account in the sign-in fields").
- **Google Play:** hesabı silme için web adresi şart: sitede statik `/hesap-silme/` sayfası (indekslenir, Play'in istediği herkese açık adres) (uygulamadan
  nasıl silinir; uygulamaya erişemeyen hesabın e-postasından bilgi@bumbagroup.com'a yazar). Veri güvenliği formu
  güncellenir.
- **KVKK:** veri sorumlusu Bumba Teknoloji Ltd. Şti.; gizlilik sayfasına 19 dilde "Hesap" bölümü; e-posta
  gönderimi (Resend, ABD) ve gece yedekleri (Cloudflare R2, ABD) nedeniyle yurt dışına aktarım cümlesi hukukçuya
  gösterilir (aktarımın KVKK md. 9'daki dayanağı, ör. standart sözleşme, sahibin ve hukukçunun işi).
- **Moderasyon:** şikâyet edilen içerik panelde bir kuyruğa düşer; üç ayrı şikâyette içerik kendiliğinden gizlenir.
  Madde 10 panelde tek kullanıcının içeriğini göstermeyi yasaklar; şikâyet edilen içeriği (yazarın kimliği
  olmadan) görmek için aşama 4'te istisna talebi gerekir.

## İş sırası
1. **Hesap** (sunucu, Better Auth, e-posta + şifre, panel, hesap ekranları, sitedeki şifre ve doğrulama sayfaları,
   19 dil, aydınlatma, gizlilik, testler). Sunucunun ilk yayını standart gereği **ana altyapı oturumundan**, sahibin oradaki onayıyla.
2. **Ortak zikir ve hatim** (davet bağlantısı, evrensel bağlantılar, şikâyet/engelleme).
3. **Uyanma grupları** (APNs anahtarı gelirse anlık bildirim).
4. **Cami notları** (moderasyon kuyruğu, istisna talebi).

Her aşama ayrı PR; uygulama yayını (TestFlight, App Store 1.x) her seferinde sahibin onayıyla. Android, Play
hesabı açılana kadar yalnız kodda.

## Sahipte olanlar (aşama 1 için)
- Aşama 1'de yok (Apple ile giriş olmadığı için Apple Developer'da değişiklik gerekmez). Aşama 2'de davet
  bağlantıları için **Associated Domains**.
- Resend anahtarı ve rastgele gizliler: ana altyapı oturumu (standart "Ana altyapı istekleri").
- Aşama 3'te APNs anahtarı.

## Ana altyapı isteği (10 Kasım 2026'da ana altyapı oturumuna gönderildi; yanıt aşağıda)
- Yeni sunuculu uygulama: ad `saat-hesap`, depo `bugrabilim/datetimehour`, dal `main`, temel klasör `server/`,
  `server/Dockerfile`, port 8080, sağlık `/saglik`, izleme yolları `server/**`, adres `hesap.time.bumba.tr`
  (DNS + HTTPS).
- Merkezi PostgreSQL 18'de veritabanı ve rol `saat_hesap`, `DATABASE_URL`; gece R2 yedeği.
- Ortam: `NODE_ENV=production`, `DATABASE_URL`, `BETTER_AUTH_SECRET` ve `CRON_SECRET` (en az 32 karakter, ana
  oturum üretir),
  `RESEND_API_KEY` (ana oturum), `UMAMI_SHARE_ID` (sitenin Umami paylaşım kimliği; panel için, sunucuda kalır;
  yoksa panelde "bu ortamda ölçülemiyor"). Varsayılanı uygun olanlar: `PUBLIC_URL`, `SITE_URL`, `MAIL_FROM`,
  `ADMIN_EMAIL`, `UMAMI_URL`. Coolify'ın `SOURCE_COMMIT`'i panelde son yayın olarak görünür.
- Zamanlanmış görev (6 saatte bir, konteynerde): `wget -qO- --post-data= --header="Authorization: Bearer
  $CRON_SECRET" http://127.0.0.1:8080/gorev/temizlik`.
- Node derleme sürümü 22.23.4; durum.bumba.tr izlemesine ekleme (ilk yayından sonra).
- Site (`saat`): yalnız normal site yayını (hesap sayfaları, `/hesap-silme/`, CSP `form-action`; aşama 2'de
  `/davet/` ve `.well-known`). Site imajı `server/`'ı içermez (`.dockerignore`).

**Ana altyapı oturumunun yanıtı (10 Kasım 2026; sahip kurulumu onayladı, yayın yapılmadı):**
- Coolify uygulaması `saat-hesap` (proje `saat`): dal `main`, temel dizin `/server`, Dockerfile, port 8080, sağlık
  `GET /saglik`, izleme yolu `server/**`, https://hesap.time.bumba.tr (DNS ek kayıt istemedi, `*.bumba.tr`).
- **Otomatik yayın şimdilik kapalı:** PR #60 main'e girince sunucu kendiliğinden yayına çıkmaz. İlk yayını sahibin
  onayıyla ana altyapı oturumu yapar, sonra otomatik yayını açar; sonraki yayınlar bu oturumda (main'e birleştirme).
- Ortam: `NODE_ENV`, `DATABASE_URL`, `BETTER_AUTH_SECRET`, `CRON_SECRET`, `UMAMI_SHARE_ID` girildi.
  **`RESEND_API_KEY`'i sahip girecek; o girilmeden sunucu açılmaz** (ilk yayından önce sahibe hatırlatılır).
- Temizlik görevi (6 saatte bir) eklendi, ilk yayına kadar kapalı. Veritabanı `saat_hesap` (rol hazır) yedek
  uygulamasının yeniden başlatılmasını bekliyor; gece yedeği görevi (00:50 UTC) kapalı eklendi. durum.bumba.tr
  izlemesi ilk yayında.
- **Yedekler:** Cloudflare R2'de **30 gün** tutulur, sonra silinir; kova konumu **ENAM (ABD, Kuzey Amerika
  doğusu)**, AB yargı alanında değil. Sahibin kararı: yedekler ABD'de kalır, metinde yurt dışında (ABD,
  Cloudflare) tutulduğu yazılır. Cloudflare nesneleri kendi tarafında şifreler; dökümler ayrıca bizim
  parolamızla şifrelenmez. Gizlilik ("Saklama yeri ve aktarım", "Saklama süresi") ve `/hesap-silme/`
  ("Neler silinir?") metinleri 19 dilde buna göre yazıldı.
- **Bizden beklenen:** PR #60 birleşip uygulama ekranları hazır olunca, ilk yayın için sahibe ana altyapı
  oturumundan onay vermesini hatırlatmak.

## Sahibin yanıtları (10 Kasım 2026)
1. Sıra (hesap → ortak zikir ve hatim → uyanma grupları → cami notları): **uygun**.
2. **Normal üyelik: e-posta ve şifre.** Google ya da başka giriş eklenmeyecek. Madde 7 tam uygulanır, istisna
   talebi yok.
3. Aydınlatma ve açık rıza metinlerini **Claude yazar**. Sahibin sorusu: "genel Bumba metinlerinde yok mu?"
   Yanıt: bumbagroup.com'da yalnız ortak çerez politikası ve ortak e-posta listesinin aydınlatma metni var; standart
   madde 11'e göre kişisel veri toplayan her formun kendi aydınlatma metni olur (ortak metin yalnız liste için,
   madde 6). Üyelikte toplanan veri (şifre özeti, oturum IP'si, ileride halka üyeliği) ve amacı bu ürüne özgü;
   zikir/hatim halkası din verisi sayılabildiği için ayrıca açık rıza gerekir. Bu yüzden metin projeye özel.
4. Şikâyetlere **sahip bakar** (bilgi@bumbagroup.com ve panel).

## Durum
- **Aşama 1a, sunucu (10 Kasım 2026, yapıldı, yayında değil):** `server/` (ayrıntı `server/README.md`): Better
  Auth ile kayıt, doğrulama, giriş (taşıyıcı belirteç), dil, şifre değiştirme ve sıfırlama (sitedeki formdan),
  e-posta değiştirme (önce eski adrese onay), verilerimi indir (`/v1/verilerim`), hesabı silme (şifreyle), saklama
  süreleri (zamanlanmış görev ucu `POST /gorev/temizlik`, `CRON_SECRET`), yönetim paneli (tr/en, iki tema), sağlık
  ucu; 26 test gerçek PostgreSQL'le (`npm test`), CI işi `server-test`. Sunucunun ilk yayını ana altyapı
  oturumundan, sahibin onayıyla.
- **Aşama 1c, site (10 Kasım 2026, yapıldı, yayında değil):** şifre sıfırlama `/hesap/sifre/`, doğrulama sonucu
  `/hesap/dogrulandi/` (noindex, Umami yok, belirteç adresten silinir), hesap silme `/hesap-silme/`, gizlilikte
  "Uygulamalardaki hesap" aydınlatma bölümü, CSP `form-action`; 19 dil.
- **Aşama 1b, uygulamalar (10 Kasım 2026, yapıldı, yayında değil):** Ayarlar'ın en üstünde "Hesap" satırı (e-posta
  ya da "Giriş yapılmadı"), Tümü aramasında. Girişsiz: Giriş / Kayıt ol (görünen ad isteğe bağlı), şifremi unuttum,
  doğrulama e-postasını yeniden gönder, aydınlatma metni bağlantısı. Girişli: görünen ad, dil/renk/e-posta listesi
  bağlantıları (uygulamanın ayarları; hesap e-postaları uygulamanın dilinde, dil değişince sunucuya yazılır),
  e-postayı değiştir, şifreyi değiştir (diğer oturumlar kapanır), verilerimi indir (JSON, paylaşım penceresi),
  çıkış, hesabı sil (şifre + onay). Belirteç Android'de Keystore anahtarıyla AES-GCM şifreli ve yedeğe girmeyen
  `account` dosyasında, iOS'ta Anahtar Zinciri'nde "yalnız bu cihaz" (iCloud eşitlemesi ve yedekten başka cihaza
  geçmez). Kod: Android `Account.kt`, `AccountScreen.kt` (test `AccountTest`, `MoreScreensTest.account`), iOS
  `Account.swift`, `AccountView.swift` (CI `-openScreen account`); metinler `account.*` (19 dil); uygulama içi gizlilik
  notlarında hesap cümlesi; `APP_REVIEW_NOTES.md` ve `PLAY_CONSOLE.md` güncel.
- **Yayından önce (sahibin onayıyla):** sunucu canlıda ve site sayfaları (aydınlatma) canlıda olmalı (madde 11);
  App Store Connect'te Uygulama Gizliliği'ne "E-posta adresi", "Ad" ve "Kullanıcı kimliği" (hesap yönetimi ve
  uygulama işlevi, kimlikle bağlantılı, izleme yok) eklenir, App Review › Sign-In Information'a deneme hesabı
  girilir (depoya yazılmaz); Play'de veri güvenliği formu ve hesap silme adresi (`PLAY_CONSOLE.md` 4).
- **Sırada:** kurulum yapıldı (yukarıda, ana altyapı oturumunun yanıtı), yedek bilgisi gizlilik metnine yazıldı.
  Sahip `RESEND_API_KEY`'i girdi (10 Kasım 2026). Yurt dışı aktarım: sahibin kararıyla gizlilik metni nereye ve
  ne amaçla gittiğini yazar, standart sözleşme yolu izlenmez. İlk yayın sırası (standart "Yayın zamanı onayı"):
  PR #60 main'e (site sayfaları canlıya; bu oturum, sahibin onayıyla) → bu oturum ana altyapı oturumuna sunucunun
  hazır olduğunu yazar → sahip ana altyapı oturumunda sunucunun ilk yayınını onaylar, o oturum basar → hesap
  ekranlı uygulama sürümü. Sonra aşama 2 (ortak zikir ve hatim).

## Aşama 2 (sahip 15 Kasım 2026'da "başla" dedi)
- **2a, sunucu (15 Kasım 2026, yapıldı, yayında değil):** `server/src/circles.mjs`, uçlar `/v1/halkalar`, `/v1/halka`
  (kur), `/v1/halka/onizle`, `/v1/halka/katil`, `/v1/halka/<id>` ve `/zikir`, `/cuz`, `/ayril`, `/cikar`, `/duzenle`,
  `/sil`, `/bildir`, `/engelle`, `/v1/halka/riza/geri-al`; testler `server/test/circles.test.mjs`. Yayına hazır olana kadar
  kapalı (uçlar 404; ortam değişkeni `HALKALAR=acik` ile açılır, ana altyapı girer). Kurallar:
  - En çok 30 üye, kişi başına 20 halka; davet kodu 8 harf (karışan harf yok), kurucu yeniler.
  - Zikir halkası: hazır zikir türü (serbest metin yok), hedef 33–10.000.000, isteğe bağlı bitiş günü; her istekte
    1–10.000 eklenir; üyelerin payı görünür, sıralama yok.
  - Hatim halkası: 30 cüz; al, bırak, bitir; 30'u bitince hatim sayısı artar, yeni hatim başlar.
  - Görünen ad standarttaki kural (takma ad / ad / "Üye 10458"); halkaya özel ad yok.
  - Açık rıza (`circle_consent`, sürüm 2026-11-15) ilk kurma ya da katılmada, kayıt onayından ayrı; geri alınınca kişi
    bütün halkalardan çıkar.
  - Kullanıcı içeriği yalnız halka adı ve görünen ad: süzgeç (bağlantı, e-posta, telefon, kısa yasaklı sözcük
    listesi), Bildir (her bildirim e-postayla sahibe, bildirenin ve yazanın kimliği yazılmaz; üç ayrı kişiden sonra ad
    kendiliğinden gizlenir), Engelle, kurucu üyeyi çıkarır.
  - Ayrılan ya da silinen üyenin katkısı kalır ("Eski üye" / "Silinmiş üye"), bitmemiş cüzü serbest kalır; kurucu
    giderse halka en eski üyeye geçer; hesap silmede üye kalmadıysa 30 gün tutulur (temizlik görevi siler), ayrılmada
    hemen silinir. Yasaklanan üyede de aynı.
  - "Verilerimi indir"e halkalar ve onay kaydı eklendi.
- **2b, uygulamalar (15 Kasım 2026, yapıldı, yayında değil):** Vakitler › İbadet ve Tümü › İbadet'te "Halkalar"
  (giriş ister): liste, kur, kodla katıl, zikir (+33, +100), 30 cüz ızgarası, üyeler, Bildir/Engelle/Çıkar, onay
  ekranı, rızayı geri alma; metinler 19 dil (`circle.*`). Android `Circles.kt`, iOS `Circles.swift`; sunucuda kapalıyken
  "yakında" yazar. Android ekran görüntüleri `tr-halkalar`, `tr-halka-zikir`, `tr-halka-hatim`, `ar-halka-hatim`.
- **2c, davet bağlantısı (15 Kasım 2026, yapıldı, yayında değil):** `https://time.bumba.tr/davet/#KOD` (grup için
  `#g:KOD`): statik, noindex, 19 dil bir arada (`invite.js` tarayıcı diline göre gösterir), "Uygulamada aç" düğmesi
  `saattarih://davet?kod=KOD` (grup `&tur=grup`), App Store bağlantısı. Android `https://time.bumba.tr/davet/` ve
  `saattarih://davet` bağlantılarını açar (doğrulanmış App Links için `assetlinks.json` Play imzasıyla sonra); iOS
  `saattarih://davet`. Evrensel bağlantı (Associated Domains + `apple-app-site-association`) sonra, sahibin onayıyla.
- **2d, yedi ortak özellik (15 Kasım 2026, sahibin onayı "tüm önerilerin uygun"; yapıldı, yayında değil):**
  `docs/uyelik-ortak-ozellikler-2026-11.md`'deki yedi öneri. Sunucu `server/src/groups.mjs` (uçlar `/v1/gruplar`,
  `/v1/grup` kur, `/onizle`, `/katil`, `/v1/grup/<id>` ve `/yerim`, `/oy`, `/odak`, `/izledim`, `/alarm`,
  `/alarm-yanit`, `/ayril`, `/cikar`, `/duzenle`, `/sil`, `/bildir`, `/engelle`; `/v1/hava-bildirim`), testler
  `server/test/groups.test.mjs`; kapalıyken 404 (`GRUPLAR=acik` ile açılır). Türler: ortak geri sayım (hedef, yıllık,
  simge; "Geri sayımlarıma ekle"), ortak dünya saati (her üye şehrini, saat dilimini ve isteğe bağlı mesai saatini
  paylaşır), toplantı oylaması (en çok 12 aday, uygun/olabilir/uygun değil, en iyi saat, kurucu kapatır), odak odası
  (25/50 dk ortak oturum, katıl ve bitirdim; ses ya da sohbet yok), alarm önerisi (üye bir saat önerir, alan kişi
  onaylamadan telefonuna kurulmaz; kişi başına günde en çok 5; en çok 30 üye, kişi başına 20 grup), gözlem sayacı (gök olaylarında "izledim" işareti,
  sayılar). Anonim hava bildirimi (giriş ister ama başkalarına kimlik gösterilmez): konum 0,25° hücreye, 10 dakikada
  bir, günde en çok 20, 24 saatte silinir; Hava ekranında kart. Kullanıcı metni yalnız grup adı, şehir adı ve alarm
  etiketi (halkalardaki süzgeç); Bildir, Engelle (halkalarla ortak engel listesi), kurucu Çıkar. Din verisi olmadığı
  için ayrı rıza yok; hukuki sebep üyelik sözleşmesinin ifası. Uygulamalar Tümü › Gün ve plan › "Gruplar" (Android
  `Groups.kt`, iOS `Groups.swift`), metinler `group.*`, `wxr.*` (19 dil); Android ekran görüntüleri `tr-gruplar`,
  `tr-grup-*`, `en-grup-oylama`, `tr-grup-kur`, `tr-hava-bildirimi`. Gizlilik sayfasının "Üyelik" bölümünde halkalar
  ve gruplar (19 dil).
- **Moderasyon (16 Kasım 2026, sahibin isteği "ne gerekiyorsa yap"; Apple 1.2 ve Play UGC):** topluluk kuralları
  sayfası `hesap.time.bumba.tr/topluluk-kurallari` (19 dil, `account.json` `rules*`), kurma ve katılma ekranlarında
  "kurarak ya da katılarak kabul edersiniz" cümlesi ve bağlantı (Android `CommunityRules`, iOS `CommunityRules`); her
  bildirim e-postası yöneticiye imzalı bağlantı taşır (`server/src/moderation.mjs`, `/moderasyon?k=`, 30 gün): açmak
  bir şey yapmaz, "İçeriği gizle", "Gizle ve kişiyi topluluktan uzaklaştır" (bütün halka ve gruplardan çıkar, yenisini
  kuramaz ve katılamaz: `community_ban`, hata `uzaklastirildi`, metin `account.banned`; hesap çalışmaya devam eder),
  "Uzaklaştırmayı kaldır". Kurallarda söz: bildirimler mümkün olan en kısa sürede incelenir (26 Kasım 2026, patronun kararı: süre belirtilmez). Test `moderation.test.mjs`.
- **Yayından önce (sahibin onayıyla), sıra:** (1) moderasyonu taşıyan main birleştirmesi (sunucu yayını); (2) ana
  altyapı sunucuda `HALKALAR=acik` ve `GRUPLAR=acik` girer; (3) TestFlight'ta deneme; (4) 1.1 gönderiminde App Store
  Connect: **Yaş derecelendirmesi** › User-Generated Content **Yes**, Messaging and Chat **No** (sohbet yok), diğerleri
  aynı (sonuç derece App Store Connect'in hesabıdır); **Uygulama Gizliliği**'ne eklenecekler: Other User Content
  (App Functionality, kimlikle bağlantılı), Sensitive Info (dini inanç: zikir/hatim halkası; App Functionality,
  bağlantılı), Coarse Location (anonim hava bildirimi; App Functionality, bağlantılı: kayıt 24 saat hesapla tutulur),
  izleme yok; **App Review notu** 8. bölüm (`APP_REVIEW_NOTES.md`) ve Sign-In Information'da deneme hesabı; (5) Play:
  veri güvenliği ve içerik derecelendirmesi (`PLAY_CONSOLE.md` 4). **4 Aralık 2026:** (4)'ün API'yle yazılabilen kısmı yapıldı (`ios-review.yml` `uyelik-beyan`: 1.1
  taslağı, yaş beyanı, inceleme notu); deneme hesabı, Uygulama Gizliliği ve web'de yaş derecelendirmesini kaydetmek patronda.

### Açık rıza metni (sahip 15 Kasım 2026'da onayladı: "tüm önerilerin uygun")
"Zikir ve hatim halkasına katılmanız dini inancınızla ilgili bilgi (KVKK m. 6, özel nitelikli kişisel veri)
sayılabilir. Halkada şunlar tutulur: halkanın adı, üyeliğiniz, görünen adınız, eklediğiniz zikir sayısı ve
aldığınız/bitirdiğiniz cüzler. Bunları yalnız halkanın üyeleri görür; herkese açık değildir, satılmaz, reklam için
kullanılmaz. Halkadan ayrılınca katkı sayılarınız halkada adsız kalır. Bu onayı dilediğiniz zaman geri alabilirsiniz:
bütün halkalardan çıkarsınız. Hesabınızı silince üyelikleriniz silinir. Veri sorumlusu Bumba Teknoloji Ltd. Şti.;
ayrıntılar Gizlilik ve Üyelik Aydınlatma Metni'nde. Okudum, açıkça onaylıyorum."
