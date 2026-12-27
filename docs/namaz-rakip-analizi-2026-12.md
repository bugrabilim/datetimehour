# Namaz vakti uygulamaları: rakip analizi (27 Aralık 2026)

Bu rapor yalnız durumu gösterir: bizde ne var, rakiplerde ne var. Karar ya da öneri yoktur; neyin alınıp alınmayacağına patron karar verecek.

**Nasıl hazırlandı**
- Bizim özelliklerimiz depodaki koddan çıkarıldı (dal HEAD `c54a340`) ve `CLAUDE.md` ile karşılaştırıldı. Cihazda çalıştırılmadı. 27 Aralık değişikliklerinin iOS kısmı Mac'te derlenmedi.
- Rakipler dört grupta incelendi: dünya devleri, Türkiye, Arap dünyası ve Asya, yeni ve tasarımı öne çıkanlar. Kaynaklar mağaza sayfaları, uygulamaların siteleri, sürüm notları, yardım sayfaları, ekran görüntüleri ve kullanıcı yorumları. Hiçbir rakip uygulama cihazda denenmedi.
- Ana ekran bilgileri mağaza tanıtım görsellerinden okundu. Bunlar pazarlama görselidir; canlı uygulama farklı olabilir.
- Yorum örneklemleri küçüktür (iOS'ta çoğunlukla son 50 yorum, Play'de görünen ya da son 80–200 yorum). Övgü ve şikâyet sıralaması nitel bir okumadır.
- Ramazan'a özel bulgular `docs/ramazan-rakip-analizi-2026-12.md`'de. Burada tekrarlanmadı, yalnız kısaca anıldı.
- Fiyatlar aksi yazılmadıkça ABD App Store fiyatıdır; Türk uygulamalarında TR mağazası.

---

## 1. Kısa özet

1. **Ortak çekirdek herkeste aynı:** vakitler, ezan bildirimi, kıble pusulası, hicri tarih, widget ve bir tür namaz takibi. Bunların hepsi bizde de var. Fark çekirdekte değil, içerik ve ses tarafında.
2. **Rakiplerin büyük kısmı reklamlı ve abonelikli.** İncelenen 30'dan fazla uygulamanın yalnız birkaçı reklamsız ve ücretsiz (Mawaqit, e-Diyanet, Al-Adhan, Vakit, NU Online, Salatuk'un Android sürümü). Bütün gruplarda bir numaralı şikâyet reklam: vakti örten tam ekran reklamlar ve dini uygulamaya uymayan reklam içeriği.
3. **Rakipler temel şeyleri ücrete bağlıyor:** vakit widget'ı (Muslim Pro), kilit ekranı widget'ı ve Apple Watch (Ezan Vakti Namaz Vakitleri Pro, Pillars), iPhone'da tam ezan (Pillars), çevrimdışı Kur'an (Muslim Pro), cami haritası. Bunların hepsi bizde ücretsiz, hesapsız ve takipsiz.
4. **Bizim en belirgin eksiğimiz Kur'an ve ses tarafı:** sesli tilavet, tefsir, Latin okunuş, tecvit renkleri ve uygulama içinde Türkçe meal yok. Tablodaki 10 rakibin 9'unda sesli Kur'an var. Ezan sesinde bizde iki kısa kayıt var; rakiplerin çoğunda müezzin kitaplığı ve tam ezan var.
5. **Rakiplerde sık görülüp bizde olmayan diğer şeyler:** vakitte telefonu sessize alma (bizde Android'den kaldırıldı), kamet hatırlatması, cami cemaat vakitleri, seri ve rozet (bizde bilerek yok), geniş hadis kitaplığı, hac/umre rehberi, video ve radyo, sosyal akış, yapay zekâ sohbeti, artırılmış gerçeklik kıblesi.
6. **Bizde olup rakiplerde az görülenler:** Rashdul Qiblat, hilal görünürlüğü, ezani saat, Türkiye Takvimi ek vakitleri, bayram namazı saati, üç hicri takvim seçeneği (Diyanet, Kemenag, Ümmü'l-Kura), Mekke ve Medine canlı yayını birlikte, Watch + Wear OS + Mac + Apple TV + Vision Pro + Android TV'nin hepsi, ekran görüntüsü uyarısı, takibin yalnız cihazda tutulması.
7. **Ana ekranlarda ortak düzen:** büyük geri sayım, sıradaki vakit, miladi ve hicri tarih, altı vakit listesi. Rakiplerin çoğu bunun altına günün ayeti/hadisi kartı, simge ızgarası ve görev listesi koyuyor. Bizim ana ekranımızda içerik kartı yok; yerine Kâbe ve tavaf animasyonu var.
8. **Tasarımı ve sadeliği övülenler** (Pillars, Salatuk, Al-Adhan, Vakit) az sekmeli (3–5) ve sakin; **kapsamı övülenler** (Muslim Pro, e-Diyanet, Muslim & Quran) ise "ağır, karışık, şişkin" diye de eleştiriliyor. Aynı uygulama hem "her şey var" hem "çok yoruyor" yorumu alabiliyor.

---

## 2. İncelenen uygulamalar

İşaretler: **R** reklam var, **A** abonelik ya da uygulama içi satın alma var, **İz** App Store gizlilik etiketinde "izleme" beyanı var.

### Dünya devleri

| Uygulama | Bölge | İndirme, puan | Ücret modeli |
|---|---|---|---|
| Muslim Pro (Bitsmedia) | Küresel, Singapur | Play 100 Mn+, 4,2; App Store 4,7 (603 B); şirket 190 Mn+ diyor | R, A (12,99 $/ay, 34,99 $/yıl), İz |
| Athan (IslamicFinder) | Küresel | Play 10 Mn+, 4,9; App Store 4,8 (52 B) | R, A (2,99 $/ay, 17,99 $/yıl), İz |
| Pillars | İngiltere, küresel | Play 500 B+, 4,6; App Store 4,8 (5,8 B); şirket 1,6–1,8 Mn kullanıcı | Reklamsız; A (11,99 $/ay, 49,99–59,99 $/yıl); Android sürümü ücretsiz |
| Athan Pro (Quanticapps) | Küresel | Play 1 Mn+, 4,5; App Store 4,6 (83 B) | R, çok katmanlı A (3,99 $/hafta'dan 99,99 $'a), İz |
| Muslim & Quran (iqmpa) | Küresel | Play 100 B+, 4,2; App Store 4,7 (1,7 B), 930 MB | R (Android), A (89,99 $ ömür boyu dahil) |

### Türkiye

| Uygulama | İndirme, puan | Ücret modeli |
|---|---|---|
| e-Diyanet (resmî) | Play 1 Mn+, 4,3; App Store TR 3,5 (2.889); TRT: 882 B indirme (30.1.2026) | Ücretsiz, reklam ibaresi yok |
| Ezan Vakti Pro (Deen Studios) | Play 10 Mn+, 4,6; App Store TR 4,7 (491 B) | R, A (99,99 ₺/ay, 799,99–999,99 ₺/yıl), İz |
| Ezan Vakti Namaz Vakitleri Pro (M. Tanrıverdi) | App Store TR 4,7 (14,6 B) | R, destekçi paketi (49,99 ₺/hafta – 1.299,99 ₺ tek sefer), İz |
| Namaz Vakti: Ezan Ramazan Pro (Mobilegion) | App Store TR 4,6 (7,9 B) | R, A (59,99 ₺/hafta – 499,99 ₺ ömür boyu), İz |
| Namaz Vakti – Ezan Saati, Dua (CODEIDA) | App Store TR 4,7 (6,1 B) | R, A (39,99 ₺/ay, 299,99 ₺/yıl), İz |
| Namaz Vakitleri: Alarm & Kıble (NVAPPS) | Play 5 Mn+, 4,4; App Store TR 4,6 (20,5 B) | R, A (birden çok fiyat), İz |
| Muslim App (eski Muslim Assistant) | Play 10 Mn+, 4,5–4,7; App Store ABD 4,7 (92 B) | R, A, İz |
| İmsakiye 2027 (A. S. Durak) | App Store TR 4,7 (10,8 B) | Ücretsiz; reklam durumu doğrulanamadı |

Kısa bakılanlar: Fazilet Takvimi, Semerkand, Ezan360, 3ondokuz, Sebat, Mihrab, Amel, İslam Vakti, Ramazan İmsakiyesi (Erbasaran).

### Arap dünyası ve Asya

| Uygulama | Bölge | İndirme, puan | Ücret modeli |
|---|---|---|---|
| Prayer Now (App Rocks) | Mısır, Arap dünyası | Play 10 Mn+, 4,7 (1,51 Mn) | R, A, İz |
| Salatuk (Masarat) | Arap dünyası | Play 50 Mn+, 4,67 (1,87 Mn) | Play'de reklamsız ve ücretsiz; iOS ücretli (2,99 $) |
| MAWAQIT | Fransa, Avrupa ve Arap camileri | Play 5 Mn+, 4,7; App Store FR 4,8 (242 B) | Ücretsiz, reklamsız, bağışla, açık kaynak |
| umma | Endonezya | Play 10 Mn+, 4,6 | R, A |
| Ramadan Times (Pakdata) | Pakistan | Play 100 B+, 3,7 | R, A |
| Muslim Bangla (TopOfStack) | Bangladeş | Play 5 Mn+, 4,9; App Store BD 4,9 | R, reklam kaldırma ücretli |
| Muslims Day (Kahf) | Bangladeş | Play 5 Mn+, 4,8 | Reklam ve satın alma ibaresi var; fiyat doğrulanamadı |
| NU Online Super App | Endonezya | Play 1 Mn+, 4,9 | Reklamsız; bağış kanalı |
| Waktu Solat Malaysia & Azan (waktusolat.ai) | Malezya | Play 100 B+; iOS 4,9 (605) | Temel ücretsiz, premium (RM1,99–299); reklam durumu çelişkili |
| Waktu Solat Malaysia – JAKIM (AMG Studio) | Malezya | Play 1 Mn+, 4,7 | R |

Kısa bakılanlar: TheNoor, MySolat, Al Quran Indonesia (50 Mn+, 4,85).

### Yeni ve tasarımı öne çıkanlar

| Uygulama | Bölge | İndirme, puan | Ücret modeli |
|---|---|---|---|
| Vakit (Hakan Çelik) | Türkiye, küresel | App Store TR 4,8 (958); Play 5 B+, 4,9 | Reklamsız, ücretsiz; isteğe bağlı destek |
| Al-Adhan (A. Elmallah) | ABD | App Store ABD 4,6 (28) | Tamamen ücretsiz, veri toplamıyor |
| Athany | Yalnız Apple | App Store 5,0 (5 puan) | Ücretsiz |
| Vaktim (Emre Bozkurt) | Yalnız Apple | App Store TR 5,0 (7 puan) | Ücretsiz, isteğe bağlı destek |
| DhikrWall | Yalnız Apple | Puan yok | Freemium (0,99 $/ay) |
| Ayet Widget / "Athan" (Cebindeki Pazar) | Türkiye | App Store TR 4,5 (728) | Abonelik; reklamsız olduğunu söylüyor |

Yeni bir tür: namaz işaretlenene kadar seçili uygulamaları kilitleyen uygulamalar (Niyyah, FivePrayer, Awwal, PrayLock, SalahMode; Pillars'ta "PrayFirst" adıyla ücretli). Hallow'un Müslümanlara yönelik sürümü bulunamadı (Hallow Hristiyan uygulaması).

---

## 3. Büyük özellik karşılaştırması

**Sütunlar:** MP Muslim Pro · ATH Athan (IslamicFinder) · PIL Pillars · APR Athan Pro (Quanticapps) · DİB e-Diyanet · EVP Ezan Vakti Pro · MAW Mawaqit · PN Prayer Now · MA Muslim App · VAK Vakit (Hakan Çelik).

**İşaretler:** "var" · "yok" (kaynak açıkça yok diyor, ya da uygulamanın yapısı gereği yok) · "ücretli" (yalnız ücretli sürümde) · "?" (incelenen kaynaklarda görülmedi ya da doğrulanamadı; "yok" demek değildir).

### 3.1 Vakitler ve hesap

| Özellik | Bizde (nerede) | MP | ATH | PIL | APR | DİB | EVP | MAW | PN | MA | VAK | Not |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Telefonda hesap, internetsiz | var (Vakitler) | ? | ? | var | ? | ? | ? | yok | var | var | ? | MAW camiden gelen çizelgeyi kullanır, hesap yapmaz |
| Hesap yöntemi seçimi | var, 15 yöntem (Daha fazla › Hesap yöntemi) | var | ? | var, 23 | var | ? | var | yok | var | var | var, 23 (Android 12) | DİB yalnız Diyanet vakitleri anlatıyor |
| Bölgeye göre otomatik yöntem | var | var | var | var | ? | yok | ? | yok | var | ? | var | |
| Hanefî ikindi | var | var | ? | var (ikisi birden de) | ? | ? | ? | yok | var | var | var | |
| Vakit başına dakika düzeltmesi | var, ±30 | var | ? | var | ? | ? | ? | yok | ? | ? | ? | |
| Yüksek enlem kuralı | var | var | ? | var | ? | ? | ? | yok | ? | var | var | |
| İlçe düzeyinde Türkiye | var, 973 ilçe | ? | ? | ? | ? | var | var | yok | ? | ? | ? | |
| Kayıtlı yerler, hızlı geçiş | var | ? | ? | ? | ? | ? | var (birden çok şehir) | var (favori cami) | ? | ? | ? | |
| Kerahat vakitleri | var (Ayrıntılar) | ? | ? | ? | ? | ? | ? | yok | ? | ? | var | Türkiye'de Tanrıverdi ve NVAPPS'te kerahat uyarısı da var |
| İşrak, duha, teheccüd gibi ek vakitler | var (Ayrıntılar; bir kısmı yalnız Diyanet'te) | ? | var (kıyam) | var (teheccüd, duha) | ? | ? | ? | yok | ? | ? | var (nafile vakitleri) | |
| Kıble saati | var | ? | ? | ? | ? | ? | ? | ? | ? | ? | var | |
| Aylık çizelge | var | ? | ? | ? | var | var | ? | var (PDF) | ? | var | var | |
| Bayram namazı saati | var (yalnız Diyanet, arefe ve bayram) | ? | ? | ? | ? | ? | ? | var (camilerin) | ? | ? | ? | CODEIDA'da bayram namazı kartı da var |
| Ezani saat | var (yalnız Diyanet) | ? | ? | ? | ? | ? | ? | yok | ? | ? | ? | |
| Cami cemaat (kamet, Cuma) saatleri | yok | ? | ? | var (iPhone, beta) | ? | ? | ? | var | ? | ? | ? | |

### 3.2 Bildirim ve ezan

| Özellik | Bizde (nerede) | MP | ATH | PIL | APR | DİB | EVP | MAW | PN | MA | VAK | Not |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Ezan bildirimi | var (Vakitler › Bildirimler) | var | var | var | var | var | var | var | var | var | var | |
| Vakit başına ayrı ses ve ayar | var | ? | var | var | var | ? | var | var | ? | var | var | |
| Müezzin kitaplığı (çok ses) | yok, 2 kayıt | kısmen ücretli | ücretli (ses paketi) | yok (tek ses) | var | ? | var | var | var | var | var, 14 ses | |
| Tam ezan | yok (Android ~18 sn, iPhone en çok 30 sn) | var (Android) | ? | ücretli (iPhone) | var | ? | ? | ? | ? | ? | var (iOS 26 alarm) | Muslim & Quran iOS'ta kilit ekranında tam ezan diyor |
| Vakitten önce hatırlatma | var (5–45 dk) | ? | ? | var | ? | var (yorumda) | var | var | ? | var | var | |
| "5 dk sonra hatırlat" | var | ? | ? | ? | ? | ? | ? | ? | ? | ? | ? | |
| Vakitte telefonu sessize alma | yok (Android'den kaldırıldı) | ? | ? | ? | var | yok (iOS, yorumda isteniyor) | var | ? | var | ? | ? | Salatuk Android'de ve Muslim Bangla'da da var |
| Kamet hatırlatması | yok | ? | ? | ? | ? | ? | ? | var | var | ? | ? | Salatuk'ta da var |
| Fecr için gerçek alarm | yok (vakitte alarm kaldırıldı; Ramazan'da sahur alarmı var) | var | ? | ücretli | ? | ? | ? | ? | var | ? | var | |
| Cuma hatırlatması | var | ? | ? | ? | ? | ? | var | ? | var (Kehf) | var | ? | |
| Sünnet oruç hatırlatması | var (varsayılan kapalı) | ? | ? | ? | ? | ? | var | ? | var | ? | ? | |
| Teheccüd hatırlatması | var (Ramazan'ın son on gecesinde seher alarmı) | ? | ? | ? | ? | ? | var | ? | var | ? | ? | |
| Bildirimleri duraklatma | yok (kaldırıldı) | ? | ? | ? | ? | ? | ? | ? | ? | ? | var | Tanrıverdi'de de var |
| Bildirimde kalan süre ve kıble oku | var (yalnız iPhone) | ? | ? | ? | ? | ? | ? | ? | ? | ? | ? | |

### 3.3 Kıble ve camiler

| Özellik | Bizde (nerede) | MP | ATH | PIL | APR | DİB | EVP | MAW | PN | MA | VAK | Not |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Kıble pusulası | var (Daha fazla › Kıble) | var | var | var | var | var | var | var | var | var | var | |
| Haritada Kâbe'ye çizgi | var | var | ? | ? | var | ? | var | ? | ? | var | var | |
| Artırılmış gerçeklik (kamera) kıblesi | yok (kaldırıldı) | ? | ? | ? | var | ? | ? | ? | ? | ? | ? | CODEIDA ve NU Online'da kamera görünümü var |
| Rashdul Qiblat | var | ? | ? | ? | ? | ? | ? | ? | ? | ? | ? | |
| Yakındaki camiler | var (iPhone harita, Android liste) | var | ? | ? | var | var | var | var | var | var | var | Tanrıverdi'de ücretli |
| Cami bilgileri, duyuru, etkinlik | yok | ? | ? | ? | ? | var (özellikler) | ? | var | ? | ? | ? | |
| Favori cami ve kişisel not | var (not yalnız telefonda) | ? | ? | ? | ? | ? | ? | var (favori) | ? | ? | ? | |
| Helal restoran bulucu | yok | var | ? | ? | var | ? | ? | ? | ? | ? | ? | Muslim & Quran ve umma'da da var |

### 3.4 Kur'an

| Özellik | Bizde (nerede) | MP | ATH | PIL | APR | DİB | EVP | MAW | PN | MA | VAK | Not |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Arapça metin | var | var | var | yok | var | var | var | var | var | var | var | Pillars'ta Kur'an yok (şirketin kendi blogu) |
| Uygulama içinde meal | var, yalnız İngilizce; öbür dillerde dış bağlantı | var | var, 45+ dil | yok | var | var | var | ? | var | var | var, 72 meal | |
| Sesli tilavet (kâri) | yok | var | var | yok | var | var | var | var | var | var | var, 9 kâri | |
| Tefsir | yok | ? | ? | yok | ? | var | ? | ? | var | var | var, 51 | |
| Latin okunuş | yok | var | var | yok | ? | ? | ? | ? | ? | var | ? | |
| Tecvit renkleri | yok | var | ? | yok | ? | ? | var | ? | ? | ? | ? | |
| Kelime kelime anlam | yok | ? | ? | yok | ? | ? | ? | ? | ? | ? | var | Muslim & Quran ve Muslim Bangla'da da var |
| Yer imi, kaldığım yer | var | ? | var | yok | var | var | ? | ? | var | ? | ? | |
| Hatim takibi ya da planı | var | var | ? | yok | ? | var | var (online hatim) | ? | var | var | var | |
| Günlük okuma hedefi | var | var | var | yok | ? | ? | ? | ? | ? | ? | var (halka hedefler) | |
| Çevrimdışı Kur'an | var (metin) | ücretli | ? | yok | var | ? | ? | var (ses indirme) | var (indirme) | var | var | |
| Elifba dersleri | yok | ücretli (etkileşimli dersler) | ? | yok | ? | var | ? | ? | ? | ? | var | |
| Tilavet tanıma, ezber denetimi | yok | var (ezber araçları) | ? | yok | ? | var (hafızlık) | ? | ? | ? | ? | var | |
| Kur'an radyosu | yok | ? | ? | yok | ? | var | var | ? | ? | ? | ? | |

### 3.5 Dua, zikir, esma, hadis, rehber

| Özellik | Bizde (nerede) | MP | ATH | PIL | APR | DİB | EVP | MAW | PN | MA | VAK | Not |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Dualar | var, 22 dua (Okumalar) | var (Hisnul Muslim) | var | ? | var | var | var | var | var | var | var | |
| Sesli dua | var (telefonun konuşma sesiyle) | ? | var (kayıt) | ? | ? | ? | ? | ? | var | var | ? | Rakiplerdeki ses insan kaydı, bizdeki yapay ses |
| Zikirmatik | var | var | var | var (saatte, ücretli) | var | var | var | ? | var | var | var | |
| Esmaü'l-Hüsna | var, 99 isim | var | var | ? | var | ? | var (sesli) | ? | var | var (sesli) | var | |
| Hadis | var, 15 hadis | ? | ? | ? | var (günün hadisi) | var (koleksiyonlar) | var (günün hadisi) | ? | ? | var (günlük) | var, 36.390 | Muslim & Quran'da 13 hadis kitabı |
| Namaz rehberi | var (çizimli) | ücretli (dersler) | ? | ? | ? | var (ilmihal) | ? | ? | ? | ? | var (resimli) | |
| Zekât hesabı | var | ? (bağış bölümü) | var | yok | var | ? | var | ? | ? | ? | var | |
| Hac ve umre rehberi | yok | var (rezervasyon) | var | ? | var (dualar) | var | ? | ? | ? | ? | ? | |
| Fetva, âlime soru | yok | ? | ? | ? | ? | var | ? | ? | ? | ? | ? | Muslim Bangla'da müftüyle sesli arama |

### 3.6 Takip

| Özellik | Bizde (nerede) | MP | ATH | PIL | APR | DİB | EVP | MAW | PN | MA | VAK | Not |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Günlük namaz işareti | var (ana listeden de; yeni kurulumda kapalı) | var | var | var | var | ? | var | ? | var | var | var | |
| İstatistik ve ısı haritası | var | ? | ? | var | ? | ? | ? | ? | ? | ? | var | |
| Seri | yok (bilerek) | var | var | var | ? | ? | ? | ? | ? | ? | var | |
| Rozet, puan, ödül | yok (bilerek) | var | var | var | var (puan) | ? | ? | ? | ? | ? | ? | |
| Kaza sayacı | var | ? | ? | var (oruç) | ? | var (yorumda) | var | ? | ? | ? | var | |
| Ömür boyu kaza hesabı | var | ? | ? | ? | ? | ? | ? | ? | ? | ? | var | |
| Hayız/nifas duraklatması | var | ? | var | var | ? | ? | ? | ? | ? | ? | var | EVP'de "Bayan Özel" bölümü var |
| Oruç takibi | var (Ramazan) | var | var | var | ? | ? | ? | ? | var | ? | var | |
| Günlük ibadet hedefleri | yok | var (görevler) | var | ? | ? | ? | var (Amel Defteri) | ? | ? | ? | var | |
| Takip verisi yalnız cihazda | var (iPhone'da iCloud) | ? | ? | ? | ? | ? | ? | yok (takip yok) | ? | ? | ? (iCloud) | |

### 3.7 Ramazan ve takvim (ayrıntı Ramazan raporunda)

| Özellik | Bizde (nerede) | MP | ATH | PIL | APR | DİB | EVP | MAW | PN | MA | VAK | Not |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| İmsakiye | var (görsel, paylaşım) | var | ? | ? | var | var | var | var | var | var | var | |
| İftar/sahur sayacı | var | var | var | var | ? | var | ? | var | ? | var | ? | |
| Hicri takvim | var (Takvim sekmesi) | var | var | var (tarih) | var | var | var | var | var | var | var | |
| Hicri takvim seçimi ve ±1 gün | var (Diyanet, Kemenag, Ümmü'l-Kura) | ? | yok (Ümmü'l-Kura) | ? | ? | ? | ? | ? | ? | ? | ? | Salatuk'ta hicri düzeltme var |
| Dini günler ve kalan süre | var | var | var | ? | var | var | var | ? | ? | var | var | |
| Hicri çevirici | yok (uygulamadan kaldırıldı; sitede var) | ? | var | ? | ? | ? | var | ? | ? | ? | ? | |
| Tebrik kartları | var | var | ? | ? | var | ? | var | ? | var | ? | ? | |

### 3.8 Widget, kilit ekranı, saat, diğer cihazlar

| Özellik | Bizde (nerede) | MP | ATH | PIL | APR | DİB | EVP | MAW | PN | MA | VAK | Not |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Ana ekran vakit widget'ı | var, ücretsiz | ücretli | var | var (çelişkili) | var (ücretli olabilir) | var | var | var | var | var | var, 26 widget | |
| Kilit ekranında sıradaki vakit | var (Live Activity, Android kalıcı bildirim) | ücretli | ? | var | var | ? | ? | var | var | var | var | Tanrıverdi'de ücretli |
| Live Activity / Dynamic Island | var (iPhone) | ? | ? | var | var | ? | ? | var | var | var | var | |
| Apple Watch | var | var | yok | ücretli | var | yok ya da bozuk (şikâyet) | var | var | ? | var | var | |
| Wear OS | var | ? | ? | ? | var | var | var | var | var (yeni) | var | ? | |
| Mac, Apple TV, Vision Pro, Android TV | var (hepsi) | var (Apple TV) | ? | ? | var (Mac, TV, Vision) | ? | ? | var (Android TV) | ? | ? | var (Mac) | |
| Android Auto / CarPlay | yok | ? | ? | ? | ? | var (yorumda) | ? | var | ? | ? | ? | |
| Siri ya da Denetim Merkezi | var (iPhone) | ? | ? | ? | ? | ? | ? | ? | ? | ? | var | |

### 3.9 Topluluk, medya, diğer

| Özellik | Bizde (nerede) | MP | ATH | PIL | APR | DİB | EVP | MAW | PN | MA | VAK | Not |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Ortak zikir ya da hatim | var (Halkalar, üyelikle) | ? | ? | ? | ? | ? | var | ? | var | ? | ? | CODEIDA'da "Zikir Kardeşliği" |
| Dua isteği duvarı | yok | var | ? | ? | ? | ? | var | ? | var | var | ? | |
| Sosyal akış, mesajlaşma | yok | var | var (kısa video akışı) | ? | ? | ? | ? | yok (cami duyurusu var) | ? | ? | ? | |
| Yapay zekâ sohbeti | yok | var | ? | ? | ? | ? | ? | ? | ? | var | yok (yalnız cihaz içi ses tanıma) | |
| Video, TV, radyo | yok | var (Qalbox) | var | ? | var (TV kanalları) | var (radyo, video) | var (Kur'an radyosu) | var (cami canlı yayını) | ? | ? | ? | |
| Mekke/Medine canlı yayını | var (ikisi) | ? | ? | ? | ? | ? | var (Kâbe) | ? | ? | ? | ? | Muslim & Quran, Mobilegion, umma, Muslim Bangla'da da var |
| Cuma hutbesi | var (Diyanet'e bağlantı) | ? | ? | ? | ? | ? | ? | ? | ? | ? | var | Tanrıverdi'de de var |
| Hava durumu | var (ayrı sekme) | ? | ? | ? | ? | ? | var | var | ? | ? | ? | |
| İslami duvar kâğıdı, tema | yok (yalnız uygulama rengi) | ücretli (tema) | var (2 tema ücretsiz) | ücretli (tema) | var | ? | var | ? | var | var (fotoğraflı tema) | ? | |
| Reklam | yok | var | var | yok | var | yok | var | yok | var | var | yok | |
| Hesap gerekmeden kullanım | var | ? | ? | var | ? | ? | ? | var | ? | ? | var | |
| İzleme beyanı (App Store) | yok | var | var | yok | var | ? | var | yok | var | var | yok (kimliğe bağlı veri listeli) | |
| Dil sayısı | 22 | 22 | 9 | 9 | 13 | 3–6 | 18 | 19 | ? | ? | 25 | |

**Tablo notları**
- Bizdeki platform farkı: Android'de uygulama içi cami haritası yok, yalnız liste ve "Haritada aç" var.
- `docs/platform-farklari.md` vakitte sessize almanın Android'de durduğunu söylüyor; kod bunu artık yapmıyor (`PrayerSilent.sync` yalnız eski seçimi siliyor). Belge eski.
- `CLAUDE.md`'nin mağaza notlarında "14 yöntem" yazıyor; kodda 15 yöntem var (Kemenag eklenmiş).

---

## 4. Rakiplerde olup bizde olmayanlar

"Kaç rakipte" sayısı bölüm 3'teki 10 rakip içindir; tablo dışındaki uygulamalar ayrıca yazıldı.

**Kur'an ve ses**

| Özellik | Kaç rakipte | Ücretli mi | Yorumlarda | Kaynak |
|---|---|---|---|---|
| Sesli Kur'an tilaveti | 9/10 (Pillars hariç); ayrıca Muslim & Quran, CODEIDA, Mobilegion, umma, Muslim Bangla | Muslim Pro'da çevrimdışı ses ücretli; Ayet Widget'ta ücretli | Övgü: CODEIDA'da "Kur'an/Yasin dinleme", NVAPPS'te "sure dinleme", e-Diyanet'te radyo ve dinleme. Şikâyet: Athan'da tilavet ortasında reklam | e-Diyanet ve NVAPPS iOS yorumları; Athan Play yorumları |
| Müezzin kitaplığı | 8/10 | Muslim Pro ve Athan'da kısmen ücretli | Prayer Now'da "güzel seslerle ezan" övülüyor; NVAPPS'te kendi sesini seçememe şikâyeti | Prayer Now ve NVAPPS Play yorumları |
| Tam ezan | 4/10 kesin (MP Android, PIL ücretli, APR, VAK); ayrıca Muslim & Quran, Athany | Pillars'ta iPhone'da ücretli | Pillars'ta "ezan sesli çalmıyor", Vakit'te "ezan yarıda kesiliyor", Athan Pro'da "ezan yarıda kesiliyor" | Pillars App Store, Vakit Play, justuseapp (zayıf kaynak) |
| Tefsir | 4/10 (DİB, PN, MA, VAK); ayrıca Muslim & Quran (60+), Muslim Bangla, NU Online | Hayır | Muslim Bangla'da Takî Usmanî tefsiri en çok övülen şey; Muslim & Quran'da kapsam övülüyor | Muslim Bangla ve Muslim & Quran yorumları |
| Latin okunuş | 3/10 (MP, ATH, MA); ayrıca umma, NU Online, CODEIDA, Muslim & Quran | Hayır | Athan'da "her duanın ve ayetin sesi, okunuşu" övülüyor; Muslims Day'de "Bengalce okunuş yok" şikâyeti | Athan App Store, Muslims Day Play |
| Tecvit renkleri | 2/10 (MP, EVP); ayrıca umma, NU Online, Muslim Bangla, Ayet Widget, Al Quran Indonesia | Hayır | Ayrı bir yorum bulunamadı | Mağaza açıklamaları |
| Kelime kelime anlam | 1/10 (VAK); ayrıca Muslim & Quran, Muslim Bangla, Muslims Day | Hayır | Muslim & Quran'da "kelime gramerine kadar" övülüyor | Muslim & Quran yorumları |
| Elifba dersleri | 2/10 (DİB, VAK); ayrıca CODEIDA, Ayet Widget; MP'de ücretli dersler | MP'de ücretli | Ayrı bir yorum bulunamadı | Mağaza açıklamaları |
| Tilavet tanıma, ezber denetimi | 1/10 (VAK; MP'de ezber araçları); ayrıca Ayet Widget | Ayet Widget'ta ezber ücretli | Ayrı bir yorum bulunamadı | Vakit 2.8 sürüm notu |
| Kur'an radyosu, radyo | 2/10 (DİB, EVP); ayrıca Semerkand | Hayır | e-Diyanet'te radyo övülüyor | e-Diyanet Play yorumu (19 Aralık) |

**Bildirim ve namaz düzeni**

| Özellik | Kaç rakipte | Ücretli mi | Yorumlarda | Kaynak |
|---|---|---|---|---|
| Vakitte telefonu sessize alma | 3/10 (APR, EVP, PN); ayrıca Salatuk (Android), Muslim Bangla | Hayır | Muslim Bangla'da en çok övülen üç şeyden biri; e-Diyanet'te iOS kullanıcısı istiyor; Salatuk'ta "sessize geçiş tutmuyor" şikâyeti | Muslim Bangla Play, e-Diyanet iOS, Salatuk Play |
| Kamet hatırlatması | 2/10 (MAW, PN); ayrıca Salatuk | Hayır | Prayer Now'da övülüyor | Prayer Now Play |
| Fecr için gerçek alarm | 4/10 (MP, PIL ücretli, PN, VAK) | Pillars'ta ücretli | Ayrı bir yorum bulunamadı | Muslim Pro 17.6 sürüm notu, Pillars sitesi |
| Bildirimleri duraklatma | 1/10 (VAK); ayrıca Tanrıverdi | Hayır | Ayrı bir yorum bulunamadı | Mağaza açıklamaları |
| "Namazdayım": aramayı reddetme, otomatik SMS | 1/10 (EVP) | Hayır | Ayrı bir yorum bulunamadı | Ezan Vakti Pro Play |
| Telefonu ters çevirince ezanı susturma | 1/10 (PN) | Hayır | Ayrı bir yorum bulunamadı | Prayer Now Play |
| Kılana dek hatırlatma, "Kıldın mı?" düğmesi | 0/10; Al-Adhan | Hayır | Al-Adhan'da övülüyor (3 yorumluk örneklem) | Al-Adhan App Store |
| Seferîlik modu (kasr/cem) | 0/10; Al-Adhan | Hayır | Al-Adhan'da övülüyor | Al-Adhan App Store |
| Namaz kilidi (namaz işaretlenene kadar uygulamaları kapatma) | 1/10 (PIL, ücretli); ayrıca Niyyah, FivePrayer, Awwal, PrayLock, SalahMode | Pillars'ta ücretli | Pillars'ta "düzenli namaza yardım" övgüsünde anılıyor | Pillars App Store yorumları |

**Kıble, cami, takip**

| Özellik | Kaç rakipte | Ücretli mi | Yorumlarda | Kaynak |
|---|---|---|---|---|
| Cami cemaat (kamet, Cuma) saatleri | 2/10 (MAW, PIL beta) | Hayır | Mawaqit'te en çok övülen şey; şikâyet: yanlış ya da güncellenmemiş cami vakitleri | Mawaqit Play yorumları |
| Cami bilgileri, duyuru, bağış | 2/10 (MAW, DİB) | Hayır | Mawaqit'te övülüyor | Mawaqit Play |
| Artırılmış gerçeklik kıblesi | 1/10 (APR); kamera görünümü CODEIDA ve NU Online'da | ? | Ayrı bir yorum bulunamadı | Athan Pro Play |
| Helal restoran bulucu | 2/10 (MP, APR); ayrıca Muslim & Quran, umma | Hayır | Ayrı bir yorum bulunamadı | Mağaza açıklamaları |
| Seri | 4/10 (MP, ATH, PIL, VAK) | Pillars'ta seri dondurma yok, DhikrWall'da ücretli | Pillars'ta övülüyor; Athan'da "rozetler açılmıyor", Prayer Now'da "güncellemede takip verisi siliniyor" şikâyeti | Pillars, Athan, Prayer Now yorumları |
| Rozet, puan, ödül | 4/10 (MP, ATH, PIL, APR) | Hayır | Athan'da hatalı rozet şikâyeti | Athan yorumları |
| Günlük ibadet hedefleri | 4/10 (MP, ATH, EVP, VAK) | Hayır | Muslims Day'de "günlük ameli kolaylaştırması" övülüyor | Muslims Day Play |

**İçerik ve medya**

| Özellik | Kaç rakipte | Ücretli mi | Yorumlarda | Kaynak |
|---|---|---|---|---|
| Geniş hadis kitaplığı | 2/10 (DİB, VAK); ayrıca Muslim & Quran (13 kitap), Muslim Bangla, İslam Vakti (Kütüb-i Sitte) | Hayır | Muslim & Quran'da "tefsir, hadis, dua tek yerde" övülüyor | Muslim & Quran yorumları |
| Hac ve umre rehberi | 3/10 (MP rezervasyon, ATH, DİB); ayrıca Muslim & Quran, Muslim Bangla, NU Online, Muslims Day | Hayır | Ayrı bir yorum bulunamadı | Mağaza açıklamaları |
| Fetva, âlime soru | 1/10 (DİB); ayrıca Muslim Bangla | Hayır | e-Diyanet'te "fetva vs. tek yerde" övgüsü | e-Diyanet iOS yorumu (21 Aralık) |
| Video, TV, kısa video akışı | 4/10 (MP, ATH, APR, DİB) | Muslim Pro'da Qalbox ayrı servis | Muslim & Quran'da "video servisi dayatmaması" övülüyor; Athan'da akış videolarında reklam şikâyeti | Muslim & Quran App Store (2023) |
| Sosyal akış, mesajlaşma | 2/10 (MP, ATH); ayrıca umma | Hayır | Muslim Pro'da şişkinlik şikâyetinin bir parçası | unstar karşılaştırması |
| Dua isteği duvarı | 4/10 (MP, EVP, PN, MA); ayrıca Mihrab | Hayır | Ayrı bir yorum bulunamadı | Mağaza açıklamaları |
| Yapay zekâ sohbeti | 2/10 (MP, MA); ayrıca umma, Al-Adhan, Amel | umma'da kredili | Muslim Pro'da yapay zekâ içeriğine itiraz eden yorumlar var; Muslims Day'de yapay zekâ isteyen yorum | Muslim Pro yorumları, Muslims Day Play |
| İslami duvar kâğıdı, tema | 6/10 | Muslim Pro ve Pillars'ta ücretli | Mobilegion'da fotoğraflı temalar ücretli kilit şikâyetinde | Mobilegion iOS yorumları |
| Miras hesaplayıcı | 0/10; Muslim Bangla, NU Online | Hayır | Ayrı bir yorum bulunamadı | Mağaza açıklamaları |

**Cihazlar**

| Özellik | Kaç rakipte | Ücretli mi | Yorumlarda | Kaynak |
|---|---|---|---|---|
| Android Auto / CarPlay | 2/10 (DİB yorumda, MAW); Ayet Widget ve DhikrWall'da CarPlay | Hayır | e-Diyanet'te Android Auto övülüyor | e-Diyanet Play yorumu |
| Garmin, Alexa, Home Assistant | 1/10 (MAW) | Hayır | Ayrı bir yorum bulunamadı | mawaqit.net |

---

## 5. Bizde olup rakiplerde az görülenler

| Özellik | Bizde nerede | Rakiplerde durum |
|---|---|---|
| Reklamsız, ücretsiz, takipsiz ve hesapsız, hepsi birden | Uygulamanın tamamı | Yalnız Mawaqit, Al-Adhan, Vakit, NU Online, Salatuk (Android) ve e-Diyanet benzer. Rakiplerin çoğu temel özellikleri ücrete bağlıyor |
| Ücretsiz vakit widget'ı, kilit ekranı ve Apple Watch | Widget'lar, Live Activity, Watch | Muslim Pro'da vakit widget'ı, Tanrıverdi'de kilit ekranı ve Watch, Pillars'ta Watch ücretli |
| Rashdul Qiblat (Güneş'in Kâbe üstünden geçtiği an) | Kıble, Diğer hatırlatmalar | İncelenen hiçbir rakipte görülmedi |
| Hilal görünürlüğü | Mevsimler › Ay | Görülmedi |
| Ezani saat | Vakitler › Ayrıntılar (Diyanet) | Görülmedi |
| Türkiye Takvimi ek vakitleri (iştibak, işâ-i sâni, seher vb.) | Vakitler › Ayrıntılar | İşrak/duha bazılarında var (Muslim & Quran, Muslims Day, NU Online, Vakit, Waktu Solat premium); tam liste görülmedi |
| Bayram namazı saati (hesapla) | Vakitler, Dini günler | CODEIDA'da kart, Mawaqit'te camilerin saati |
| Üç hicri takvim (Diyanet, Kemenag, Ümmü'l-Kura) ve ±1 gün | Hesap yöntemi | Athan Ümmü'l-Kura kullanıyor; Salatuk'ta hicri düzeltme; seçim görülmedi |
| Kemenag yöntemi ve bölgeye göre ihtiyat satırları | Vakitler | Endonezya uygulamalarında var, küresel uygulamalarda görülmedi |
| Ümmü'l-Kura'da Ramazan yatsısı 120 dk | Vakitler | Görülmedi |
| Pakistan, Hindistan, Bangladeş, Afganistan'da ikinci ikindi satırı | Vakitler | Pillars iki ikindiyi birden gösterebiliyor; başka yerde görülmedi |
| Ömür boyu kaza hesabı | Takip | Yalnız Vakit'te |
| Hayız duraklatması | Takip | Athan, Pillars, Vakit, Al-Adhan'da var; Türk uygulamalarının çoğunda görülmedi |
| Takip verisinin yalnız cihazda kalması, ekran görüntüsü uyarısı | Takip | Ekran görüntüsü uyarısı hiçbir rakipte görülmedi |
| Mekke ve Medine canlı yayını birlikte | Kâbe canlı | Mekke yayını birkaç uygulamada var (Muslim & Quran, Ramadan Times, Mobilegion, EVP); Medine'yi ayrıca gösteren Muslim & Quran, Ramadan Times, Muslim Bangla |
| Watch + Wear OS + Mac + Apple TV + Vision Pro + Android TV | Diğer cihazlar | En geniş rakip Athan Pro (Mac, TV, Vision, Android saat) ve Mawaqit (Wear, Watch, Garmin, Android TV) |
| Bildirimde kalan süre ve kıble oku (iPhone) | Bildirimler | Görülmedi |
| Bildirimde "5 dk sonra hatırlat" | Bildirimler | Görülmedi |
| Kişisel cami notu | Kıble › Yakındaki camiler | Görülmedi |
| Kâbe ve tavaf animasyonu ana ekranda | Vakitler | Görülmedi |
| Başka takvimler (Hristiyan, Yahudi, Hindu vb.) ve 30 ülkenin tatilleri | Takvim | Görülmedi |
| Halk takvimi (cemreler vb.) | Mevsimler | Fazilet Takvimi'nde takvim yaprağı içeriği var; ayrı halk takvimi görülmedi |
| Gruplardaki toplantı oylamasına iftar vakitleri | Gruplar | Görülmedi |
| Hesapsız demo | Halkalar, Gruplar | Görülmedi |
| Sitede il ve ilçe vakit sayfaları, açık veri API'si, .ics takvim aboneliği | time.bumba.tr | Mawaqit'te PDF çizelge; açık API görülmedi |

---

## 6. Kullanıcı şikâyetleri ve övgüleri

### Dünya devleri
- **Övgü:** her şeyin tek uygulamada olması (Muslim Pro, Muslim & Quran); seslendirilmiş ve okunuşlu dualar (Athan); hayız bölümü (Athan); sade ve sakin tasarım, reklamsızlık (Pillars); Live Activity ve düzenli güncelleme (Athan Pro).
- **Şikâyet:** reklam (Muslim Pro'da vakit ekranını örten, arka arkaya üç reklam; Athan'da Kur'an ortasında reklam); 2020 konum verisi olayı (Muslim Pro); şişkinlik, yavaşlama, widget ve saatin çalışmaması (Muslim Pro); abonelik ısrarı (Athan); ücretsiz widget'ın ödeme arkasına alınması ve geçilmesi zor kurulum anketi (Pillars); ömür boyu satın almanın tanınmaması ve vakit sapması (Athan Pro); Apple Watch komplikasyonları ve Android'in iOS'un gerisinde kalması (Muslim & Quran).

### Türkiye
- **Övgü:** vaktin doğru ve zamanında, özellikle vakitten önce hatırlatılması (Mobilegion'da "30–45 dakika kala uyarı büyük kolaylık"); resmî kaynak ve her şeyin tek yerde olması (e-Diyanet); sadelik ("lazım olan her şey var, gereksiz hiçbir şey yok", Tanrıverdi); Kur'an ve Yasin dinleme (CODEIDA, NVAPPS).
- **Şikâyet:** reklam (NVAPPS'te son 50 yorumun 29'u, İslam Vakti'nde 33'ü, Mobilegion'da 12'si, Tanrıverdi'de 10'u); reklam içeriğinin uygunsuzluğu (iç çamaşırı, banka); ücret kilitleri (kilit ekranı widget'ı, cami bulma); satın alınan reklamsız sürümde reklamın geri gelmesi (Ezan Vakti Pro); güncelleme sonrası bozulma (widget, Apple Watch, kıble, bildirim sesi, Türkçe mealin kaybolması); e-Diyanet'te Apple Watch eksikliği (son 50 yorumun 7'si), ağırlık ve "sadece vakit görmek istiyorum, çok yoruyor"; erişilebilirlik (VoiceOver'da geri sayımın güncellenmemesi, Tanrıverdi); küçük yazı; eksik ilçeler (İmsakiye 2027).

### Arap dünyası ve Asya
- **Övgü:** güzel seslerle zamanında ezan ve kamet hatırlatması (Prayer Now); sadelik ve reklamsızlık (Salatuk); camideki gerçek vakit ve kamet (Mawaqit); güvenilir yerel dilde meal ve tefsir (Muslim Bangla); vakitte otomatik sessize alma (Muslim Bangla); reklamsız ve kapsamlı resmî kaynak (NU Online); camiyle aynı vakit ve küçük boyut (Waktu Solat).
- **Şikâyet:** reklam (umma'da son 199 yorumun 137'si 1–2 yıldız; kumar ve flört reklamları); ezan ya da bildirimin çalmaması veya geç çalması (Salatuk, Mawaqit, Muslim App, NU Online, Waktu Solat); widget'ın uygulama açılmadan güncellenmemesi (Salatuk, NU Online); güncellemede takip verisinin silinmesi (Prayer Now); yeni tasarımın beğenilmemesi (Mawaqit v4, Muslims Day); yanlış hicri tarih (Muslim Bangla, Muslims Day); Kur'an'da hareke hataları (Mawaqit, NU Online); her şeyin premium olması (Waktu Solat).

### Yeni ve tasarımı öne çıkanlar
- **Övgü:** reklamsız ve ücretsiz olması, her şeyin tek uygulamada olması, tasarım ve Apple Watch (Vakit); seferîlik modu ve ısrarlı hatırlatma (Al-Adhan); kıblenin doğruluğu (Ayet Widget). Athany, Vaktim ve DhikrWall'da yeterli yorum yok.
- **Şikâyet:** vakitlerin tutmaması ve Hanefî ikindinin güncellenmemesi, dağınık bildirim ayarları, "her profile hitap etmeye çalışılmış" tasarım (Vakit); uzun kurulum anketi ve kurulum sonunda ödeme ekranı (Pillars); Kur'an sesinin ve özelliklerin ücretli olması (Ayet Widget); resmî uygulama sanılma (Ayet Widget'ın "Diyanet" adı, NVAPPS'in Diyanet'le karıştırılması).

### Bütün gruplarda tekrar edenler
1. Reklam, en çok da vakte bakmayı geciktiren ve dini uygulamaya uymayan reklam.
2. Ezanın ve bildirimin güvenilmezliği (çalmama, geç çalma, yarıda kesilme), çoğunlukla Android'de ve belirli telefon markalarında (Muslim Pro'nun yardım sayfasında Xiaomi, Realme, Samsung için ayrı maddeler var).
3. Ücret kilitleri, abonelik ısrarı ve satın almanın tanınmaması.
4. Güncelleme sonrası bozulmalar ve veri kaybı (takip, widget, saat).
5. Sadelik isteği ile kapsam isteği arasındaki gerilim.

---

## 7. Ana sayfa düzenleri

Rakiplerde bilgiler mağaza görsellerinden; bizde koddan.

| Uygulama | Sekme | Vakit ana ekranında yukarıdan aşağı | Görünüm |
|---|---|---|---|
| **Saat Tarih (biz)** | Saat + seçilen en çok 4 yer + Tümü | Konum seçici (sağ üst, başlık yok) · büyük miladi tarih ve hicri tarih · "Yaklaşan" özel gün satırı · sıradaki vakte geri sayım, vakte göre gökyüzü zemini · Kâbe ve tavaf animasyonu · Ramazan kartı (mevsiminde) · altı vakit (isteğe bağlı "kıldım" işareti) · bayram namazı satırı (arefe ve bayram) · "Bildirimler" ve "Daha fazla" düğmeleri | Vakte göre gökyüzü; içerik kartı yok |
| Muslim Pro | 5: Today, Prayers, Quran, Videos, Ummah | Şimdiki vakit kartı ve kalan süre · kılınan halkası (2/5) · her vakitte işaret kutusu ve ses düğmesi. Today ekranında namaz, Kur'an, check-in kartları | Koyu yeşil, kartlar |
| Athan | ? | Şehir ve hicri tarih · "bugün 4 zikir, 3 namaz, 1 Kur'an hedefi kaldı" kartı · hayız modu anahtarı · yatay vakit kartları (Now/Next, işaretlenebilir) · video karuseli · widget daveti · günlük hedef listesi · 13 simgelik açılır ızgara | Krem zemin, cam görünümü |
| Pillars | 4: Prayer, Qibla, Tracker, Settings | Şimdiki vakit büyük başlık · "Asr'a 1 sa 42 dk" · güneş eğrisi · miladi ve hicri tarih (gün okları) · altı vakit ve ziller | Lacivert ve şeftali, gün saatine göre tema, sade |
| Athan Pro | 5: Prayer, Today, Quran, Discover, Profile | Kalan süre ve sıradaki vakit · hicri tarih · şehir · altı vakit kartlık ızgara (işaret ve ses durumu) · gün zaman çizelgesi | Pastel gökyüzü geçişleri, cam |
| Muslim & Quran | ? | Hicri tarih · sıradaki vakit kartı ve sayaç · Kıble / Namaz kaydet / Paylaş düğmeleri · günün ayeti · bölüm simgeleri | Turuncu, yoğun |
| e-Diyanet | Alt sekme görülmedi | Radyo bandı · miladi ve hicri tarih · konum kartı (altı vakit, geri sayım) · 8 yuvarlak kategori (Kur'an, Hadis, Vakitler, Fetva, İbadet, Yayınlar, Aile, Kurumsal) | Kurumsal |
| Ezan Vakti Pro | ? | Konum ve 3 günlük hava · büyük geri sayım kartı (hicri tarih, altı vakit) · vaktin ayeti · vaktin hadisi. Alternatif: 24 saatlik daire kadran | Kütüphane kitap rafı görünümünde |
| Ezan Vakti (Tanrıverdi) | 5: ana sayfa, takvim, alarm, kıble, ayar | Şehir · iftara kalan süre kartı · sıradaki vakit, altı vakit, kıble saati · dini gün kartı · günlük hadis. Ayrı gruplu "tüm özellikler" paneli | Sade |
| Mobilegion | Sekme yok | Sol yarım dairede sıradaki vakit, geri sayım, hicri tarih, şehir · sağda yay biçimli menü · altta yaklaşan dini gün ve altı vakit şeridi | Koyu zemin, altın süs |
| CODEIDA | ? | Besmele · miladi ve hicri tarih · büyük geri sayım kartı (altı vakit, şehir seçici) · 4 kısayol (Kıble, Kur'an, Zikirmatik, Sure-Dua) · bayram namazı kartı · ikinci kısayol sırası | Açık, yeşil/mavi |
| NVAPPS | 5 | Büyük geri sayım · konum · hicri tarih · vakit şeridi · günün ayeti görsel kartı · yaklaşan dini gün | |
| İmsakiye 2027 | Sekme yok | Tek ekran: hicri tarih, sahura/iftara kalan süre, şehir, altı vakit, 3 düğme | Çok sade |
| Mawaqit (v4) | Alt çubuk var, sayı ? | "Maghrib in 01:18" başlığı · seçili cami · hicri ve miladi tarih · hava · üst sekmeler (Vakitler, Bilgi, Haberler, Takvim) · üç düzen: 360° gün kadranı, ızgara, liste | v4 tasarımı yorumlarda eleştiriliyor |
| Prayer Now | Sol menü, alt sekme yok | Hicri ve miladi tarih · konum · güneş doğuşu · beş vakit kutusu · Kur'an ve duvar kâğıdı kartları (2021 görseli) | |
| Salatuk | 5 | Analog saat, sıradaki vakit, geri sayım; ayrı sekmede vakit listesi | Çok sade |
| umma | ? | Konum, hicri tarih, sıradaki vakit ve geri sayım, "Go premium" · vakit kartı · canlı yayın · cami ve helal mekân kartları · günün duası · okuma ilerlemesi | Yoğun |
| Muslim App | ? | Sıradaki vakit ve kalan süre · ilerleme çubuğu · vakit listesi (ses simgeleri) · fotoğraflı tema | Açık, beyaz ve yeşil |
| Muslim Bangla | Tek uzun sayfa | Tarih kartı (hicri ve Bengal) · güneş yayı · şu anki vakit ve ilerleme çubuğu · Cuma kartı (Kehf) · "İlim ve amel" ve "Hizmetler" simge ızgaraları | Yoğun, "30+ özellik" |
| Muslims Day | ? | Konum, hicri tarih · gökyüzü üstünde yay ve "vaktin bitmesine" sayaç · vakit listesi (başlangıç–bitiş, alarm kur) · oruç kartı · günlük amel ve makale akışı | |
| NU Online | Alt çubuk (5 simge) | Sıradaki vakit ve geri sayım · iki sıra simge ızgarası · arama kutusu · makale akışı | Aramalı "Tüm özellikler" sayfası |
| Vakit (Hakan Çelik) | 5: vakit, kıble, keşfet, kütüphane, takip | Tarih ve konum · 24 saatlik halka içinde sayaç · vakit listesi (kerahat satırları, "kıldım" işareti) | Koyu, vakte göre renk |
| Al-Adhan | 3: Adhan, Islam, Settings | Hicri tarih ve konum · "şimdi / sıradaki" kartı ve ilerleme çubuğu · vakit karoları (5 düzen) · hareketli gökyüzü (güneş yayı, 3B ay) | Dört tema, serbest vurgu rengi |
| Athany | 4: Prayers, Qibla, Ramadan, Settings | Konum, hicri tarih · büyük dairesel geri sayım (kapatılabilir) · vakit kartları | Beyaz, sade |
| Vaktim | 4: Prayer, Prayer Calendar, Qibla, Settings | Konum · sıradaki vakit ve dairesel kalan süre · Ramazan kartı · vakit listesi | iOS 26 cam görünümü |
| DhikrWall | 4: Reflect, Journal, Explore, Settings | Büyük sıradaki vakit sayacı · vakit kutuları · ruh hâli düğmeleri · seri kartı | Koyu yeşil ya da açık |
| Ayet Widget | 4: Today, Learn, Memorize, Quran | Selamlama · altın renkli büyük sayaç ve mini kıble pusulası · vakit şeridi · sahur/iftar kartları · günlük namaz işaretleri | Koyu ve altın, 3B süsler |

**Gözlemler (yalnız durum)**
- Hemen herkeste: büyük geri sayım, sıradaki vakit, miladi ve hicri tarih, altı vakit.
- Sık görülen ekler: günün ayeti/hadisi kartı (EVP, Tanrıverdi, NVAPPS, Muslim & Quran, umma), simge ızgarası ya da kısayollar (e-Diyanet, CODEIDA, Muslim Bangla, NU Online, Athan), vakit satırında ses durumu simgesi (Muslim Pro, Athan Pro, Salatuk, Muslim App), güneş yayı ya da gün kadranı (Pillars, Mawaqit, Vakit, Al-Adhan, Muslim Bangla, Muslims Day), "kıldım" işareti (Muslim Pro, Athan, Vakit, Ayet Widget), dini gün kartı (Tanrıverdi, NVAPPS, Mobilegion).
- Ana ekranda hava durumu: Ezan Vakti Pro ve Mawaqit.
- Ana ekranda Kâbe ya da tavaf animasyonu: görülmedi.
- Sekme sayısı 3 ile 6 arasında; tasarımıyla öne çıkanlar 3–4 sekmeli.

---

## 8. Kaynaklar

### Bizde
- Kod: `mobile/android/app/src/main/kotlin/tr/bumba/time/` (`PrayerScreen.kt`, `NotificationSettingsScreen.kt`, `QiblaScreen.kt`, `Religion.kt`, `QuranExtras.kt`, `Ramadan.kt`, `Hubs.kt`), `mobile/ios/App/Sources/` (`PrayerTab.swift`, `NotificationSettingsView.swift`, `QiblaView.swift`, `Ramadan.swift`), `src/js/prayer-calc.js`
- `CLAUDE.md`, `docs/platform-farklari.md`, `docs/ramazan-rakip-analizi-2026-12.md`

### Dünya devleri
- Muslim Pro: https://play.google.com/store/apps/details?id=com.bitsmedia.android.muslimpro · https://apps.apple.com/us/app/id388389451 · https://www.muslimpro.com/ · https://www.muslimpro.com/updated-muslim-pro-widgets-for-ios/ · https://support.muslimpro.com/hc/en-us/articles/207654308-Adjusting-prayer-time-through-manual-correction · https://support.muslimpro.com/hc/en-us/articles/48958766283161-High-latitude-adjustment · https://support.muslimpro.com/hc/en-us/articles/48958614741785-Setting-prayer-times-using-different-Asr-calculation-method · https://support.muslimpro.com/help/en/articles/muslim-pro-alarm-not-working-fix-it-for-your-android-device · https://support.muslimpro.com/help/en/articles/homescreen-updated-widget-android · https://www.vice.com/en/article/muslim-apps-location-data-military-xmode
- Athan (IslamicFinder): https://play.google.com/store/apps/details?id=com.athan · https://apps.apple.com/us/app/id505858403
- Pillars: https://play.google.com/store/apps/details?id=com.pillars.pillars · https://apps.apple.com/us/app/id1559086853 · https://thepillarsapp.com/ · https://thepillarsapp.com/prayer-times-app · https://thepillarsapp.com/ai · https://thepillarsapp.com/blog/best-ramadan-apps · https://thepillarsapp.com/blog/how-to-add-prayer-time-widget · https://itunes.apple.com/us/rss/customerreviews/id=1559086853/sortBy=mostRecent/json
- Athan Pro: https://play.google.com/store/apps/details?id=com.quanticapps.athan · https://apps.apple.com/us/app/id743843090 · https://justuseapp.com/en/app/743843090/athan-pro-quran-azan-qibla/reviews (otomatik derleme, zayıf kaynak)
- Muslim & Quran: https://play.google.com/store/apps/details?id=com.iqmpa.android.muslimandquranpro · https://apps.apple.com/us/app/id1508575206
- Quran Pro (kapsam dışı): https://play.google.com/store/apps/details?id=com.quanticapps.quranandroid
- Karşılaştırma: https://unstar.app/blog/muslim-pro-quran-majeed-athan-pillars-tarteel-quran-prayer-apps-ranked-2026

### Türkiye
- e-Diyanet: https://play.google.com/store/apps/details?id=tr.gov.diyanet.mobileapp.dib · https://apps.apple.com/tr/app/id6745179920 · https://www.trthaber.com/haber/turkiye/e-diyanet-uygulamasi-882-bin-kullaniciya-ulasti-932983.html · https://itunes.apple.com/tr/rss/customerreviews/page=1/id=6745179920/sortBy=mostRecent/json
- Ezan Vakti Pro: https://play.google.com/store/apps/details?id=com.mobilexsoft.ezanvakti · https://apps.apple.com/tr/app/id437447439
- Ezan Vakti Namaz Vakitleri Pro (Tanrıverdi): https://apps.apple.com/tr/app/id1372054007 · https://itunes.apple.com/tr/rss/customerreviews/page=1/id=1372054007/sortBy=mostRecent/json
- Mobilegion: https://apps.apple.com/tr/app/id1116413813?l=tr · https://itunes.apple.com/tr/rss/customerreviews/page=1/id=1116413813/sortBy=mostRecent/json
- CODEIDA: https://apps.apple.com/tr/app/id852500166 · https://itunes.apple.com/tr/rss/customerreviews/page=1/id=852500166/sortBy=mostRecent/json · İslam Vakti: https://apps.apple.com/tr/app/id951344270
- NVAPPS: https://play.google.com/store/apps/details?id=com.simsekburak.android.namazvakitleri · https://apps.apple.com/tr/app/id1190002151 · https://itunes.apple.com/tr/rss/customerreviews/page=1/id=1190002151/sortBy=mostRecent/json
- Muslim App: https://play.google.com/store/apps/details?id=com.hundred.qibla · https://apps.apple.com/us/app/id1137963102
- İmsakiye 2027: https://apps.apple.com/tr/app/id1227715396 · https://itunes.apple.com/tr/rss/customerreviews/page=1/id=1227715396/sortBy=mostRecent/json · Ramazan İmsakiyesi (Erbasaran): https://play.google.com/store/apps/details?id=com.erbasaran.ramazanimsakiyesi
- Diğerleri: https://play.google.com/store/apps/details?id=com.fazilettakvimi.fazilettakvimi · https://play.google.com/store/apps/details?id=com.semerkand.semerkandtakvimi · https://play.google.com/store/apps/details?id=com.ezanvakti.namazvakitleri · https://play.google.com/store/apps/details?id=com.ucondokuz · https://play.google.com/store/apps/details?id=com.sebat.app · https://play.google.com/store/apps/details?id=com.mihrab.app · https://play.google.com/store/apps/details?id=com.amel.app

### Arap dünyası ve Asya
- Prayer Now: https://play.google.com/store/apps/details?id=com.AppRocks.now.prayer · https://apps.apple.com/eg/app/id1081440836 · https://apps.apple.com/us/app/id1081440836
- Salatuk: https://play.google.com/store/apps/details?id=com.masarat.salati · https://apps.apple.com/us/app/id686077611 · https://apps.apple.com/sa/app/id686077611
- MAWAQIT: https://play.google.com/store/apps/details?id=com.kanout.mawaqit · https://apps.apple.com/us/app/id1460522683 · https://mawaqit.net
- umma: https://play.google.com/store/apps/details?id=com.muslim.android
- Ramadan Times: https://play.google.com/store/apps/details?id=com.pakdata.RamadanTimes
- Muslim Bangla: https://play.google.com/store/apps/details?id=com.tos.namajtime · https://apps.apple.com/bd/app/id878084956
- Muslims Day: https://play.google.com/store/apps/details?id=theoaktroop.appoframadan
- NU Online: https://play.google.com/store/apps/details?id=id.or.nu.app · https://nu.or.id/superapp · https://www.nu.or.id/nasional/7-fitur-favorit-di-nu-online-super-app-selama-ramadhan-8cdOV
- Waktu Solat: https://play.google.com/store/apps/details?id=com.waktusolat.jakim · https://apps.apple.com/my/app/id6774695575 · https://play.google.com/store/apps/details?id=amgstudio.waktusolatmalaysia
- Diğerleri: https://play.google.com/store/apps/details?id=com.thenoor.app · https://play.google.com/store/apps/details?id=com.mysolat.mysolat_app · https://play.google.com/store/apps/details?id=com.andi.alquran.id

### Yeni ve tasarımı öne çıkanlar
- Athany: https://apps.apple.com/us/app/athany/id6759268337
- Vaktim: https://apps.apple.com/us/app/id6756884187
- DhikrWall: https://apps.apple.com/app/id6755687933 · https://dhikrwall.co.uk/
- Vakit: https://apps.apple.com/us/app/id6748356813 · https://vakit.hakancelik.dev/en/ · https://play.google.com/store/apps/details?id=com.hakancelikdev.vakit · https://itunes.apple.com/tr/rss/customerreviews/id=6748356813/sortBy=mostRecent/json
- Al-Adhan: https://apps.apple.com/us/app/al-adhan-prayer-times/id6475015493
- Ayet Widget: https://apps.apple.com/tr/app/id1475991900
- Namaz kilidi: https://www.fiveprayer.app/ · https://niyyahprayerlock.com/ · https://play.google.com/store/apps/details?id=com.amaderlab.awwal
- Wear OS örnekleri: https://play.google.com/store/apps/details?id=org.hicham.salaat · https://play.google.com/store/apps/details?id=com.deen
- Hallow: https://en.wikipedia.org/wiki/Hallow_(app)
