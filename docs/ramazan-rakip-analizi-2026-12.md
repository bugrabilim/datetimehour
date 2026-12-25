# Ramazan rakip analizi (25 Aralık 2026)

Beş araştırma ajanı ve bir karşılaştırma ajanıyla. Önce karşılaştırma raporu, sonra ham araştırmalar.

# Ramazan 2027 rakip analizi ve Saat Tarih için iç görü raporu
25 Aralık 2026. Ramazan 1448 Suudi Arabistan ve BAE'de 8 Şubat 2027, Pakistan ve Güney Asya'da 9 Şubat 2027 civarında başlıyor. Depoda: `src/data/holidays.json` Kadir 5 Mart 2027. Kaynak: Gulf News https://gulfnews.com/uae/ramadan/when-is-ramadan-2027-the-expected-date-moon-sighting-and-eid-explained-1.500630523 , Daily Pakistan https://en.dailypakistan.com.pk/10-Dec-2026/ramadan-2027-expected-to-start-on-february-8-check-eidul-fitr-dates .

Bugüne yaklaşık 6 hafta var. Mağaza incelemesi ve yayın süresi düşülünce kod işleri için gerçekte 3–4 hafta kalıyor.

---

## 1) Yönetici özeti

1. **En güçlü kozumuz reklamsız, ücretsiz ve takipsiz olmamız.**
   - Pazar liderleri en çok reklam yüzünden şikâyet alıyor: Muslim Pro (100M+), umma, Wemu (3,8★).
   - Muslim Pro'nun App Store gizlilik etiketinde bugün de "konumla izleme" yazıyor. Kaynaklar: https://apps.apple.com/us/app/muslim-pro-quran-athan-prayer/id388389451 , https://unstar.app/blog/muslim-pro-quran-majeed-athan-pillars-tarteel-quran-prayer-apps-ranked-2026
   - Bu özellikler bizde zaten ücretsiz; mağazada ve sosyal medyada somut cümlelerle söylenmeli.
2. **Ramazan'ın en kritik işi (iftar ve sahur sayacı) bizde var ama gizli.**
   - Vakitler'in ana sayacında ve bildiriminde "İftar" değil "Akşam" yazıyor.
   - Asıl iftar sayacı Daha fazla › Ayrıntılar'da duruyor (`A/PrayerScreen.kt:246`).
   - İmsakiye Tümü aramasında çıkmıyor. Doğrulama: `AllScreen.kt` ve `AllView.swift`'te "imsak" geçmiyor.
3. **Arap dünyası ve Batı için bölge varsayılanı yok.**
   - Bu bölgelerde varsayılan Diyanet yöntemi ve Türkiye'ye özgü temkin dakikaları (akşam +7,9 dk).
   - Sonuç: Riyad, Kahire, Londra ve New York'ta iftar camiden yaklaşık 8 dk sonra görünür.
   - Kod: `src/js/prayer-calc.js` `REGION_TZ` yalnız ID, MY, SG, BN, PK, IN, BD, AF ve TR içeriyor.
   - Bu, Ramazan'da tek yıldızlı yorumların bir numaralı sebebi olur.
4. **Hilal ve takvim farkını bölgeye göre kendiliğinden çözmüyoruz.**
   - Hicri takvim Endonezya dışında hep Diyanet, düzeltme yalnız elle ±1 (`A/Hijri.kt:55-70`).
   - Bu yüzden Güney Asya'da ve Suudi Arabistan'da "Ramazan" algısı, oruç takibi ve İftar/Sahur etiketleri bir gün kayabilir.
5. **Rakiplerde de olmayan iki alan var: son on gece/Kadir ve Ramazan hatim planı.**
   - Son on geceye ayrılmış bir modu hiçbir büyük uygulamada göremedik.
   - Hatim planını 2026'da Muslim Pro, Muslim & Quran ve Quran.com ekledi.
   - Bizde ek vakitler (teheccüd, seher) ve hatim kartı hazır; az işle yapılır.
6. **Sahurda uyandırma Android'de güvenilirlik meselesi.**
   - Muslim Pro, Pakdata ve Mawaqit pil tasarrufu rehberi yazmak zorunda kaldı: https://support.muslimpro.com/hc/en-us/articles/360040773471-Android-Battery-Settings-for-Adhan-Feature
   - Bizde pil kısıtından muafiyet akışı yok (grep `IGNORE_BATTERY` boş döndü).
7. **Fazlası zarar.** Muslim Pro'nun şişmesi (yapay zekâ sohbeti, video, topluluk) yorumlarda yavaşlık ve itiraz olarak geri dönüyor. Ramazan özellikleri yeni sekme ya da kare olarak değil, tek bir mevsimlik "Ramazan" kartında toplanmalı ve bayramda kaybolmalı.

---

## 2) Bölge bölge iç görüler

### Küresel
- **İftar sayacı ve imsakiye artık temel beklenti.** Farkı doğruluk, reklamsızlık ve kilit ekranı yaratıyor.
- **Live Activity ve Dynamic Island'da iftar sayacı** yalnız küçük uygulamalarda var: Vaktim, DhikrWall, Athany ( https://apps.apple.com/us/app/athany/id6759268337 ). Büyüklerin mağaza sayfalarında hiç geçmiyor.
  - Bizde Live Activity "İftar/Sahur" diyor (`I/LiveActivities.swift:127-129`), ama `live.prayer` varsayılan kapalı ve cihazda denenmedi.
  - Athany'nin sürüm notları iftardan sahura geçişte hata olduğunu gösteriyor. Bu geçiş uçtan uca test edilmeli.
- **Kadın kullanıcıların şikâyeti:** Athan'da mazeretli günler işaretlenemiyor. Bizde hayız ve nifas arası ile kaza orucunda sebep var (`WorshipExtras.kt` `track.pausedFrom`), ama Ramazan ekranında tek dokunuşla işaretlenmiyor.
- **Yeni bir ilgi alanı: uçakta vakit.** Muslim & Quran uçuş numarasına göre vakit ve kıble veriyor ( https://apps.apple.com/us/app/muslim-quran-ramadan-2026/id1508575206 ). Bizim için düşük öncelik.

### Güneydoğu ve Güney Asya
- **Endonezya'da kurumsal bağ zaten güçlü:** Kemenag yöntemi, Kemenag hicri takvimi, isbat bildirimi, BAZNAS fitrahı. Muhammadiyah ise 2026'da bir gün önce başladı: https://kabar24.bisnis.com/read/20260217/15/1953467/awal-puasa-2026-muhammadiyah-dimulai-besok-pemerintah-19-februari . Kemenag'ın 1 Ramazan 1448 kaydı `hijri-id.json`'da yok (MABIMS hesabı kullanılıyor). Kemenag isbat sonucu gelince güncellenmeli.
- **Malezya:**
  - JAKIM'in zon çizelgesi esas alınıyor; JAKIM'in ihtiyat kuralını doğrulayamadık.
  - Malayca arayüz yok; uygulama İngilizce açılıyor ve Vakitler sorulmuyor.
- **Pakistan ve Hindistan:**
  - Gazeteler Hanefî ve Caferî sehri/iftar vakitlerini yan yana yayımlıyor; iftarda yaklaşık 13 dk fark var: https://www.dawn.com/news/1980078/iftar-sehri-timings-for-ramazan-1920
  - Ramadan Times'ın en çok aldığı şikâyet: ihtiyat yalnız 5 dakikalık adımlarla ayarlanabiliyor ( https://play.google.com/store/apps/details?id=com.pakdata.RamadanTimes ).
  - Bizde dakika düzeltmesi hiç yok (grep `prayer.adjust|offset` boş).
- **Bangladeş:** İslam Vakfı'nın ilçe çizelgeleri esas alınıyor. Bengalce metinlerimiz gözden geçirilmedi.
- **Paylaşım:** İmsakiye bölgede WhatsApp'ta görsel ya da PDF olarak dolaşıyor; uygulama içinden tek dokunuşla paylaşan büyük bir rakip görmedik. Bizim imsakiye görselimiz iOS ve Android'de birbirinden farklı.
- **Teravih:** Endonezya'da 11 ve 23 rekât birlikte yaşıyor ( https://www.detik.com/jatim/berita/d-8362864/perbedaan-sholat-tarawih-11-dan-23-rakaat ). Bizde teravih kavramı hiç yok (grep `teravih|tarawih` boş).

### Arap dünyası, Türkiye, Orta Asya
- **Arap dünyası en büyük risk.**
  - Umm al-Qura, Mısır ve Körfez yöntemleri seçilebiliyor, ama varsayılan değiller.
  - Umm al-Qura'da Ramazan'da yatsı 120 dk olmalı; kodda yok (grep "120" boş).
  - Suudi Arabistan'da resmî Haremeyn hizmeti Tawakkalna'da var: https://gulfnews.com/world/gulf/saudi/saudi-tawakkalna-app-introduces-comprehensive-ramadan-religious-services-1.500053839
  - Bizim Kâbe canlı sayfamız resmî KSA Qur'an TV kanalını gömüyor. Ramazan'da "Teravih canlı (Mekke)" diye öne çıkarılabilir. Medine yayını bizde yok.
- **Türkiye:**
  - e-Diyanet 6 ayda 1 milyon indirmeye ulaştı ve okuyucu seçmeli dijital mukabele sunuyor: https://www.benguturk.com/gundem/diyanetin-uygulamasi-rekor-kirdi-1-milyon-kisi-tek-tikla-indirdi-262407h
  - Ezan Vakti Pro'nun 2027 imsakiyesi şimdiden yayında.
  - Bizde Diyanet uyumu güçlü (il/ilçe, bayram namazı, fitre TL). Zayıf noktalar: "Akşam" etiketi ve imsakiyenin bulunamaması.
- **Orta Asya ve Kafkasya:**
  - Resmî kurumların güçlü uygulaması yok; küçük uygulamalar resmî takvimi kopyalıyor (Ramazon.uz 3,7★).
  - Azerbaycan'da Kafkasya Müslümanları İdaresi (QMİ) yalnız kendi takvimine uyulmasını istiyor: https://report.az/dini-xeberler/azerbaycanda-ramazan-teqvimi-aciqlayib
  - Bizde Azerice ve Rusça var, Özbekçe ve Kazakça yok. Bu ülkeler için bölge varsayılanı yok, yani hepsinde Diyanet.

### Azınlık Müslümanlar (Avrupa, Kuzey Amerika, Okyanusya)
- **2027 Şubat'a düştüğü için uzun oruç gündemde değil.** Kuzeyde açı kuralı pek devreye girmez; bizdeki tek kural "gecenin yedide biri" (`prayer-calc.js:70-71`). Ramazan yaza kaydıkça bu kural yetmeyecek.
- **Asıl sorun cami takvimiyle uyuşmazlık.** İngiltere'de 18° ile "Unified" takvimi tartışılıyor: https://www.islam21c.com/latest/prayer-fasting-ramadan-timetables/
  - MAWAQIT ve Pillars cami takvimiyle öne geçti: https://thepillarsapp.com/blog/best-ramadan-apps
  - Bizde cami takvimi yok, dakika düzeltmesi de yok.
- **Ortam güvenlik kaygısı taşıyor.** ABD'de Müslüman karşıtı ortam var ( https://www.pbs.org/newshour/nation/for-u-s-muslims-immigration-crackdowns-new-war-and-anti-muslim-rhetoric-cloud-ramadan ); "takip yok" bu kitle için ayrıca değerli.
- **Yeni Müslümanlara ve Müslüman olmayan çevreye yönelik alan boş.** Reverts Guide'ın tek puanı var: https://apps.apple.com/us/app/reverts-guide/id6739176328
- **Vakitler bu dillerde sorulmuyor.** en, fr, de ve ru arayüzünde Batı'daki Müslüman Vakitler'i kendi bulmak zorunda (`A/Onboarding.kt:99`).

---

## 3) Eksikler tablosu

Doğrulama sütununda depoda yapılan grep'in sonucu var.

| # | Eksik | Kimde var | Kitle / bölge | Öncelik | Büyüklük | Ramazan'a yetişir mi | Depoda doğrulama |
|---|---|---|---|---|---|---|---|
| 1 | Arap dünyası, Batı ve Orta Asya için bölge varsayılanı (Umm al-Qura, Mısır, ISNA/UOIF, QMİ, Muslim.uz) | Rakiplerin hepsi konuma göre yöntem seçiyor (Athan, Muslim Pro) | Körfez, Mısır, Fas, Avrupa, ABD, Orta Asya | Yüksek | K–O | Evet (tablo + Swift/Kotlin aynı kural + test) | `REGION_TZ` yalnız 9 ülke; diğer her yer `diyanet` (prayer-calc.js) |
| 2 | Imsak ve akşam için dakika düzeltmesi ("camim farklı okuyor") | Ramadan Times (5 dk adımla), Pillars vaat ediyor | Herkes, özellikle İngiltere ve Pakistan | Yüksek | O | Evet | `prayer.adjust`, `offset` yok |
| 3 | Ramazan'da ana sayaçta ve bildirimde "İftar"/"Sahur" adı; iftar sayacı ana ekranda | Namaz Vakti Pro, Athan | Herkes | Yüksek | K | Evet | `live.iftar` yalnız widget, Live Activity ve bildirimde; ana sayaç `PrayerScreen.kt:246` Ayrıntılar'da |
| 4 | İmsakiye, iftar ve sahurun Tümü aramasında çıkması | — (temel bulunabilirlik) | Herkes | Yüksek | K | Evet | AllScreen/AllView'da "imsak" 0 eşleşme |
| 5 | Bölgeye göre hicri takvim (Suudi Umm al-Qura, Güney Asya +1) ve Ramazan kartında "Ramazan'ı hangi gün başlattınız?" | Athan (hilal bildirimi), yerel uygulamalar | Suudi, Pakistan, Hindistan, Bangladeş, diaspora | Yüksek | O | Kısmen (elle seçim kolay, otomatik tablo riskli) | `Hijri.kt`: yalnız diyanet/kemenag, ±1 elle |
| 6 | Umm al-Qura'da Ramazan'da yatsı +120 dk | Umm al-Qura takvimi | Suudi Arabistan | Orta | K | Evet | "120" araması boş |
| 7 | Android'de sahur için pil kısıtından muafiyet ve marka rehberi | Muslim Pro, Pakdata, Mawaqit rehberleri | Android, Güney ve Güneydoğu Asya | Yüksek | K–O | Evet | `IGNORE_BATTERY_OPTIMIZATIONS` yok; PowerManager yalnız wakelock için |
| 8 | Sahur alarmı hazır ayarı (imsaktan N dk önce, görevli alarm) | Alarmy önerileri (Endonezya basını), Muslim Pro Deen Mode | Endonezya, herkes | Orta | K | Evet | Vakitte alarm var (`PrayerExtras.kt:235`), imsaktan önceye göreli hazır ayar yok |
| 9 | Son on gece ve Kadir kartı (tek geceler, teheccüd/seher alarmı) | Hiçbir büyük uygulamada yok; yardım kuruluşlarında var | Herkes | Orta | O | Evet | Kadir yalnız takvim olayı ve tebrikte; "laylat" yok |
| 10 | Ramazan hatim planı (günlük pay, geride kalınca yeniden dağıtma) | Muslim Pro, Muslim & Quran, Quran.com | Herkes | Orta | O | Evet | `quran.hatim` ve günlük ayet hedefi var, Ramazan'a bağlı plan yok |
| 11 | Teravih takibi (8/20 rekât seçimi) | Bulunamadı (Wemu yalnız hatırlatıyor) | Endonezya, Türkiye, Güney Asya | Düşük–Orta | K | Evet | `teravih|tarawih` 0 |
| 12 | Ramazan ekranında tek dokunuşla "bugün oruçlu değilim (mazeret)" ve kazaya ekleme | Pillars, Athan (hayız modu) | Kadınlar, herkes | Orta | K | Evet | Duraklatma ve kaza sebebi var; Ramazan günü akışında tek dokunuş yok |
| 13 | Platformlar arasında tek tasarımlı, paylaşılabilir imsakiye (fıkıh ve kurum adı yazılı, dikey) | Ezan Vakti Pro (PDF), Namaz Vakti Pro | Güney Asya, Endonezya, diaspora (WhatsApp) | Orta | O | Evet | iOS 2 sütun, Android 6 vakit, site ayrı; site hicri ayarından habersiz (`imsakiye.js:27`) |
| 14 | İmsakiye ve sayaçta ikinci fıkıh (Caferî/Hanefî) vakti | Dawat-e-Islami, Pakistan basını | Pakistan, Hindistan | Düşük | O | Belki | Tek yöntem gösteriliyor |
| 15 | Yüksek enlem kuralı seçimi (gece yarısı, açıya göre) | Muslim Pro, Athan | Kuzey Avrupa, Kanada | Düşük (2027'de) | O | Gerek yok | Yalnız `night / 7` |
| 16 | Yerel fitre tutarı ya da elle tutar | Bulunamadı | Pakistan, Malezya, Arap ülkeleri, diaspora | Orta | K (elle alan) | Evet | `fitre.json` yalnız TL ve BAZNAS |
| 17 | Medine canlı yayın | Muslim & Quran, Haramain TV | Arap dünyası, herkes | Düşük | K | Evet (patron kararı) | "medina" yalnız ezan sesi |
| 18 | Kur'an'da Urduca, Bengalce, Fransızca ve Rusça meal (en azından dış bağlantı) | Quran.com, Islam360 | Güney Asya, Fransa, Rusya | Orta | O (lisans araştırması) | Kısmen (bağlantı) | Yalnız tr/az Diyanet, id Kemenag bağlantısı; en meali kapalı başlıyor |
| 19 | Malayca, Özbekçe ve Kazakça arayüz | Yerel uygulamalar | Malezya, Orta Asya | Orta | B | Hayır | `src/i18n`'de ms/uz/kk yok |
| 20 | Hintçede ve Batı dillerinde Vakitler'e kolay ulaşım (ilk soru değil, ikinci sayfada "Müslüman mısınız" sorusu yok; mevcut kural korunarak görünür giriş) | — | Hindistan ve Batı'daki Müslümanlar | Orta | K | Evet | `PRAYER_FIRST_LANGS` hi ve en içermiyor (`Onboarding.kt:99`) |
| 21 | Ramazan sonu kişisel özet (cihazda) | Muslim Pro Journal | Herkes | Düşük | K–O | Evet | Bulunamadı |
| 22 | Birlikte iftar (bukber) oylaması ve aile sahur hatırlatması | Bulunamadı | Endonezya, Malezya | Düşük | O | Belki (Gruplar ve oylama altyapısı var) | Gruplarda oylama var, iftar vesilesi yok |

Not: Kemenag'ın 1448 Ramazan başlangıcını, JAKIM ihtiyatını ve Umm al-Qura'nın 1448 tarihini doğrulayamadık.

---

## 4) Fazlalar ve kafa karıştıranlar

1. **Aynı bilgi farklı adlarla görünüyor.** Widget "İftar", ana sayaç "Akşam" diyor. Öneri: Ramazan günlerinde (uygulamanın hicri ayı 9) Vakitler'in ana sayacı ve bildirim metni de "İftar"/"Sahur" desin.
2. **Hilal ayarı yanlış yerde.** Vakitler › Daha fazla › Hesap yöntemi'nde duruyor; Ramazan arayan biri bulamaz. Öneri: Ramazan kartının içine "Başlangıç: dün / bugün / yarın" seçimi.
3. **Türkiye'ye özel şeyler herkese görünüyor:**
   - Zamanlayıcı hedeflerinde 23 Nisan, 19 Mayıs, 30 Ağustos ve 29 Ekim bütün dillerde çıkıyor (`TimerScreen.kt:122-131`).
   - Fitre "240 TL" Diyanet esasındaki herkese, yani Endonezya dışındaki herkese gösteriliyor.
   - Kandil adları Türkçe kökenli ("Regaib Kandil").
   - "On bir ayın sultanı" gibi Türkçe deyimler Arapçaya bire bir çevrilmiş.
   - Kerahat ve ezani saat Diyanet yöntemindeki herkese görünüyor.
   - Öneri: milli günler yalnız TR bölgesinde ya da Türkçe arayüzde; fitre yerel tutar yoksa "tutarı yazın" alanı; kandil adlarının yerel karşılıkları (Laylat al-Raghaib, Shab-e-Miraj vb.) sonraki dil turunda.
4. **Müslüman olmayan kullanıcıya Ramazan gösteriliyor.** Zamanlayıcıdaki Ramazan ve bayram hedefleri Vakitler kapalıyken de herkese çıkıyor. Öneri: bunlar da `religious` süzgecine bağlansın. Takvimdeki gölge zaten bağlı.
5. **Aynı giriş birden çok yerde.** Tebrik kartları, dini günler ve halkalar ikişer üçer yerde. Ramazan'da yeni kare eklemek bu kalabalığı büyütür. Öneri: tek bir "Ramazan" kartı, yalnız Ramazan'da ve Şaban'ın son haftasında Vakitler'in üstünde. İçinde sayaç, imsakiye, başlangıç günü, hatim planı, son on gece, oruç işareti. Bayram sabahı bayram namazı ve tebrikle kapansın.
6. **"Kıldım" işaretleri.** Varsayılan açık (`track.inline`); yalnız vakit görmek isteyen için kalabalık. Öneri: yeni kurulumlarda kapalı başlasın ya da Ramazan kartındaki oruç işaretiyle birleşsin.
7. **İki imsakiye tasarımı.** WhatsApp'ta dolaşan görseller platforma göre farklı. Öneri: tek tasarım, üstünde yer, yöntem ve fıkıh adı.
8. **Fetvada taraf tutma riski.** Yüksek enlem, Kadir gecesinin tarihi ve teravih rekâtı konusunda hüküm vermeyelim. Çizgi şu olsun: seçenekler sunulur, "yerel caminize ya da kurumunuza danışın" denir.
9. **Yapılmamalı:** iftar menüsü, Ramazan dizileri, yapay zekâ sohbeti, yarışma ve ödül, bağış toplama. Bunları rakipler yapıyor ve şikâyet alıyor; sade konumumuza uymaz.

---

## 5) Güçlü yanlarımız ve nasıl anlatılır

| Güç | Rakipte durum | Anlatım (söz sayfası ile uyumlu) |
|---|---|---|
| Reklam yok, ücret yok, üyelik şart değil | Muslim Pro, Athan, umma reklamlı; Pillars 49,99 $/yıl; Athan Pro haftalık 3,99 $ | "Ezandan ve iftardan önce reklam yok. Hiçbir özellik ücretli değil." |
| Takip yok, konum telefonda | Muslim Pro etiketinde "konumla izleme"; incelenen 15 uygulamanın 7'si takip beyan ediyor (Pillars blogu) | "Konumunuz telefonunuzda kalır. Sizi izlemiyoruz." Rakip adı verilmez. |
| Widget, kilit ekranı, Live Activity, Apple Watch ve Wear OS ücretsiz | Al Quran Indonesia'da widget premium; Pillars'ta Watch premium | "İftar sayacı kilit ekranınızda ve saatinizde. Ücretsiz." |
| 14 hesap yöntemi, bölgeye göre varsayılan, Kemenag ihtiyatı, Hanefî ikindi | Çoğunda var, ama yorumlarda doğruluk şikâyeti | "Kendi ülkenizin takvimiyle: Diyanet, Kemenag, Karaçi…" (madde 1 yapılınca Umm al-Qura ve ISNA da). |
| Kur'an, hatim, dua, zekât ve kıble birlikte, hesapsız | Pillars'ta Kur'an ve zekât yok; Muslim Pro hesap ve reklam istiyor | "Pillars'ın sadeliği, Muslim Pro'nun içeriği" fikri, rakip adı geçmeden: "Hepsi tek uygulamada, hesapsız." |
| 19 dil, Latin rakam, yerel imsakiye başlıkları | Rakiplerde Urduca ve Bengalce yazı kalitesi şikâyeti var | Urduca, Bengalce ve Endonezce görsellerle gösterilsin. |
| Resmî Mekke yayını (KSA Qur'an TV) | Canlı yayınlar resmî olmayan uygulamalarda ve sık bozuluyor | "Mekke'den teravih, resmî yayından." |

Kural: her cümle mevcut ürün gerçeğine dayanmalı. "En doğru" gibi karşılaştırmalı iddialar kullanılmamalı.

---

## 6) Sosyal medya planı: 4 hafta (Ramazan 8 Şubat – 9 Mart 2027)

**Çerçeve:**
- Bumba Group hesapları kullanılır; Saat Tarih'in kendi hesabı yok.
- Haftada 3 paylaşım hedefi; reklam bütçesi yok.
- Telefonla çekilmiş sade ekran kayıtları. Kaynaklara göre cilasız içerik daha iyi gidiyor: https://www.arabnews.com/node/2636507
- Dil grupları:
  - A: tr, az
  - B: ar
  - C: id, ms (İngilizce altyazılı)
  - D: ur, bn, hi
  - E: en, fr, de (diaspora ve Müslüman olmayan çevre)
- Paylaşım saati: terâvihten sonra ya da sahurdan önce. TikTok'un kendi araştırması iftar öncesini öne çıkarıyor; iki saati de deneyin.

**Hazırlık (25 Ocak – 7 Şubat):**
- 15 sn'lik "Ramazan'a X gün" videosu: Instagram Reels, TikTok, YouTube Shorts; A, B, C.
- "Reklam yok, takip yok" tek görseli (söz sayfasından): Instagram, X, LinkedIn; bütün gruplar.
- "Camin mi, uygulaman mı?" 30 sn: vakitler neden farklı çıkar, yöntem nasıl seçilir. Reels ve Shorts; E, D.

**1. hafta (başlangıç):**
- "Ramazan hangi gün başladı?" karuseli: ülkeye göre 8 ya da 9 Şubat ve uygulamada nasıl ayarlanır. Instagram ve X; bütün gruplar.
- Kilit ekranında iftar sayacı ekran kaydı. TikTok ve Reels; A, C.
- Şehir imsakiye kartları (İstanbul, Cakarta, Karaçi, Dakka, Londra, Toronto), uygulamanın kendi görselinden. Instagram ve Facebook; ilgili grup.

**2. hafta (alışkanlık):**
- "Günde 20 sayfa = 30 günde hatim" kartı ve hatim planı ekranı. Reels ve Pinterest; bütün gruplar.
- "Oruç tutan iş arkadaşınız için 5 şey": CAIR, UCL ve LSE önerilerinden, kaynaklı, nötr dilde. LinkedIn ve Instagram; E.
- Sahur alarmı ve Android pil ayarı rehberi (30 sn). Shorts ve TikTok; C, D.

**3. hafta (derinleşme):**
- "Bu gece Mekke'den teravih" bağlantısı. Kâbe canlı sayfası tanıtılır, yayın içeriği bizim değil, kesit alınmaz. X ve Instagram Stories; B, A.
- Zikirmatik ve Apple Watch sahne videosu. TikTok; bütün gruplar.
- "İlk Ramazanım" 5 sayfalık karusel: kimler muaf, sahur, niyet, iftar. Instagram; E.

**4. hafta (son on gece ve bayram):**
- Son on gece kartı. Diyanet'e göre Kadir 26 Ramazan akşamı, diğer geleneklerde tek gecelerin hepsi; ülkeye göre tarih yazılır. Instagram ve X; bütün gruplar.
- Fitre ve zekât hesabı ekran kaydı ("tutarı kendi kurumunuzdan girin"). Reels; A, C, D.
- Bayram tebrik kartı: kullanıcı kartı kendi dilinde paylaşır, biz yalnız yeniden paylaşırız. Yarışma ve ödül yok. Bütün gruplar.

Ölçüm: yalnız platformların kendi istatistikleri ve Umami. Kişisel veri toplanmaz.

---

## 7) İlk 10 iş (sırayla)

1. **Bölge varsayılanları:**
   - Suudi Arabistan ve Yemen için Umm al-Qura. Körfez ülkeleri için Körfez, Kuveyt ve Katar yöntemleri.
   - Mısır, Libya ve Sudan için Mısır.
   - ABD ve Kanada için ISNA, Fransa için UOIF.
   - Rusya ve Orta Asya için Rusya ya da MWL (patron kararı).
   - Diyanet dışındaki varsayılanda Türkiye temkini uygulanmaz.
   - Yer: `prayer-calc.js`, Swift ve Kotlin karşılıkları, test verisi.
   - Kaynak doğrulaması her ülke için ayrı yapılmalı.
2. **Umm al-Qura'da Ramazan yatsısı +120 dk** (küçük, aynı PR).
3. **İmsak, akşam ve yatsı için dakika dakika düzeltme** (±30 dk). İmsakiye, widget, saat ve bildirim de bu değeri kullansın.
4. **Ramazan kartı** (yalnız Şaban'ın son haftası, Ramazan ve bayram sabahı):
   - iftar/sahur sayacı;
   - "Başlangıç: dün / bugün / yarın" (hicri ±1'i yazar);
   - imsakiye;
   - oruç işareti ve mazeret tek dokunuşla;
   - Ramazan'da ana sayaç ve bildirimde "İftar"/"Sahur" adı;
   - Tümü aramasına imsakiye, iftar, sahur ve Ramazan sözcükleri.
5. **Android sahur güvenilirliği:**
   - Ramazan öncesi tek ekranlık hazırlık: tam zamanlı alarm izni, pil kısıtından muafiyet isteği (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`; Play politikası yayından önce kontrol edilmeli) ve marka rehberi.
   - Sahur alarmı hazır ayarı (imsaktan 30/45/60 dk önce, görev seçimli).
6. **Uçtan uca cihaz testi:** Live Activity, Android kalıcı bildirim, Watch ve Wear OS'ta iftar → sahur geçişi, gece yarısı, 8 saat sınırı, ±1 hicri ayarı. İstanbul, Cakarta, Karaçi ve Riyad için. Rakiplerin düştüğü yer burası.
7. **Tek tasarımlı paylaşılabilir imsakiye:** iOS, Android ve site aynı görsel; yer, yöntem, fıkıh ve kurum adı yazılı; dikey; sitede hicri ayar dikkate alınır.
8. **Son on gece kartı ve teheccüd/seher alarmı:** ek vakitlerdeki hesap kullanılır; Kadir tarihi geleneğe göre; isteğe bağlı teravih işareti (8/20). Bağış ve ödül yok.
9. **Ramazan hatim planı:** başlangıç ve bayram arasına göre günlük cüz veya sayfa; geride kalınca kalan günlere yeniden dağıtılır; halkalarda ortak hatim öne çıkarılır.
10. **Türkiye'ye özel görünenleri ayıklama ve mağaza metinleri:**
    - Milli günler ve TL fitre yalnız TR'de; diğer yerlerde fitre için elle tutar alanı.
    - Zamanlayıcıdaki dini hedefler Vakitler'e bağlansın.
    - Ramazan mağaza görselleri ve metinleri ("Ramazan'ın her özelliği ücretsiz, reklamsız, takipsiz") 1.1 gönderimiyle.

Bu sıranın dışında kalanlar patrona sorulmalı: Medine yayını, Malayca/Özbekçe/Kazakça arayüz, Urduca ve Bengalce meal lisansı, Hintçede ve Batı dillerinde Vakitler'in tanıtımda sorulması, yüksek enlem kuralları (2027'de gerekmiyor).

**Doğrulanamayanlar:**
- Kemenag 1448 başlangıcı, JAKIM ihtiyatı, Umm al-Qura 1448 tarihi.
- Rakiplerin 2026 sosyal medya etkileşim sayıları; Instagram, TikTok ve X girişsiz okunamadı.
- iOS'ta uygulama kapalıyken ezan davranışı.
- Live Activity ve Watch'ta iftar sayacının cihazdaki davranışı.

Depoda bakılan dosyalar:
- /home/user/datetimehour/src/js/prayer-calc.js
- /home/user/datetimehour/mobile/android/app/src/main/kotlin/tr/bumba/time/Hijri.kt
- /home/user/datetimehour/mobile/android/app/src/main/kotlin/tr/bumba/time/AllScreen.kt
- /home/user/datetimehour/mobile/ios/App/Sources/AllView.swift
- /home/user/datetimehour/src/data/holidays.json

Kod ve depo değiştirilmedi.

---

# Ek: ham araştırmalar

## global

# Ramazan rakip analizi: büyük Müslüman uygulamaları (25 Aralık 2026)

Kapsam: Ramazan 2026 (19 Şubat – Mart 2026; Endonezya'da 1 Ramazan 19 Şubat, Kemenag isbat kararı). Mağaza sayıları bugün (25 Aralık 2026) mağaza sayfalarından okundu. Play sayıları ABD vitrininden alındı. "Doğrulanamadı" yazan yerleri kaynakta göremedim.

## 1) Uygulama tablosu

| Uygulama (geliştirici) | Güçlü olduğu bölge | İndirme / puan | Ücret modeli | Ramazan'a özel özellikler |
|---|---|---|---|---|
| **Muslim Pro** (Bitsmedia, Singapur) | Küresel; Endonezya, Malezya ve Batı'da çok güçlü | Play 100M+, 4,2★ (1,92M yorum). App Store ABD 4,7★ (~603K puan). Şirkete göre 180M+ indirme | Reklamlı + abonelik. Premium aylık 12,99 $ / yıllık 34,99 $; ayrıca "No Ads" paketleri var. Özelleştirilebilir widget Premium'da | Ramazan 2026 sürümü 17.0.1–17.0.2 (17 ve 24 Şubat): "Ramadan Companion" sekmesi (oruç bilgisi ve takibi), "Deen Mode" (sesli iftar sayacı, gece namazı için Wind-Down/Wake Up akıllı alarmı), yenilenen Ummah Pro topluluk akışı, kişisel hatim hedefleri, AiDeen yapay zekâ sohbeti, Qalbox videoları, ödüllü (bedel umre) fotoğraf kampanyası |
| **Athan** (IslamicFinder) | Küresel; ABD ve Güney Asya | Play 10M+, 4,9★ (335K). App Store 4,8★ (52K) | Reklamlı + abonelik (aylık 2,99 $, yıllık 17,99 $, reklam kaldırma 3,99 $) | İmsak/sahur/iftar takvimi, oruç ve günlük amel kaydı, rozetler ve seri, Ramazan'ın üç "aşere"si için ayrı ameller, sesli Ramazan duaları, Ramazan geri sayım kartı ve widget'ı, hilal gözlem bildirimi, zekât hesaplayıcı, hayız modu. 11.0.9 sürümünde (28 Kasım) Ramazan 2027 geri sayımı şimdiden var |
| **Pillars** (The Pillars Group, İngiltere) | İngiltere, Batı'daki genç Müslümanlar | Play 100K+ (bazı vitrinlerde 500K+), 4,7★. App Store 4,8★ (5,8K) | Reklamsız + abonelik (aylık 11,99 $, yıllık 49,99–59,99 $, aile planı). Apple Watch desteği Premium'da | Kaza oruç takibi, seriyi bozmayan hayız duraklatması, namaz takibi, kilit ekranı widget'ı. "Yakındaki caminin vakitleri" henüz "yakında". Bir sitede "Ramadan live tracker widget" anılıyor, mağaza sayfasında göremedim (doğrulanamadı) |
| **Muslim & Quran** (Islam, Quran, Muslim & Prayer Apps Pvt Ltd; eski adı "Quran Pro") | Güney Asya ve küresel | App Store 4,7★ (1,7K). Play sayısı doğrulanamadı | Reklamlı + abonelik (aylık 11,99 $, yıllık 29,99 $, ömür boyu 89,99 $) + bağış | Sahur/iftar, oruç ve kaza takibi, yazdırılabilir imsakiye, Ramazan tebrik kartları, saat komplikasyonu. **2.14 sürümü (9 Şubat 2026):** takvime bağlı hatim takibi ve uçuş numarasına göre uçakta namaz vakti ve kıble |
| **Quran.com / Quran for Android** (Quran Foundation, kâr amacı gütmüyor) | Küresel | Play 50M+, 4,7★ (614K) | Ücretsiz, reklamsız | Ramazan 2026 kampanya sayfası, okuma hedefleri (günlük ya da süreli), seri ve öğrenme planları ("Quran Growth Journey"). Planın gerisinde kalınca günlük okuma payı kendiliğinden ayarlanıyor. Mülk suresi Ramazan meydan okuması |
| **Muslim App** (Assistant App Teknoloji AŞ; eski adı "Muslim Assistant") | Türkiye, Orta Doğu, küresel | Play 10M+, 4,7★ (1,04M) | Reklamlı + uygulama içi satın alma | Ezan, çevrimdışı kıble, sesli Kur'an. Ramazan'a özel yenilikler doğrulanamadı |
| **Al-Moazin Lite** (Parfield) | Arap ülkeleri, Wear OS kullanıcıları | Play 10M+, 4,4★ (362K) | Reklamlı. Lisans alınırsa ya da reklama izin verilirse sabah uyandırma ve Cuma hatırlatması açılıyor | Wear OS'ta ezan. Veri güvenliği bölümünde "üçüncü tarafla veri paylaşımı yok" yazıyor. Ramazan'a özel yenilik doğrulanamadı |
| **AlMosaly** | Arap ülkeleri | Play 5M+, 4,7★ (934K) | Reklamlı + uygulama içi satın alma | Ayrıntı doğrulanamadı |
| **Prayer Now** (AppRocks) | Mısır ve Arap ülkeleri | Play 10M+, 4,7★ (1,51M) | Reklamlı + uygulama içi satın alma | Ayrıntı doğrulanamadı |
| **Salam App** (Salam Labs) | Batı'da küçük kitle | App Store 4,9★ (158) | Ücretsiz, reklamsız. Geliştirici "hiç veri toplanmıyor" beyan ediyor | Oruç hatırlatmaları, Ramazan geri sayım halkası, kilit ekranı widget'ı, Apple Watch'ta vakitler ve zikir sayacı |
| **Sajda** | Küresel | Doğrulanamadı | İlk günden reklamsız (kendi beyanı), uygulama içi satın alma | Mekke'den canlı yayın |
| **Umma / Ummah Pro** | — | "Umma Life" ayrı bir İslami sosyal ağ; mağaza sayfasında Ramazan özelliği yok. "Ummah Pro" Muslim Pro'nun içindeki topluluk bölümü | — | Ummah Pro Ramazan 2026 öncesinde yenilendi: tefekkür paylaşımı ve fotoğraf kampanyası |

Küçük ve yeni iOS uygulamaları (DhikrWall, Vaktim, Companion RafiQ, Athany, "Muslim: Ramadan 2026") **Live Activity ve Dynamic Island'da iftar/sahur geri sayımı** sunuyor. Büyük oyuncuların mağaza sayfalarında Live Activity hiç geçmiyor (Muslim Pro, Athan, Pillars, Muslim & Quran).

## 2) Ramazan'da öne çıkan özellikler

- **İmsakiye ve iftar/sahur sayacı:** Herkeste var, artık temel beklenti. Muslim Pro sayacı sesli yaptı (Deen Mode). Athan'da geri sayım kartı ve widget var. Muslim & Quran yazdırılabilir imsakiye veriyor. Övülen: net sayaç (Athan için unstar özeti). Şikâyet: vaktin camiden farklı çıkması (Ramadan Times'ta sahur 15 dakikadan fazla farklı; unstar'da beş ana şikâyetten biri).
- **Kilit ekranında Live Activity / Dynamic Island:** Yalnız küçük uygulamalarda var (DhikrWall, Vaktim, RafiQ, Athany). Athany'nin sürüm notları "Live Activity sayacı ve sahura geçişin doğruluğu" düzeltmesini anıyor; yani **iftardan sahura otomatik geçiş** hata çıkarabilen bir nokta. Büyüklerde boşluk.
- **Oruç ve kaza takibi:** Athan (rozet ve seri), Pillars (kaza oruç, hayız duraklatması seriyi korur), Muslim & Quran, Muslim Pro. Şikâyet: Athan'da kadın kullanıcı mazeretli günleri işaretleyemiyor ve rozetler açılmıyor (App Store yorumu).
- **Hatim planı ve okuma hedefi:** Muslim Pro (kişisel hatim hedefi), Muslim & Quran (Şubat 2026'da eklendi; daha önce kullanıcılar "kaldığım yer" istiyordu), Quran.com (gerisinde kalınca kendini ayarlayan plan). Quran.com ücretsiz, Muslim Pro'da bir kısmı Premium olabilir (doğrulanamadı).
- **Gece namazı, teravih, son on gece ve Kadir gecesi:** Muslim Pro'da gece namazına uyandıran akıllı alarm var. Athan'da üç aşereye bölünmüş amel listesi var. WeMuslim teravih ve teheccüd hatırlatıyor (Endonezya). **Son on geceye ya da Kadir gecesine ayrılmış bir uygulama modu bulamadım.** Bu alanı yardım kuruluşları dolduruyor: Islamic Relief "My Ten Nights", ICNA ve Muslim Aid son on gecede otomatik sadaka dağıtıyor.
- **Zekât, fitre ve sadaka:** Athan'da zekât hesaplayıcı var. Yerel fitre tutarı veren büyük uygulama göremedim (doğrulanamadı). Otomatik bağış akışı uygulamalarda değil, yardım kuruluşlarında.
- **Hilal gözlemi:** Athan'da hilal gözlem bildirimi var. Ramazan'ın başlangıcı ülkeden ülkeye değişiyor; Endonezya'da Kemenag ve Muhammadiyah ayrı ilan ediyor (tirto.id).
- **Dua ve sesli içerik:** Athan'da sesli Ramazan duaları, Muslim Pro'da Qalbox videoları ve "Athan Stories" benzeri kısa videolar.
- **Yapay zekâ:** Muslim Pro'da AiDeen sohbeti. Bir 5 yıldızlı yorum bile yapay zekâyla üretilmiş video ve sese itiraz ediyor (App Store).
- **Topluluk:** Muslim Pro'da Ummah Pro akışı ve ödüllü kampanya. Ayrı sosyal ağların (Umma Life) Ramazan'a özel bir çıkışı görünmüyor.
- **Seyahat:** Muslim & Quran uçuş numarasıyla uçakta vakit ve kıble veriyor (2026'da yeni).
- **Saat:** Pillars'ta Watch desteği Premium'da. Muslim & Quran'ın saat komplikasyonu yeni kadranlarda çalışmıyor (yorum). Muslim Pro'da bir kullanıcı Watch uygulamasının çalışmadığını yazmış (2025). Al-Moazin Wear OS'ta ezan çalıyor.

## 3) Kullanıcı şikâyetleri ve karşılanmamış ihtiyaçlar

1. **Dini uygulamada reklam.** Muslim Pro: "o kadar çok reklam var ki uygulamayı neredeyse kullanamıyorum" (App Store, Nisan 2025). Ezandan önce ya da sonra tam ekran video reklam ve ayetlerin yanında afiş anlatılıyor (unstar özeti). Trustpilot'ta "sürekli reklam spamı" yorumu var. Athan'da da "tek sevmediğim şey reklamlar; reklamsız sürüm ucuz ya da bedava olmalı" yorumu var. Athan'da Kur'an tilaveti sırasında uygulama donup kullanıcıyı reklama atıyor (yorum; geliştirici düzelteceğini yazmış).
2. **Önce bedavaydı, sonra ücretli oldu.** Pillars'ta "eskiden ücretsiz olan widget artık ödeme duvarının arkasında" (App Store). Tarteel'de agresif deneme sürümü → abonelik akışı (unstar).
3. **Gizlilik güvensizliği.** Muslim Pro'nun konum verisi 2020'de X-Mode aracılığıyla ABD Özel Harekât Komutanlığı'nın aldığı veri setine girdi (Vice). Şirket kişisel veri satmadığını, X-Mode'la anonim veri paylaştığını söyleyip bu ortaklıkları kesti (Al Jazeera). Bugün App Store gizlilik etiketinde hâlâ **"seni izlemek için kullanılan veri: Konum ve Kimlikler"** yazıyor. Muslim & Quran'da izleme amaçlı kimlik ve üçüncü taraf reklam verisi var. Unstar'a göre gizlilik korkusu ikinci büyük şikâyet teması.
4. **Vakit uyuşmazlığı.** Vakitler camiden ya da yerel takvimden farklı çıkıyor (yöntem ve Hanefî ikindi ayarı; unstar). Sahur vakti basılı takvimden 15 dakikadan fazla farklı (Ramadan Times yorumu). Mekke'de kıble ters gösterilmiş (Athan yorumu). Pillars "yerel caminin vakitlerini" çekmeyi vaat ediyor ama henüz yapmadı. **Karşılanmamış ihtiyaç: kişinin kendi camisine göre ayarlayabilmesi.**
5. **Android'de ezan ya da sahur uyarısının çalmaması.** Pil tasarrufu bildirimi öldürüyor; Muslim Pro, Pakdata, Mawaqit ve Masjidbox ayrı ayrı rehber yazmış (Huawei ve Samsung özellikle). Pillars'ta ayar doğru olduğu hâlde ezan sesli çalmıyor (yorum). Sahurda uyanamamak Ramazan'da en pahalı hata.
6. **Ezan ekranının Kur'an okumayı bölmesi.** Muslim & Quran'da tam ekran ezan ekranı elle kapatılıyor (yorum).
7. **Kadınlara özgü durumlar.** Mazeretli günlerin işaretlenememesi (Athan). Pillars ve Athan "hayız modu" ile buna cevap veriyor; olgunluk farkı var.
8. **Şişkinlik ve yavaşlık.** Muslim Pro'da özellik yığını ve yavaşlama (unstar). Athan 296,8 MB.
9. **Yerel ihtiyaçlar.** Endonezya'da Kemenag, NU ve Muhammadiyah takvimleri ayrışıyor ve resmî imsakiye Bimas Islam'dan dağıtılıyor (kabar24, tirto). Kullanıcı hangi takvime uyacağını seçmek istiyor. Kırsal kullanıcı camiyi haritada bulamıyor ve arama yarıçapını ayarlamak istiyor (Muslim Pro yorumu). Myanmar'da konum çalışmıyor (Pillars yorumu, ikincil kaynak).
10. **Son on gece ve Kadir gecesi.** Uygulamalarda ayrı bir deneyim yok. Bu ihtiyacı uygulama dışında yardım kuruluşlarının "on gece bağış" araçları karşılıyor.

## 4) İçgörüler (Saat Tarih için)

1. **"Reklamsız, ücretsiz, izlemesiz" bu kategoride sıradan bir slogan değil, en güçlü farklılaştırıcı.** En büyük oyuncunun (Muslim Pro, 100M+) gizlilik etiketinde bugün bile "konum izleme" var ve 2020 skandalı hâlâ yorumlarda anılıyor. Ödeme duvarına geçen özellikler (Pillars widget'ı) öfke yaratıyor. Öneri: Ramazan vitrininde ve mağaza görsellerinde "Ramazan'da ezan ya da iftar öncesinde reklam yok", "konumunuz telefonda kalır", "widget ve saat ücretsiz" somut cümlelerle söylensin. Bunlar mevcut ürün gerçeğine dayanıyor.
2. **Kilit ekranında iftar ve sahur sayacı büyüklerde yok; boşluk açık.** Saat Tarih'te Live Activity ve Android kalıcı bildiriminde zaten "İftar" ve "Sahur (imsak)" var. Rakiplerin sürüm notları gösteriyor ki zayıf nokta **iftardan sahura otomatik geçiş** ve sayaç doğruluğu (Athany). Ramazan 2027 öncesinde bu geçişi, gece yarısını, Android'de pil kısıtını ve Apple'ın 8 saatlik etkinlik sınırını sahurdan önce yenilemeyi uçtan uca test etmek, rakiplerin düştüğü yere düşmemek demek.
3. **Sahurda uyandırmak en kritik iş; Android'de güvenilirlik kanıtlanmalı.** Bütün büyük rakipler pil tasarrufu rehberi yazmak zorunda kalmış. Öneri: Ramazan'dan önce tek seferlik bir "sahur alarmı hazırlık" denetimi. Tam zamanlı alarm izni, pil kısıtından muafiyet ve marka rehberi (Samsung, Xiaomi, Huawei) tek ekranda gösterilsin. Sahur bildirimi değil gerçek **alarm** olarak kurulabilsin (Saat Tarih'te vakitte alarm altyapısı var).
4. **Kendini ayarlayan hatim planı 2026'nın en yaygın yeni özelliği.** Muslim Pro, Muslim & Quran (Şubat 2026) ve Quran.com hepsi bunu yaptı. Saat Tarih'te hatim kartı ve günlük ayet hedefi var. Eksik olan "Ramazan'da hatim": 1 Ramazan'dan bayrama gün sayısına göre günlük cüz ya da sayfa, geri kalınca kalan günlere yeniden dağıtma, isteyene teravihle eşleşen plan. Az iş, yüksek algı.
5. **Son on gece ve Kadir gecesi sahipsiz.** Hiçbir büyük uygulamada ayrı bir mod bulamadım; ihtiyacı yardım kuruluşları bağış otomasyonuyla dolduruyor. Saat Tarih için tarafsız ve ölçülü bir "Son on gece" kartı önerilebilir: tek gecelerin hatırlatması (21, 23, 25, 27, 29), Kadir gecesi duası (dua listesinde var), gece namazı ve teheccüd vakti (ek vakitlerde gece yarısı, teheccüd ve seher zaten hesaplanıyor), isteğe bağlı itikâf notu. Bağış toplamadan, yalnız hatırlatma ve içerik. Diyanet'te Kadir gecesi 26 Ramazan akşamı, başka geleneklerde tek gecelerin hepsi; bu yüzden ayar dile ve yere göre olmalı (global düşün).
6. **"Benim camim farklı vakit okuyor" en büyük memnuniyetsizliklerden.** Pillars bunu vaat edip yapmadı. Saat Tarih'te 14 yöntem, Hanefî ikindi ve bölgeye göre varsayılan yöntem var. Ramazan'da kritik olan **imsak ve akşam için dakika düzeltmesi** (ör. "camim imsakı 2 dk erken veriyor") ve imsakiyede bunun görünmesi. Kemenag'daki ihtiyat imsakı (−10 dk) benzeri yerel âdetler için genel bir "ihtiyat" ayarı da düşünülebilir.
7. **Ramazan'ın başlangıcı ülkeye göre değişiyor; uygulamaların çoğu bunu tek takvimle geçiştiriyor.** Athan hilal gözlem bildirimi veriyor. Endonezya'da üç ayrı takvim kaynağı var. Pakistan ve Hindistan'da bayram çoğu zaman bir gün sonra. Saat Tarih'te hicri takvim seçimi (Diyanet, Kemenag), ±1 gün kaydırma ve isbat akşamı bildirimi zaten var. Bunun Ramazan sayacında, imsakiyede ve "Ramazan yarın mı?" bildiriminde açıkça kullanılması gerekiyor. Bu, rakiplere göre gerçek bir küresel avantaj.
8. **Fitre ve zekâtta yerel tutar boşluğu.** Büyük uygulamalarda yalnız genel zekât hesaplayıcı var. Saat Tarih'te fitre şu an Türkiye (Diyanet TL) ve Endonezya (BAZNAS) için var. Ramazan 2027 öncesinde nüfusça büyük ülkelerin resmî fitre ilanları için yıllık bakım listesi çıkarılabilir: Malezya'da eyalet zekât kurumları, Pakistan'da Ruet-e-Hilal ya da Council of Islamic Ideology. Bu kurumlar ve tutarları doğrulanmadı, araştırma gerekir. Yoksa kişinin kendi tutarını yazabileceği alan olmalı.
9. **Kadın kullanıcıların ihtiyacı açıkça şikâyet ediliyor.** Mazeretli günler işaretlenemiyor, seri bozuluyor. Saat Tarih'te hayız ve nifas duraklatması ile kaza oruç sebebi var ve seri tutulmuyor (bu bir avantaj). Ramazan ekranında "bugün oruçlu değilim (mazeret)" seçeneğinin tek dokunuşla durması ve kaza listesine kendiliğinden eklenmesi bu şikâyeti doğrudan karşılar.
10. **Fazlası kafa karıştırır: rakiplerin şişmesi bir uyarı.** Muslim Pro'da yapay zekâ sohbeti, video platformu, topluluk ve kampanya bir arada; yorumlarda yavaşlık ve yapay zekâ içeriğine itiraz var. Saat Tarih için ders: Ramazan özellikleri tek bir "Ramazan" kartında toplansın, yalnız Ramazan'da görünsün ve bayramda kaybolsun. Yeni sekme ya da kalıcı kare eklenmesin. Bu, 25 Aralık sadeleştirmesiyle de uyumlu.
11. **Uçakta ve yolda oruç yeni bir ilgi alanı.** Muslim & Quran uçuş numarasıyla vakit veriyor. Saat Tarih'te bu yok; düşük öncelikli bir fikir olarak not edilebilir (yolculukta iftar: bulunulan yerin akşamı).

## 5) Kaynaklar

- Muslim Pro App Store: https://apps.apple.com/us/app/muslim-pro-quran-athan-prayer/id388389451
- Muslim Pro Ramazan 2026 basın bülteni (12.02.2026): https://natlawreview.com/press-releases/ramadan-2026-muslim-pro-launches-ramadan-re-charge-support-sustained-faith
- Muslim Pro Play: https://play.google.com/store/apps/details?id=com.bitsmedia.android.muslimpro&hl=en&gl=US
- Athan App Store: https://apps.apple.com/app/id505858403
- Athan Play: https://play.google.com/store/apps/details?id=com.athan&hl=en&gl=US
- Pillars App Store: https://apps.apple.com/us/app/-/id1559086853
- Pillars Play: https://play.google.com/store/apps/details?id=com.pillars.pillars&hl=en&gl=US
- Muslim & Quran App Store: https://apps.apple.com/us/app/muslim-quran-ramadan-2026/id1508575206
- Quran for Android Play: https://play.google.com/store/apps/details?id=com.quran.labs.androidquran&hl=en&gl=US
- Quran.com okuma serisi ve hedefleri: https://quran.com/explore/quran-reading-streaks
- Quran Foundation yıl özeti: https://quran.foundation/year-in-review
- Quran.com Ramazan 2026: https://quran.com/id/ramadan2026
- Muslim App (eski Muslim Assistant) Play: https://play.google.com/store/apps/details?id=com.hundred.qibla&hl=en&gl=US
- Al-Moazin Lite Play: https://play.google.com/store/apps/details?id=com.parfield.prayers.lite&hl=en&gl=US
- AlMosaly Play: https://play.google.com/store/apps/details?id=com.moslay&hl=en&gl=US
- Prayer Now Play: https://play.google.com/store/apps/details?id=com.AppRocks.now.prayer&hl=en&gl=US
- Salam App: https://apps.apple.com/app/id1629159763
- Sajda: https://apps.apple.com/app/id517254891
- Umma Life: https://apps.apple.com/app/id6445799081
- Live Activity kullanan küçük uygulamalar: https://apps.apple.com/app/id6755687933 (DhikrWall), https://apps.apple.com/us/app/id6756884187 (Vaktim), https://apps.apple.com/app/id6743010247 (Companion RafiQ), https://apps.apple.com/us/app/athany/id6759268337 (Athany), https://apps.apple.com/us/app/-/id1137963102
- Muslim Pro konum verisi: https://www.vice.com/en/article/muslim-apps-location-data-military-xmode ve https://www.aljazeera.com/news/2020/11/18/muslim-pro-app-denies-selling-user-data-to-us-military
- Şikâyet temaları özeti (unstar, 2026): https://unstar.app/blog/muslim-pro-quran-majeed-athan-pillars-tarteel-quran-prayer-apps-ranked-2026
- Muslim Pro Trustpilot: https://www.trustpilot.com/review/app.muslimpro.com
- Android'de ezan ve pil sorunu: https://support.muslimpro.com/hc/en-us/articles/360040773471-Android-Battery-Settings-for-Adhan-Feature ve https://pakdata.com/fix_adhan_notification ve https://help.mawaqit.net/en/articles/12230364-troubleshooting-the-adhan-on-android-phones
- Ramadan Times (Pakistan) yorumları: https://apps.apple.com/us/app/-/id449424892
- Endonezya Ramazan uygulamaları: https://www.goodnewsfromindonesia.id/2026/02/23/aplikasi-pengingat-buka-puasa ve https://kabar24.bisnis.com/read/20260220/79/1954352/cek-jadwal-imsakiyah-seluruh-kotakabupaten-se-indonesia-selama-ramadan-2026 ve https://tirto.id/kapan-muhammadiyah-puasa-2026-cek-link-download-jadwal-imsakiyah-hqXm
- Son on gece bağış araçları: https://irusa.org/islamic-giving/laylat-al-qadr ve https://www.muslimaid.org/media-centre/blog/the-last-10-days-of-ramadan/ ve https://www.icnareliefcanada.ca/?p=9224

**Doğrulanamayanlar:**
- TechCabal (403), Adjust Ramazan raporu (429) ve Dhaka Tribune (403) sayfaları açılmadı.
- Sensor Tower ya da Similarweb indirme artışı rakamları giriş istiyor.
- Ummah Pro, Muslim App ve Al-Moazin'in 2026 Ramazan yenilikleri görülemedi.
- Pillars'ın "Ramadan live tracker widget"ı mağaza sayfasında yok.
- Athan sürüm notundaki "iPhone Duo" ifadesi mağaza sayfasındaki gibi aktarıldı; doğrulanmadı.
- Sosyal medya (video ve görsel paylaşımları) bu ajanın kapsamında taranmadı.

---

## asya

# Güney ve Güneydoğu Asya'da Ramazan uygulamaları: rakip analizi (Endonezya, Malezya, Singapur, Pakistan, Bangladeş, Hindistan)

Tarih: 25 Aralık 2026. Sıradaki Ramazan 1448'dir; Şubat 2027'nin ilk yarısında başlar. Bangladeş İslam Vakfı'nın takvimi Dakka için ilk günü 9 Şubat veriyor; bu bilgi yalnız arama özetinden geliyor, jagonews24 sayfası 403 verdi ve okunamadı.

Play Store sayıları 25 Aralık 2026'da play.google.com'dan curl ile alındı (hl=en, gl=US). Bazı içerikler (Kontan, Bisnis, Jagonews) 403 verdi; bunlardan gelen bilgiler "arama özeti" diye işaretlendi.

---

## 1) Uygulama tablosu

| Uygulama | Bölge / kitle | İndirme, puan (Play, aksi yazmıyorsa) | Ücret modeli | Ramazan'a özel özellikler |
|---|---|---|---|---|
| **Muslim Pro** (Bitsmedia, Singapur) | Küresel; en güçlü olduğu yer Endonezya ve Malezya | 100M+, 4,2★, 1,92M yorum. App Store ABD'de 4,7★ (~603 bin) | Ücretsiz, reklamlı. Premium ABD'de 12,99 $/ay, 34,99 $/yıl | İmsak ve iftar bildirimi, oruç ve namaz takibi (seri), "Ramadan Companion" sekmesi, "Deen Mode" (sesli iftar, kıyam ve fecir geri sayımı), "Journal" ve Ramazan sonunda kişisel özet. Endonezya'ya özel "40 Days of Deen" kampanyası, ödülü umre paketi |
| **Al Quran Indonesia** (PT Dalfindo Pustaka Digital) | Endonezya | 50M+, 4,8★, 3,66M yorum | Reklam + premium | İmsakiye ve ezan alarmı, imsakiye takvimi, Kemenag meali. **Ana ekran widget'ı yalnız premium**. Tamamen çevrimdışı çalışır |
| Prayer Times, Adhan, Qibla (aynı geliştirici) | Endonezya | 5M+, 4,9★, 331 bin | Reklam + uygulama içi satın alma | Vakitler, kıble |
| **umma** (com.muslim.android) | Endonezya | 10M+, 4,6★, 177 bin | Reklam + premium | Konuma göre imsak çizelgesi, geri sayım, topluluk akışı (fotoğraf, video paylaşımı). Ramazan programı "Rummah"; 2019'da 2,5M indirme vardı |
| **NU Online Super App** (Nahdlatul Ulama) | Endonezya | 1M+, 4,9★, 34,4 bin | **Reklamsız**, ücretsiz | İmsak, duha ve şuruk vakitleri, sünnet oruçlu takvim, tahlil, dualar. Resmî imsakiyeye erişim burada anılıyor |
| **Pusaka** (Kemenag) | Endonezya | App Store'da var | Ücretsiz | Kemenag'ın "süper uygulaması"; içinde imsakiye olduğu **doğrulanamadı**. Resmî imsakiye bimasislam.kemenag.go.id/jadwalimsakiyah adresinde |
| **Wemu / WeMuslim** (Fyxtech HK) | Endonezya, Malezya | 100M+, **3,8★**, 759 bin | Reklam + uygulama içi satın alma | İftar geri sayımı, iftar duası, teravih ve teheccüd hatırlatıcısı |
| Kodelokus Prayer Times | Endonezya | 5M+, 4,5★, 197 bin | Reklam + uygulama içi satın alma | Vakitler, imsak |
| **Waktu Solat Malaysia – JAKIM** (AMG Studio, resmî değil) | Malezya | 1M+, 4,7★, 19,2 bin | Reklamlı | JAKIM e-Solat bölge (zon) verisi, dualar |
| Solat Malaysia 2027 (JND IT) | Malezya | App Store'da 1 puan | Ücretsiz | JAKIM verisi, 80+ zon, çevrimdışı. Listede Ramazan geçmiyor |
| JAKIM e-Solat | Malezya | Resmî kaynak web'de (e-solat.gov.my). **JAKIM'in kendi mağaza uygulaması doğrulanamadı** | — | Zon zon resmî vakit |
| **Quran Majeed** (PakData, Pakistan) | Pakistan, küresel | 10M+, 4,8★, 1,13M | Reklam + uygulama içi satın alma | Vakit, kıble, ezan |
| **Ramadan Times** (PakData) | Pakistan | 100 bin+, **3,7★** | Reklam + uygulama içi satın alma | Sehri ve iftar geri sayımı, aylık çizelge, birden çok hesap yöntemi |
| **Islam360** | Pakistan, Hindistan (Urduca) | 10M+, 4,5★, 290 bin | Reklam + uygulama içi satın alma | Urduca tefsir ve meal; Ramazan'a özel özellik listede görünmedi |
| **Prayer Times – Qibla & Namaz** (Dawat-e-Islami) | Pakistan, Hindistan | 5M+, 4,6★, 156 bin | Reklamsız, bağışla | **Hanefî ve Şafiî için ayrı ezan vakti listeleri**, WhatsApp'ta paylaşım, tesbih |
| The Ruet (Bilim ve Teknoloji Bakanlığı, 2019) | Pakistan | — | Ücretsiz | Ay evresi, hicri takvim. Hâlâ bakım görüp görmediği doğrulanamadı |
| **Muslim Bangla** (TopOfStack) | Bangladeş | 5M+, 4,9★, 149 bin | Reklamlı | Bengalce Kur'an, hadis, dua, sehri ve iftar |
| **Muslims Day** (Kahf) | Bangladeş | 5M+, 4,8★, 132 bin | Reklam + uygulama içi satın alma | Suhur, imsak ve iftar vakitleri, geri sayım |
| Deen (com.deenislamic) | Bangladeş | 500 bin+, 4,5★ | Uygulama içi satın alma | — |
| Mahe Ramadan, Finix Ramadan Calendar, "Ramadan ۞" | Bangladeş | App Store; küçük | Ücretsiz | İslam Vakfı verisiyle ilçe ilçe sehri ve iftar; bazılarının son güncellemesi 2021 |
| **Athan** (IslamicFinder) | Hindistan, küresel | 10M+, 4,9★, 335 bin | Reklam + uygulama içi satın alma | İftar öncesi bildirim, ünlü camilerden ezan |
| **Pillars** (İngiltere) | Küresel | 500 bin+, 4,7★ | **"No ads, ever"** | Namaz takibi, widget |

Hindistan için mağazada öne çıkan, Hindistan'a özgü bir Ramazan uygulaması bulunamadı. Hintliler çoğunlukla küresel uygulamaları (Muslim Pro, Athan, Islam360) ve haber sitelerinin şehir şehir sehri ve iftar tablolarını (Oneindia, Hans India, NewsBytes) kullanıyor. Bu, haberlerden çıkarılan bir sonuçtur; indirme verisiyle doğrulanamadı.

---

## 2) Ramazan'da öne çıkan özellikler

1. **İmsak (sahur) ve iftar geri sayımı ve bildirimi.** Hepsinde var: Muslim Pro, umma, Wemu, Muslim Muna, Kahf, Ramadan Times. Ücretsiz. Muslim Pro bunu sesli "Deen Mode"a çevirdi.
2. **Resmî takvime bağlılık.** Kullanıcı resmî kurumu görmek istiyor:
   - Endonezya'da Kemenag. Al Quran Indonesia'nın imsak verisinin Kemenag'dan geldiği haberde yazıyor (GNFI).
   - Malezya'da JAKIM e-Solat zonları (Waktu Solat Malaysia, Solat Malaysia).
   - Bangladeş'te İslam Vakfı ("Ramadan ۞" App Store listesi).

   Yorumlarda "otantiklik" övülüyor. Waktu Solat Malaysia'da bir kullanıcı: "I can rest assured with the authenticity".
3. **Fıkha göre vakit.**
   - Pakistan'da Hanefî ve Caferî tablolar ayrı yayımlanıyor. Karaçi, 9 Mart 2026: Hanefî iftar 18:39, Caferî 18:52 (Dawn). TechJuice ayrıca ±1 dk ihtiyat ekliyor.
   - Dawat-e-Islami uygulaması Hanefî ve Şafiî için ayrı liste veriyor.
   - Oneindia Hyderabad tablosu Caferî için 10 dk düzeltme notu düşüyor.
4. **Oruç ve ibadet takibi, seri, Ramazan özeti.** Muslim Pro'da (Journal, kişisel özet) ve Muslim Pro Indonesia kampanyasında (40 gün, umre ödüllü yarışma) var. Takip ücretsiz, bazı içerikler premium.
5. **Teravih ve teheccüd hatırlatıcısı.** Wemu'da var. Rekât sayısına göre ayar sunan bir uygulama **bulunamadı**. Endonezya'da 11 rekât (8+3) ve 23 rekât (20+3, NU) birlikte yaşıyor (detikJatim, NU Online).
6. **Topluluk.** Muslim Pro'da "Ummah Pro" (dua isteme, paylaşım), umma'da sosyal akış. Bukber (birlikte iftar) planlamasına yönelik bir özellik **hiçbir uygulamada görülmedi**.
7. **Paylaşım.** Dawat-e-Islami uygulaması bağlantıyı WhatsApp'ta paylaştırıyor. Hazır imsakiye görselini WhatsApp'a gönderen bir uygulama özelliği **doğrulanamadı**. Haber siteleri ve Kemenag PDF ve görsel imsakiye dağıtıyor (Bimas Islam indirme sayfası; detik ve Kompas TV haberleri).
8. **Widget.** Pillars ücretsiz veriyor. Al Quran Indonesia'da widget **yalnız premium**. Muslim Pro'da bir App Store yorumu "unable to make widgets on iPhone or a working app on an Apple Watch" diyor.

---

## 3) Kullanıcı şikâyetleri ve karşılanmamış ihtiyaçlar

**Reklam yükü (en sık şikâyet):**
- umma (Play): "You'll be served a full screen ad the moment you open the app … Each ad needs at least 10 seconds to close … it even stacks". Başka bir yorumda Kur'an okurken "distracting ads" ve şikâyet adresinin çalışmadığı yazıyor.
- Muslim Pro (Play): "an Ad inside a circle that was covering up part of my prayer times … I had no choice but to watch three ads in a row". Bir başkası: "recurrent temu commercial or other inappropriate ads … in a religious app".
- Muslim Pro (App Store ABD): "so many ads I barely can use the app anymore".
- Waktu Solat Malaysia (Play): "Pls remove inapropriate adds"; bir kullanıcı "No ads"a para ödeyeceğini yazıyor.

**Ücret verip yine sorun yaşamak:**
- umma: 3 aylık premium alındığı halde ezan "automatically turned on … unable to turn it off" ve geri bildirim gönderilemiyor.
- Muslim Pro: ömür boyu üyelik alındığı halde reklam görülüyor (islamtics özetinde; bu kaynak rakip blog, dikkatli okunmalı). Satın alma başka telefona taşınamıyor (Play yorumu).

**Ayarların kaybolması ve güvenilmezlik:**
- Muslim Pro: "can not get my settings to stay as chosen … call to prayer defaults to selections I did not make".
- Waktu Solat Malaysia: açılışta gecikme, bölge seçimi yavaş; "Manual location setting is totally outdated". Seyahatte otomatik bölge isteniyor.

**Ramazan'a özel eksikler (Pakistan):**
- Ramadan Times (Play): "You cannot adjust Tahajjud, Sehri, Aftar timings in single minutes rather … +/- five minutes and/or 1 hour"; ayarlanan saat ana ekranda görünmüyor, teheccüd vakti yok, uygulama donuyor. Başka bir kullanıcı: "plz add seher iftar time Adjustment and select Azan from Phone"; "wedget not work proper".
- Ramadan Times (App Store): sehri vakti "off by more than 15 minutes" ve "need to refer with your local imsakiye". Kullanıcı uygulamayı yerel resmî çizelgeyle karşılaştırıyor.

**Dil ve yazı:**
- Islam360: koyu temada sure adları okunmuyor; tercih edilen meal seslendirmesi seçilemiyor.
- Dawat-e-Islami: "Urdu or Arabic font appears quite strange", tesbih metninin karakter sınırı dar.
- Bengalce tarafta övgü içerikte: Muslim Bangla'da Mufti Taqi Usmani tefsirinin akıcı Bengalcesi.

**Gizlilik ve güven:**
- Muslim Pro, 2020'de konum verisini X-Mode'a aktardığı (bu veri ABD ordusuyla bağlantılı yüklenicilere ulaştı) haberleriyle sarsıldı. Şirket doğrudan satışı reddetti ve ilişkiyi kesti; İngiltere'de hukuki bildirim yapıldı (Vice/Motherboard, Al Jazeera, Middle East Eye). Endonezya basını bunu hâlâ hatırlatıyor (Gizmologi).
- Dawat-e-Islami: kartla bağış yaptıktan sonra dolandırıcıların aradığı söyleniyor; **Easypaisa ve JazzCash** gibi mobil cüzdan isteniyor.

**Karşılanmamış ihtiyaçlar (bulgulardan çıkarım):**
- Dakika dakika ihtiyat ayarı.
- Resmî kurum (Kemenag, JAKIM, İslam Vakfı) ile hesap arasındaki farkın açıkça gösterilmesi.
- Rekât seçimli teravih takibi.
- Bukber planlama.
- Paylaşılabilir imsakiye görseli.
- Ücretsiz widget.
- Hilal ilanına göre Ramazan başlangıcını kaydırma. Endonezya'da 2026'da Muhammadiyah 18 Şubat'ta, hükümet 19 Şubat'ta başladı (Bisnis, Metro TV). Pakistan'da 2026'da Ruet-e-Hilal tek tarihte birleşti, ama İslamabad ve Lahor bölge komiteleri hilali göremedi (Geo, Arab News).

---

## 4) İçgörüler (Saat Tarih için)

1. **Reklamsızlık en güçlü vaadimiz.** Pazar liderlerinin (Muslim Pro, umma, Wemu) en sık yorum konusu, namaz ekranını kapatan, 10 saniye kapanmayan, uygunsuz reklamlar. Reklamsız NU Online (4,9★) ve "No ads, ever" diyen Pillars (4,7★) puanda öne çıkıyor. Wemu ise 100M indirmeye rağmen 3,8★'de. Ramazan mağaza görsellerinde ve tanıtım metninde "vakit ekranında reklam yok, takip yok" vurgulanmalı. Muslim Pro'nun 2020 konum verisi olayı bölgede hâlâ anılıyor, bu yüzden "konum telefonda kalır" bölgesel bir farktır.
2. **"Resmî takvim" etiketi güven yaratır.** Kullanıcı Kemenag, JAKIM ve İslam Vakfı çizelgeleriyle karşılaştırıp 15 dk sapmayı 1★ ile cezalandırıyor. Kemenag yöntemi zaten bizde var.
   - Malezya'da JAKIM'in zon çizelgesi (e-solat.gov.my) ve Bangladeş'te İslam Vakfı'nın ilçe tabloları için en azından vakit ekranında "resmî çizelgeyle fark ±N dk" notu ya da bağlantısı düşünülmeli.
   - Yöntem adı kullanıcının dilinde ve kurum adıyla görünmeli ("Kemenag RI", "JAKIM").
3. **Fıkıh seçimi Ramazan'da görünür olmalı.**
   - Pakistan ve Hindistan'da gazeteler Hanefî ve Caferî sehri ve iftarı yan yana yayımlıyor (iftarda ~10–13 dk fark).
   - Dawat-e-Islami Hanefî ve Şafiî listesini ayrı veriyor.
   - Bizde Hanefî ikindi ve Caferî yöntemi var. İmsakiye ve iftar sayacında hangi fıkhın kullanıldığı yazmalı, ikinci fıkhın vaktini gösterme seçeneği olmalı.
   - Ramadan Times'ın en çok şikâyet aldığı konu, ihtiyatın yalnız 5 dk adımla ayarlanabilmesi. **Dakika dakika sehri ve iftar ihtiyatı** ucuz ve fark yaratan bir özellik.
4. **Hilal belirsizliği gerçek bir kullanıcı sorunu.** Endonezya'da Muhammadiyah, NU ve hükümet farklı günlerde başlayabiliyor; Pakistan'da merkez ile bölge komiteleri ayrışabiliyor; Hindistan'da ve Bangladeş'te bayram çoğu zaman bir gün sonra.
   - Bizdeki hicri ±1 gün ayarı Ramazan ekranında öne çıkarılmalı: "Ramazan'ı hangi gün başlattınız? Dün / bugün / yarın".
   - Kemenag isbat akşamı bildirimimiz Pakistan için de genelleştirilebilir: "29 Şaban akşamı: Ruet-e-Hilal ilanı bekleniyor". Hiçbir uygulamada bunu görmedik.
5. **Ücretsiz widget ve kilit ekranı bir silah.** Al Quran Indonesia (50M+) widget'ı premium'a koyuyor; Muslim Pro iPhone widget'ı ve Apple Watch'ı için şikâyet alıyor. Ramazan'da kilit ekranında ve Dynamic Island'da iftar sayacını, ana ekranda imsakiye widget'ını ücretsiz vermek bölgede doğrudan bir fark. Bunlar bizde zaten var; mağaza sayfasında söylenmeli.
6. **Paylaşılabilir imsakiye görseli.** Bölgede imsakiye resmî kurumlardan ve haber sitelerinden PDF ve görsel olarak dağılıyor, kullanıcı bunu WhatsApp gruplarında taşıyor.
   - Uygulamalarda "kendi şehrin için tek dokunuşla imsakiye görseli" özelliği **görülmedi**. Bizdeki imsakiye görseli Urduca, Bengalce ve Endonezce, Latin rakamlı, WhatsApp'a uygun dikey boyutta hazırlanırsa güçlü bir yayılma aracı olur.
   - Görsele şehir, fıkıh ve kurum adı yazılmalı.
7. **Teravih rekât seçimi ve oruç kazası.** Endonezya'da 11 ve 23 rekât birlikte yaşıyor. Teravih takibi "8 / 20" seçimiyle sunulursa kimse dışlanmaz. Muslim Pro'nun 40 günlük kampanyası, Ramazan boyu süren yumuşak bir günlük ve özetin bölgede tuttuğunu gösteriyor. Bizde seri ve rozet bilerek yok; bunun yerine **Ramazan sonu kişisel özet** (kaç gün oruç, teravih, hatim ilerlemesi), cihazda kalarak, uygun bir alternatif.
8. **Sahur uyandırma bir kültür.** Endonezya'da patrol sahur (kentongan, davul) yaşıyor; haberlerde Alarmy tarzı "zorlu" sahur alarmları öneriliyor (Liputan6, detik).
   - Bizdeki görevli alarmların (matematik, sallama) "Sahur alarmı" hazır ayarıyla imsaktan N dk önceye bağlanması bölgeye uygun.
   - "Ailecek uyanma" (grup üyesine sahur hatırlatması) bizdeki Gruplar altyapısıyla yapılabilir. Pazarda bulunamadı.
9. **Bukber (birlikte iftar) boşluğu.** Hiçbir uygulamada iftar daveti yok. Bizde Gruplar, toplantı oylaması ve ortak geri sayım var. "Birlikte iftar: tarih ve yer oylaması + gruba iftar sayacı" Endonezya ve Malezya için özgün bir özellik olur. Üyelik gerektirir; mevcut kurala uygun.
10. **Dil kalitesi bir puan konusu.** Urduca yazı tipi tuhaflığı (Dawat-e-Islami) ve koyu temada okunmayan Urduca (Islam360) şikâyet ediliyor; Bengalce'de akıcı tefsir övülüyor. Urduca için Nastaliq destekli yazı tipi ve koyu tema karşıtlığı denetlenmeli. Bengalce metinlerimiz makine destekli ve gözden geçirilmedi; Ramazan öncesi en azından imsakiye, iftar ve sehri terimlerinin (সাহরি, ইফতার) yerel bir göz tarafından kontrolü önerilir.

---

## 5) Kaynaklar

**Mağaza sayfaları:**
- Muslim Pro App Store: https://apps.apple.com/us/app/muslim-pro-quran-prayer-times/id388389451
- Muslim Pro Play: https://play.google.com/store/apps/details?id=com.bitsmedia.android.muslimpro
- Al Quran Indonesia: https://play.google.com/store/apps/details?id=com.andi.alquran.id
- PT Dalfindo Prayer Times: https://play.google.com/store/apps/details?id=com.andi.waktusholatdankiblat
- umma: https://play.google.com/store/apps/details?id=com.muslim.android
- NU Online: https://play.google.com/store/apps/details?id=id.or.nu.app
- Pusaka: https://apps.apple.com/app/id6443819441
- Wemu: https://play.google.com/store/apps/details?id=com.fyxtech.muslim
- Kodelokus: https://play.google.com/store/apps/details?id=com.kodelokus.prayertime
- Waktu Solat Malaysia – JAKIM: https://play.google.com/store/apps/details?id=amgstudio.waktusolatmalaysia
- Solat Malaysia 2027: https://apps.apple.com/app/id1016446346
- Quran Majeed: https://play.google.com/store/apps/details?id=com.pakdata.QuranMajeed
- Ramadan Times (Play): https://play.google.com/store/apps/details?id=com.pakdata.RamadanTimes
- Ramadan Times (App Store): https://apps.apple.com/us/app/ramadan-times/id449424892
- Islam360: https://play.google.com/store/apps/details?id=com.islam360
- Dawat-e-Islami Prayer Times: https://play.google.com/store/apps/details?id=com.dawateislami.namaz
- Muslim Bangla: https://play.google.com/store/apps/details?id=com.tos.namajtime
- Muslims Day (Kahf): https://play.google.com/store/apps/details?id=theoaktroop.appoframadan
- Deen: https://play.google.com/store/apps/details?id=com.deenislamic
- Bangladeş "Ramadan ۞": https://apps.apple.com/cz/app/ramadan/id1388468603
- Mahe Ramadan: https://apps.apple.com/us/app/id1508990104
- Athan: https://play.google.com/store/apps/details?id=com.athan
- Pillars: https://play.google.com/store/apps/details?id=com.pillars.pillars
- Islamic Muna: https://play.google.com/store/apps/details?id=com.muslimramadantech.quranpro.prayertimes

**Basın ve diğer:**
- Muslim Pro 40 Days of Deen: https://teknologi.bisnis.com/read/20250212/84/1839012/jelang-ramadan-muslim-pro-luncurkan-40-days-of-deen
- Muslim Pro 40 Days of Deen: https://momsmoney.kontan.co.id/news/muslim-pro-luncurkan-40-days-of-deen-dukung-perjalanan-spiritual-pengguna-di-ramadan
- Muslim Pro Indonesia, Ramazan'da kullanımın iki katına çıkması ve ~40M indirme (arama özeti; sayfa 403): https://industri.kontan.co.id/news/pengguna-aplikasi-muslim-pro-naik-dua-kali-lipat-saat-ramadan
- Muslim Pro Indonesia 2026 hedefi 50M (arama özeti; sayfa 403): https://teknologi.bisnis.com/read/20260205/84/1949926/muslim-pro-bidik-lebih-dari-50-juta-pengguna-di-indonesia-pada-2026
- GNFI uygulama listesi (Kemenag verisi): https://www.goodnewsfromindonesia.id/2026/02/23/aplikasi-pengingat-buka-puasa
- Umma'nın Ramazan özellikleri: https://www.liputan6.com/islami/read/4940586/daftar-aplikasi-ini-dapat-bantu-kamu-beribadah-makin-khusyuk-selama-ramadhan
- Umma, 2019 indirme sayısı: https://teknologi.bisnis.com/read/20190502/266/917979/pakai-aplikasi-umma-tiap-ibadah-dapat-100-poin
- Muslim Pro gizlilik olayı (Vice): https://www.vice.com/en/article/muslim-pro-location-data-military-xmode
- Muslim Pro gizlilik olayı (Al Jazeera): https://www.aljazeera.com/news/2020/11/18/muslim-pro-app-denies-selling-user-data-to-us-military
- Muslim Pro gizlilik olayı (Middle East Eye): https://www.middleeasteye.net/news/uk-muslim-pro-data-sharing-couple-legal-action
- Endonezya 2026 başlangıç farkı: https://kabar24.bisnis.com/read/20260217/15/1953467/awal-puasa-2026-muhammadiyah-dimulai-besok-pemerintah-19-februari
- Kemenag imsakiye indirme haberi: https://news.detik.com/berita/d-8302956/link-download-jadwal-imsakiyah-ramadan-2026-resmi-kemenag-cek-di-sini/amp
- Teravih 11 ve 23 rekât: https://www.detik.com/jatim/berita/d-8362864/perbedaan-sholat-tarawih-11-dan-23-rakaat
- Patrol sahur: https://tirto.id/jejak-sejarah-patrol-sahur-dari-andalusia-hingga-nusantara-g8Ts
- Sahur alarmı önerileri: https://www.liputan6.com/islami/read/6279572/download-alarm-sahur
- Pakistan hilal 2026: https://www.geo.tv/latest/651593-live-ruet-e-hilal-committee-meeting-underway-for-ramadan-2026-moon-sighting
- Pakistan hilal 2026: https://www.arabnews.pk/node/2633527
- The Ruet uygulaması: https://en.dailypakistan.com.pk/pakistan/the-ruet-pakistan-launches-mobile-app-for-moon-sightings/
- Karaçi Hanefî ve Caferî vakitleri: https://www.dawn.com/news/1980078/iftar-sehri-timings-for-ramazan-1920
- Karaçi Hanefî ve Caferî vakitleri: https://www.techjuice.pk/karachi-iftar-time-today-30th-ramadan-20-march-2026/
- Hyderabad tablosu (Caferî notu): https://www.oneindia.com/hyderabad/hyderabad-sehri-iftar-timings-for-ramadan-2026-complete-roza-schedule-feb-19-mar-20-8003181.html
- Bangladeş İslam Vakfı 1448 çizelgesi (arama özeti; sayfa 403): https://www.jagonews24.com/en/national/news/99614
- Muslim Pro alternatifleri (rakip blog, temkinli): https://islamtics.com/?p=21176

**Doğrulanamayanlar:**
- JAKIM'in kendi mağaza uygulaması.
- Pusaka uygulamasında imsakiye özelliği.
- Hindistan'a özgü popüler bir Ramazan uygulaması.
- Uygulama içinden WhatsApp'a imsakiye görseli paylaşımı.
- Rekât seçimli teravih takibi ya da bukber özelliği olan bir uygulama.

**Kişisel veri:** Toplanmadı; yorumlar yalnız metin olarak, kullanıcı adı olmadan alıntılandı.

---

## arap-tr-orta-asya

# Ramazan rakip incelemesi: Arap dünyası, Türkiye, Azerbaycan, Orta Asya

25 Aralık 2026. Rakamlar mağaza sayfalarından ve üçüncü taraf ölçüm sitelerinden alındı, her satırın yanında kaynak var. Ramazan 2027 Şubat ortasında başlıyor. Rakiplerin çoğu "Ramadan 2026" etiketiyle güncellendi. Ramazan 2027 etiketini şimdiden kullanan tek uygulama Ezan Vakti Pro (2027 imsakiyesi).

## 1) Uygulama tablosu

| Uygulama (geliştirici) | Bölge | Puan / indirme | Ücret modeli | Ramazan'a özel |
|---|---|---|---|---|
| Muslim Pro (Bitsmedia) | Küresel, Arapça dahil | iOS ABD 4,7 (603 bin puan). Play'de ~113 milyon indirme, ~1,8 milyon puan (Mixrank, tarih belirsiz). Şirket Haziran 2023'te toplam 150 milyon indirme açıkladı | Ücretsiz + reklam. Abonelik 3,99–12,99 $/ay, 29,99–49,99 $/yıl. Video servisi Qalbox'la paket 13,99 $/ay. Reklamsız sürüm 14,99 $/yıl | "Ramadan Companion" sekmesi (oruç bilgisi ve takibi). "Deen Mode": sesli iftar geri sayımı, kıyam için akıllı alarm (uyku öncesi yavaşlatma ve uyandırma). 2024'te Qalbox'ta Ramazan'a özel âlim dizileri vardı |
| Athan Pro (Quanticapps) | Küresel | iOS ABD 4,6 (83 bin puan). Play indirme sayısı doğrulanamadı | Ücretsiz + çok katmanlı premium. 3,99 $/hafta, 59,99 $/yıl, aile planı 79,99 $, 99,99 $'a kadar paket | Ramazan paneli, sahur/iftar, iftar ve teravih ikamet saatleri, aylık imsakiye |
| Salatuk / صلاتك (Masarat App) | Körfez, Arap dünyası | iOS 4,3 (~1 bin puan). Play: android-stats sitesine göre 4,67 ortalama, ~1,79 milyon puan (şüpheli) | iOS'ta 2,99 $ ücretli. Eskiden ücretsizdi | Sahur ve iftar bildirimi, oruç kaydı. Bu iki özellik al-ain'in listesinde var, mağaza sayfası Ramazan özelliği saymıyor |
| Muslim & Quran (Islam, Quran, Muslim & Prayer Apps) | Küresel | iOS ABD 4,7 (1,7 bin puan) | Reklam + premium: 11,99 $/ay, 29,99 $/yıl, ömür boyu 89,99 $ | Mekke ve Medine canlı yayını, Haremeyn namaz kayıtları, oruç ve kaza takibi, yazdırılabilir imsakiye, Ramazan tebrik kartları |
| Tawakkalna (Suudi devleti) | Suudi Arabistan | Doğrulanamadı | Ücretsiz, resmî | Mart 2025'ten beri: Mescid-i Haram ve Mescid-i Nebevî'de teravih/kıyam kıldıran imamların canlı bilgisi, kıble, Kur'an, vakitler ve imsak, İhsan bağış servisi, umre ve Ravza izni (Manasik) |
| Nusuk (Suudi devleti) | Suudi Arabistan ve umreciler | Doğrulanamadı | Ücretsiz, resmî | Ramazan umresi izni (Ramazan'da bir kez), Ravza randevusu, anında rezervasyon ve bekleme listesi |
| Imamz (Presidency of Haramain) | Suudi Arabistan | iOS 5,0 (4 puan) | Ücretsiz, veri toplamıyor | İmam ve müezzin çizelgesi, ezan, günlük tilavetler, hutbe ve namaz arşivi. Canlı yayın yok |
| Haramain / Haramain TV (NextGen Apps, LIVE247STREAM) | Küresel | Doğrulanamadı | Doğrulanamadı | Mekke ve Medine canlı yayını. Resmî değiller |
| e-Diyanet (Diyanet İşleri Başkanlığı) | Türkiye ve diaspora | iOS 4,0 (31 puan). 27 Ağustos 2025'te çıktı, 9 Mart 2026'da 1,037 milyon indirme | Ücretsiz, resmî | Okuyucu seçmeli dijital mukabele, sahur/iftar, takvimde mübarek gece hatırlatması, fetva hattı, radyo ve yayınlar, 6 dil |
| Namaz Vakti: Ezan Ramazan Pro (Mobilegion) | Türkiye | iOS TR 4,6 (7,8 bin puan) | Ücretsiz + reklam. 59,99 ₺/hafta, 99,99–299,99 ₺/yıl, ömür boyu 499,99 ₺, reklam kaldırma 119,99 ₺ | Ana ekranda, widget'ta ve Live Activity'de iftara/sahura kalan süre, iftar ve sahur bildirimi, oruç ve kaza takibi (bir akşam önce hatırlatma), imsakiyeyi görsel olarak paylaşma |
| Ezan Vakti Namaz Vakitleri Pro (M. Tanrıverdi) | Türkiye, 148 ülke | iOS 4,7 (297 puan) | Ücretsiz + reklam. Reklam kaldırma 49,99 $, destek paketi 0,99 $/hafta–12,99 $/yıl | Ücretsiz 2027 imsakiyesi, PDF paylaşımı, iftar/sahur geri sayımı, Ramazan duaları, internetsiz 30 gün |
| Diyanet Radyo TV (Diyanet) | Türkiye | Doğrulanamadı | Ücretsiz | Diyanet Kur'an Radyo canlı yayını. Mukabele uygulama özelliği olarak doğrulanamadı |
| Islam. Namaz. (SAB Lab) | Özbekistan ve Orta Asya | iOS UZ 4,7 (4,6 bin puan) | Ücretsiz | Ramazan takvimi (2026). Uygulama, saatlerin resmî takvimden "1–2 dk farklı olabileceği" uyarısını kendisi yazıyor |
| Ramazon.uz (bireysel geliştirici) | Özbekistan | iOS 3,7 (11 puan) | Ücretsiz | Bölgeye göre oruç saatleri, sahur ve iftar duaları |
| Ramazon 2026 | Orta Asya | Doğrulanamadı | Doğrulanamadı | 5 ülkede 51 şehir, 30 günlük takvim, Kazakça dahil |
| Время намаза для Казахстана (Azan.kz) | Kazakistan | Doğrulanamadı | Doğrulanamadı | Ülke vakitleri. 1 Mart 2024'teki saat dilimi değişikliğini (GMT+6 → +5) işlemiş |
| Namaz vaxtı (bağımsız) | Azerbaycan | Doğrulanamadı | Ücretsiz, internetsiz | Kafkasya Müslümanları İdaresi'nin (QMİ) qafqazislam.com sitesindeki vakitlerle imsak ve iftar |

Doğrulanamayanlar:
- **Muslim.uz uygulaması:** mağazada bulunamadı.
- **Mısır Evkaf Bakanlığı uygulaması:** bulunamadı. Bakanlığın 2026 Ramazan planında yalnız "dijital platformlarda etkinlik" geçiyor.
- **Fas Habous Bakanlığı:** vakit uygulaması bulunamadı. Vakitler habous.gov.ma sitesinde. Bakanlığın 2026 uygulaması hac için (Rakb Al Hajj).
- **Kazakistan Müslümanları Dinî İdaresi (QMDB/Muftyat):** vakit uygulaması bulunamadı. Yalnız yapay zekâlı "Imam AI" duyurusu var.
- **Ümmü'l-Kurâ resmî uygulaması:** bu araştırmada bulunamadı.

## 2) Ramazan'da öne çıkan özellikler

1. **İftar ve sahur geri sayımı (widget, kilit ekranı, Live Activity).**
   - Kimde: Namaz Vakti Pro, Ezan Vakti Pro, Muslim Pro (sesli geri sayım).
   - Ücret: çoğunda ücretsiz.
   - Kullanıcı ne diyor: Muslim & Quran'da Apple Watch komplikasyonunun yeni kadranlarda çalışmadığı şikâyeti var. Islam. Namaz.'da iOS 18 sonrası widget'ın bozulduğu yazılmış.
2. **İmsakiye (aylık, paylaşılabilir görsel ya da PDF).**
   - Kimde: Ezan Vakti Pro (PDF, şimdiden 2027), Namaz Vakti Pro (görsel), Muslim & Quran (yazdırılabilir).
   - Ücret: ücretsiz.
3. **Oruç ve kaza takibi.**
   - Kimde: Namaz Vakti Pro (kaza borcu, sünnet ve kaza orucu planı), Muslim & Quran, Muslim Pro Companion, Salatuk.
4. **Teravih ve Haremeyn.**
   - Tawakkalna o gece teravihi kıldıran imamı canlı bildiriyor. Imamz imam çizelgesi veriyor.
   - Athan Pro teravih ikamet saatini gösteriyor.
   - Canlı Mekke/Medine yayını üçüncü taraf uygulamalarda: Muslim & Quran (bir sürümde "yayın açılmıyor" hatası düzeltilmiş), Quran Majeed, Haramain TV.
   - makkahlive.net teravihin Suudi Kur'an TV'den canlı verildiğini yazıyor. Sitenin resmî olup olmadığı doğrulanamadı.
5. **Mukabele.**
   - e-Diyanet'te dijital mukabele var, okuyucu seçilebiliyor. Resmî ve ücretsiz.
   - Canlı mukabele yayını hiçbir uygulamada doğrulanamadı.
   - Diyanet'in 2025 Ramazan talimatı mukabeleyi camilerde, yüz yüze tarif ediyor.
6. **Kıyam ve son on gece.**
   - Muslim Pro Deen Mode: kıyam için uyku öncesi yavaşlatma + uyandırma alarmı (ücretli olup olmadığı doğrulanamadı).
   - e-Diyanet'te mübarek gece hatırlatmaları var.
7. **Tebrik kartları.**
   - Muslim & Quran'da yerleşik.
   - Ayrıca çok sayıda tekil "Ramadan & Eid Greetings 2026" uygulaması var (Arapça + İngilizce kartlar, iftar daveti kategorisi).
   - Büyük vakit uygulamalarında kart özelliği az.
8. **İftar menüsü ve tarif.**
   - Vakit uygulamalarında görülmedi.
   - Ayrı uygulamalarda var: Matbakh Ramadan (Arapça tarifler), "AI Iftar & Suhoor Planner" (4,99 $/ay), "Al Quran Taraweeh Ramadan 2026" (tarif videosu + kart).
   - al-ain'in Ramazan 2026 listesinde genel tarif uygulamaları öneriliyor (Paprika, AnyList).
9. **Ramazan dizileri ve TV.**
   - Doğrudan bağ yalnız Muslim Pro'nun Qalbox'unda görüldü (2024'te Ramazan dizileri ve kısa videolar, ücretli paket).
   - Arap TV Ramazan dizileriyle (Shahid vb.) entegre bir vakit uygulaması doğrulanamadı.
10. **Resmî hizmet entegrasyonu.**
    - Suudi Arabistan: Tawakkalna ve Nusuk (izin, Ravza, bağış).
    - Türkiye: e-Diyanet (fetva, cami, aile bürosu).

## 3) Şikâyetler ve karşılanmamış ihtiyaçlar

- **Vakit hassasiyeti, özellikle imsak ve iftar.**
  - Athan Pro'da bir yorum: oruç için en kritik vakitler olan sabah ve akşam "1–2 dk sapıyordu" (apps.apple.com/us/app/id743843090).
  - Islam. Namaz. bu farkı açıklamasında kendisi uyarıyor.
  - Azerbaycan'da QMİ halktan yalnız kendi takvimine uyulmasını istiyor (report.az). Ramazan'ın başlangıç günü de ülkeden ülkeye değişebiliyor: Azerbaycan'da hilal gözlemi ve Şamahı rasathanesi yüzünden Türkiye'den bir gün geç başladığı oldu (en.apa.az, 2009).
- **Reklam yükü.** Muslim Pro'da "o kadar çok reklam var ki uygulamayı neredeyse kullanamıyorum" yorumu var. Yapay zekâ ile üretilmiş ses ve video içeriğine de itiraz edilmiş (apps.apple.com/US/app/id388389451).
- **Pahalı ve karmaşık abonelikler.**
  - Athan Pro'da yedi ayrı satın alma kalemi var. Bir kullanıcı ücret ödediği hâlde destek alamadığını yazmış.
  - Namaz Vakti Pro'da haftalık abonelik 59,99 ₺.
  - Ezan Vakti Pro'da reklam kaldırma 49,99 $.
- **Ücretsizken ücretliye geçiş.** Salatuk'ta "eskiden ücretsizdi, şimdi 2,99 $" yorumu var. Aynı yerde konum algılamanın bozulduğu ve bildirimlerin kapattıktan sonra tekrar tekrar istendiği yazılmış.
- **Konum sorunları.** e-Diyanet'te konumun bulunamadığı şikâyeti var (geliştirici düzelttiğini söylüyor). Ramazon.uz'da iOS'ta şehir listesi görünmüyor.
- **Arayüz kalitesi.** e-Diyanet için "içerik güçlü ama yerel (native) uygulama değil, arayüz zayıf" yorumu var. Uygulamanın boyutu 458,8 MB.
- **Saat ve widget.** Muslim Pro ve Muslim & Quran'da Apple Watch ile widget eksik ya da bozuk. Islam. Namaz.'da iOS 18'de widget çalışmıyor.
- **Bildirim sesi seçenekleri ve vakitten önce uyarı.** Namaz Vakti Pro'da 2020'de istenmiş. Geliştirici 2024'te "değerlendiriyoruz" demiş.
- **Tam ekran ezan uyarısı Kur'an okumayı kesiyor.** Muslim & Quran'da şikâyet var.
- **Urduca sesli meal ve okuma ilerlemesi isteği.** Muslim & Quran'da var.
- **Orta Asya ve Kafkasya'da resmî kurumların uygulaması yok ya da zayıf.** Özbekistan, Kazakistan ve Azerbaycan'da kullanıcılar resmî takvimi kopyalayan küçük, bağımsız uygulamalara kalıyor. Bunların puanı az, güncellemesi gecikiyor (Ramazon.uz: 11 puan, takvim yüklenmeme şikâyeti).

## 4) İçgörüler

1. **Ramazan için en önemli şey yerel resmî vakit.** Kullanıcı imsak ve iftar saatinin kendi ülkesinin dinî kurumuyla dakikası dakikasına aynı olmasını bekliyor: Türkiye'de Diyanet, Azerbaycan'da QMİ, Özbekistan'da Müslümanlar İdaresi, Kazakistan'da Muftyat, Fas'ta Habous, Suudi Arabistan'da Ümmü'l-Kurâ. 1–2 dakikalık fark bile tek yıldızlık yoruma dönüşüyor. Bizim için: ülkeye göre varsayılan yöntem zaten var. Ramazan öncesinde Azerbaycan, Özbekistan, Kazakistan ve Fas için resmî takvimle karşılaştırma yapılırsa ve ekranda "kaynak: QMİ takvimi" gibi bir satır gösterilirse, bu satır güven veren bir fark olur. Hilalin başladığı günün ülkeye göre değişebileceğini anlatan kısa bir not da gerekiyor.
2. **Reklamsız, ücretsiz ve tam özellikli olmak bu pazarda gerçek bir fark.** En büyük rakiplerin şikâyetleri hep aynı: reklam, haftalık abonelik, ücretliye geçiş. Bizde iftar/sahur geri sayımı, imsakiye paylaşımı, kaza takibi ve tebrik kartı ücretsiz. Mağaza metinlerinde ve Ramazan görsellerinde bu doğrudan söylenmeli: "Ramazan'ın her özelliği ücretsiz, reklamsız."
3. **Teravih ve Haremeyn içeriğinde resmî kaynak boşluğu var.** Tawakkalna'nın "bu gece teravihi kim kıldırıyor" bilgisi yalnız Suudi kullanıcıya açık. Imamz'ın neredeyse hiç kullanıcısı yok (4 puan). Canlı yayınlar resmî olmayan uygulamalarda ve sık bozuluyor. Bizim Kâbe canlı sayfamız Suudi Yayın Kurumu'nun resmî KSA Qur'an TV kanalını gömüyor. Ramazan'da bunun "Teravih canlı (Mekke)" diye vitrine çıkarılması ve iftar ekranından tek dokunuşla açılması, rakiplerin yapamadığı güvenilir bir hizmet olur. Medine yayını eklenip eklenmeyeceği patrona sorulabilir.
4. **Mukabele Türkiye'de "dijitalleşti" ama tek resmî sahibi var.** e-Diyanet 6 ayda 1 milyon indirmeye ulaştı. Bizde Türkçe meal yok, yalnız Diyanet'e bağlantı var. Bu kararla tutarlı ve sahibin sorusuna bağlı bir öneri: "günlük cüz hedefi + hatim kartı" ile "bugün mukabelede kaçıncı cüz" hatırlatması kurulabilir. Okuma için Diyanet'in kendi sayfasına yönlendirilir. Hatim takibi Ramazan'da en çok aranan özelliklerden biri. Halkalar özelliğimiz üyelikle ortak hatim zaten sunuyor. Ramazan'da bu ortak hatim öne çıkarılabilir.
5. **Kıyam ve son on gece için alarm tasarımı az rakipte var.** Yalnız Muslim Pro Deen Mode'da (yavaşlatma + kıyam uyandırması) gördük. Bizde akıllı alarm, uyku planı ve vakit alarmı var. "Kadir gecesi ve son on gece için seher/teheccüd alarmı" bunları birleştiren bir hazır seçenek olabilir. Teheccüd ve seher hesabı ek vakitlerde zaten yapılıyor.
6. **İftar menüsü ve Ramazan dizileri vakit uygulamalarının işi değil.** Bu ihtiyaçlar ayrı tarif ve video uygulamalarıyla karşılanıyor. Muslim Pro bile video servisi Qalbox'u ücretli paket olarak satıyor. Bizim sade ve global konumumuza uymaz. Yapılmaması kafa karışıklığını önler, eksik sayılmaz.
7. **Tebrik kartında ihtiyaç Arapça ve yerel dil birlikte.** Tekil kart uygulamaları "Arapça + İngilizce" diye pazarlanıyor ve "iftar daveti" kategorisi açmış. Bizim tebrik kartlarımız 19 dilde. Arapça bir satırı (رمضان كريم / عيد مبارك) her dilin kartına isteğe bağlı ekleme seçeneği ve bir "iftar daveti" vesilesi, küçük işle Körfez ve diaspora kullanıcısına hitap eder.
8. **Orta Asya ve Kafkasya'da büyük, kaliteli bir oyuncu yok.** En iyi puanlı uygulama Islam. Namaz. (4,6 bin puan, Özbekçe ve Rusça). Bizde Rusça ve Azerice var, Özbekçe ve Kazakça yok. Ramazan için en ucuz kazanım: Rusça ve Azerice mağaza metinlerine "Taşkent/Almatı/Bakü için resmî takvime uygun imsakiye" vurgusu. Özbekçe ve Kazakça dil eklemek ayrı bir patron kararı.
9. **Widget ve saat güvenilirliği bir rekabet alanı.** Rakiplerde Apple Watch ve widget bozuklukları sık. Bizde Apple Watch ve Wear OS komplikasyonları ile Live Activity var. Ramazan'dan önce iftar geri sayımının saatte ve kilit ekranında cihazda denenmesi şikâyet riskini azaltır. Bu özellikler cihazda henüz denenmedi.

## 5) Kaynaklar

- Athan Pro: https://apps.apple.com/us/app/id743843090
- Muslim Pro: https://apps.apple.com/US/app/id388389451 ; Play indirme: https://mixrank.com/playstore/apps/com.bitsmedia.android.muslimpro ; 150 milyon açıklaması: https://en.prnasia.com/story/408538-0.shtml
- Salatuk iOS: https://apps.apple.com/app/id686077611 ; Play istatistiği: https://android-stats.com/d/com.masarat.salati/reviews
- Muslim & Quran: https://apps.apple.com/us/app/muslim-quran-ramadan-2026/id1508575206
- Tawakkalna Ramazan hizmetleri (6 Mart 2025): https://gulfnews.com/world/gulf/saudi/saudi-tawakkalna-app-introduces-comprehensive-ramadan-religious-services-1.500053839
- Nusuk Ravza ve umre: https://gulfnews.com/world/gulf/saudi/saudi-arabia-adds-instant-booking-and-waitlist-options-for-al-rawdah-al-sharifa-via-nusuk-app-1.500024193 ; https://www.arabnews.pk/node/2265726 ; https://blog.wego.com/nusuk-app/
- Imamz: https://apps.apple.com/app/id6742852971
- Haramain uygulamaları: https://apps.apple.com/us/app/haramain/id1120580567 ; https://apps.apple.com/us/app/id1463361827 ; Makkah Live: https://makkahlive.net/tvhd.aspx
- e-Diyanet: https://apps.apple.com/us/app/id6745179920 ; indirme haberi (9 Mart 2026): https://www.benguturk.com/gundem/diyanetin-uygulamasi-rekor-kirdi-1-milyon-kisi-tek-tikla-indirdi-262407h
- Diyanet 2025 Ramazan talimatı: https://webdosyasp.diyanet.gov.tr/muftuluk/UserFiles/sivas/UserFiles/Files/2025 Ramazan Talimati_36fb9ede-5203-4418-85f3-1dea923adf5f.pdf
- Diyanet Radyo TV: https://apps.apple.com/us/app/id877624668
- Namaz Vakti Ezan Ramazan Pro: https://apps.apple.com/tr/app/namaz-vakti-ezan-ramazan-pro/id1116413813?l=tr
- Ezan Vakti Pro: https://apps.apple.com/app/id1372054007
- Islam. Namaz.: https://apps.apple.com/uz/app/islam-namaz/id1387816600
- Ramazon.uz: https://apps.apple.com/uz/app/id1619179917 ; Ramazon 2026: https://apps.apple.com/app/id6759008330
- Kazakistan: https://apps.apple.com/py/app/%D0%B2%D1%80%D0%B5%D0%BC%D1%8F-%D0%BD%D0%B0%D0%BC%D0%B0%D0%B7%D0%B0-%D0%B4%D0%BB%D1%8F-%D0%BA%D0%B0%D0%B7%D0%B0%D1%85%D1%81%D1%82%D0%B0%D0%BD%D0%B0/id1606951613 ; Imam AI: https://qazinform.com/news/imam-ai-kazakhstan-eyes-ai-powered-app-to-assist-religious-guidance-3f461e
- Azerbaycan: https://apps.apple.com/app/id1000744017 ; https://report.az/dini-xeberler/azerbaycanda-ramazan-teqvimi-aciqlayib ; https://en.apa.az/religion/-106499
- Fas: https://www.moroccoworldnews.com/2026/05/298058/islamic-affairs-ministry-launches-app-to-support-moroccan-pilgrims-during-hajj-season/ ; https://gist.github.com/jbinfo/dcc07559dd4a31a400dd20c91ccfd19a
- Mısır Evkaf 2026 planı: https://www.elbalad.news/6851312 ; https://misrconnect.com/en/news/religious-news/awqaf-ministry-sets-rules-for-i-tikaf-during-last-10-nights-of-ramadan-2026
- Arapça Ramazan 2026 uygulama listesi: https://al-ain.com/article/ramadan-2026-apps
- Kart ve tarif uygulamaları: https://apps.apple.com/us/app/-/id6757346490 ; https://apps.apple.com/us/app/-/id6741713963 ; https://apps.apple.com/us/app/-/id6757691464 ; https://apps.apple.com/us/app/id6759009058

---

## azinlik-sosyal

# Ramazan 2027 rakip analizi: azınlık Müslümanlar (A) ve sosyal medya (B)

Tarih: 25 Aralık 2026. Ramazan 2027'nin 8 Şubat 2027 Pazartesi başlaması bekleniyor. Pakistan'da 9 Şubat bekleniyor, bayram 9–10 Mart civarı. Hilal 7 Şubat akşamı yalnız Kuzey Afrika ve Avrupa'nın bir kısmından görülebilir ([Gulf News](https://gulfnews.com/uae/ramadan/when-is-ramadan-2027-the-expected-date-moon-sighting-and-eid-explained-1.500630523), [Daily Pakistan](https://en.dailypakistan.com.pk/10-Dec-2026/ramadan-2027-expected-to-start-on-february-8-check-eidul-fitr-dates), [The National](https://www.thenationalnews.com/news/uae/2026/10/06/ramadan-2027-uae-dates-eid-al-fitr-holiday/)). Yani başlangıç ülkeye ve cemaate göre bir gün ayrılacak.

**Göremediklerim:**
- Instagram, TikTok ve X gönderileri girişsiz okunamadı. TikTok profil sayfası boş döndü.
- explore.quran.com bu oturumun ağ izninde yok, açılamadı.
- Adjust'un Ramazan raporu 429 hatası verdi.
- Sosyal medya sayıları arama motorunun yakaladığı TikTok önizlemelerinden ve basın bültenlerinden geliyor. Görmediğim her şey "doğrulanamadı" diye işaretli.

---

## A. Azınlık Müslümanlar ve yeni Müslümanlar

### A1. Yüksek enlemde oruç
- **2027 kolay bir yıl.** Ramazan Şubat'ta, kuzeyde günler kısa. Khaleej Times'a göre 2026'da Nuuk ve Stockholm'de oruç kısa sürdü. Ramazan her yıl yaklaşık 11 gün geriye kayıyor ve birkaç yıl içinde yaz gündönümüne gelecek; asıl sorun o zaman büyüyecek ([Khaleej Times](https://www.khaleejtimes.com/uae/ramadan-2026-countries-longest-shortest-fasting-hours), [The National](https://www.thenationalnews.com/news/2026/02/12/ramadan-2026-brings-global-fasting-hours-closer-together), [Newsweek](https://www.newsweek.com/new-ramadan-rules-help-nordic-muslims-fasting-2-603684)).
- **Fetvalarda tek görüş yok.**
  - Avrupa Fetva ve Araştırma Konseyi'nin (ECFR) yerel doğuş ve batışa uyma görüşü aktarılıyor.
  - 2015 Dublin toplantısından sonra kutup gününde "eşit gün ve gece" ya da başka bir zaman çizelgesi izni verildiği de aktarılıyor ([Republika](https://en.republika.co.id/berita/nqnkyp)). Bu iki aktarım birbiriyle çelişiyor. Birincil ECFR metni doğrulanamadı.
  - Başka uygulamalar da var: Tromsø'da orucun 20 saati geçmemesi fetvası ([Arab News](https://www.arabnews.com/node/1492966/amp)), en yakın Müslüman ülkenin ya da başkentin takvimi (İskandinavya'da çoğu kişi Türkiye'yi izliyor), 45° enlem önerisi ([Gulf News](https://gulfnews.com/opinion/op-eds/the-length-of-the-day-of-fasting-1.1845355), [Thieme](https://thieme-connect.com/products/ejournals/html/10.4103/2321-0656.120284)).
- **Kanada'nın kuzeyi.**
  - Inuvik'teki Midnight Sun Mosque'un Mekke takvimini izlediği yazılıyor (AFP 2025). Başka kaynaklar Edmonton takvimini söylüyor.
  - Iqaluit'te çoğu kişi Ottawa'yı izliyor ([Malay Mail/AFP 2025](https://malaymail.com/news/life/2025/03/05/marking-ramadan-at-canadas-little-mosque-on-the-tundra/168617), [RCI](https://www.rcinet.ca/eye-on-the-arctic/2016/06/07/observing-ramadan-in-canadas-arctic/), [Global News](https://globalnews.ca/news/8730583/iqaluit-muslims-mosque-ramadan/amp)).
  - Sonuç: aynı kasabada bile cemaat başka bir şehrin takvimini seçebiliyor.

### A2. Cami takvimleri uygulamalarla çatışıyor
- **İngiltere'de imsak açısı tartışması.** 18° görüşünü savunanlar (Islam21c, Darul Iftaa Birmingham) var. Daha geç imsak veren "Unified/Hizbul Ulama" takvimini East London ve Regent's Park camileri kullanıyor ([Islam21c](https://www.islam21c.com/latest/prayer-fasting-ramadan-timetables/)).
- **Yaz ortası.** Londra'da Güneş yazın 18°'ye inmediği için takvimler "nisfu'l-leyl" gibi yöntemlerle tahmin yapıyor ([Wifaq ul-Ulama](https://www.wifaqululama.co.uk/salahtimes/)).
- **Yaygın tavsiye:** Camine sor, uygulamada onun yöntemine en yakın ayarı seç ([salahtimes](https://www.salahtimes.com/faq/twilight), [sunrise-sunset.org](https://sunrise-sunset.org/why-prayer-times-differ)).
- **Rakipler bunu nasıl çözüyor:**
  - MAWAQIT camiye kendi takvimini yönetme aracı veriyor. Fransa, Belçika, Hollanda, Almanya ve İngiltere'deki camiler uygulamaya ve cami ekranlarına bağlı ([mawaqit.net](https://mawaqit.net/nl)). Cami sayısı doğrulanamadı.
  - Pillars iPhone'da yerel cami takvimlerini açtı ([Pillars blog, 19 Ekim 2026](https://thepillarsapp.com/blog/best-ramadan-apps)).
  - Şehirlere özel uygulamalar da var: Watford Ramadan Times, London Salah Timetable ([App Store](https://apps.apple.com/us/app/id1510135393)).

### A3. İşte ve okulda oruç, Müslüman olmayanlara anlatma
- **İngiltere:**
  - UCL: kimin oruç tuttuğunu varsaymayın ([UCL](https://www.ucl.ac.uk/equality-diversity-inclusion/equality-areas/religion-and-belief-equality/ramadan-information-ucl-staff-and-students)).
  - LSE: iş yemeği ve sosyal etkinlik koymayın ([LSE](https://info.lse.ac.uk/staff/divisions/equity-diversity-and-inclusion/EDI-and-you/Religion-and-belief/Supporting-students-and-staff-during-Ramadan.aspx)).
  - NHS: Müslüman olmayan çalışanların katıldığı "Fasting Fridays" ([NHS Employers](https://nhsemployers.org/articles/access-guidance-support-your-workforce-during-ramadan)).
  - York'un 2026 rehberi Müslüman olmayan personel için yazılmış ([York PDF](https://www.york.ac.uk/media/abouttheuniversity/equality/documents/Ramadan%20Guide%20[HE]%202026%20FINAL.pdf)). Tell MAMA'nın kurumlar için rehberi var ([Tell MAMA](https://tellmamauk.org/wp-content/uploads/resources/TM_Ramadan2026-A-Guide-for-Communuties-&-Institutions.pdf)).
- **ABD:**
  - CAIR 2026 araç seti: makul dinî düzenleme hakkı, esnek mesai, namaz arası, okul için veli mektubu şablonu ([CAIR PDF](https://www.cair.com/wp-content/uploads/2026/02/RamadanToolkit2026.pdf)).
  - ING: beden eğitiminde esneklik, öğlen namazı için 5–10 dakikalık sessiz yer ([ING](https://ing.org/what-employers-and-educators-need-to-know-about-accommodations-for-ramadan-and-the-holiday-eid-ul-fitr/)).
  - SHRM: zor işleri sabaha koyun ([SHRM](https://www.shrm.org/topics-tools/news/inclusion-diversity/supporting-muslim-employees-ramadan)).
- **Ortam:** PBS'e göre 2026'da ABD'deki Müslümanlar için Ramazan göçmen baskısı korkusu ve Müslüman karşıtı söylemle gölgelendi ([PBS](https://www.pbs.org/newshour/nation/for-u-s-muslims-immigration-crackdowns-new-war-and-anti-muslim-rhetoric-cloud-ramadan)). Bu yüzden gizlilik ve "takip yok" vaadi bu kitle için ayrıca değerli.

### A4. Yeni Müslümanlar
- Kaynaklarda tekrar eden ihtiyaçlar: yalnızlık (ailede Müslüman yok), temel bilgi (kimler muaf, nasıl başlanır), iş yerindeki haklar ([IQRA](https://iqranetwork.com/blog/ramadan-2025-a-guide-for-new-muslims-5-essential-tips-for-reverts/), [Halal Times, 2027 için güncel](https://www.halaltimes.com/converts-first-ramadan-2027/), [MuslimMatters](https://muslimmatters.org/2026/02/25/my-first-ramadan-as-a-convert-the-lengths-small-acts-of-kindness-can-go/), [Amaliah](https://www.amaliah.com/post/70130/converts-guide-ramadan-reflections-tips-for-reverts)).
- Uygulamalar:
  - AboutIslam'ın "Reverts Guide" uygulaması 18–35 yaşa yönelik; App Store'da tek puanı var, o da 1.0 ([App Store](https://apps.apple.com/us/app/reverts-guide/id6739176328)).
  - "Ilm AI Quran" uygulamasında 30 günlük "Revert Journey" bildirimi var ([App Store](https://apps.apple.com/app/id6742023307)).
  - Kaliteli ve yaygın bir ürün göremedim; bu alan boşta.

### A5. Gençlere yönelik ürünler
- **Muslim Pro "Ramadan Re:Charge" (12 Şubat 2026)** ([NatLawReview bülteni](https://natlawreview.com/press-releases/ramadan-2026-muslim-pro-launches-ramadan-re-charge-support-sustained-faith)):
  - Beş tema: Re:Center, Re:Commit, Re:Connect, Re:Share, Re:Focus.
  - Kişisel hatim hedefi.
  - AiDeen adlı yapay zekâ sohbet aracı.
  - Qalbox'ta mini diziler.
  - Ummah Pro'da dünya çapında fotoğraf paylaşımı; seçilen 10 kişiye bedel umresi ödülü.
  - Adı verilmeyen pazarlarda sahada etkinlikler.
  - 180 milyonu aşkın indirme.
- **Pillars** (kendi blogundan, tarafgir kaynak):
  - Reklamsız, takip etiketi yok.
  - İftar ve sahur geri sayımı.
  - Live Activity; Ramazan widget'ları Şubat 2026'da ücretsiz oldu.
  - Sebebiyle kaza orucu takibi (âdet dahil).
  - Kur'an, hatim planlayıcı ve zekât yok.
  - iPhone'da tam ezan aylık 9,99 £'luk ücretli sürümde.
  - Aynı yazıya göre incelenen 15 namaz uygulamasının 7'si "Data Used to Track You" beyan ediyor; Muslim Pro, Athan ve Athan Pro reklam gösteriyor ([Pillars blog](https://thepillarsapp.com/blog/best-ramadan-apps)).
- **Ramadan Challenge** ([App Store](https://apps.apple.com/us/app/-/id1006351719)): 2026'da yeniden yazıldı. Kardeşler ve kız kardeşler için ayrı liderlik tabloları, 6 harfli kodla cami, aile ve üniversite öğrenci derneği (MSA) grupları, cüz takibi, seviyeler. Tek puanı var.
- **Quran.com Ramazan 2026:** "30 Transformative Days with Surah Al-Mulk", her gün bir ayet e-postası ve ezber. Sayfa Urduca, Farsça, Bengalce, Svahili, Arnavutça ve Çince dahil birçok dilde ([Quran.com](https://quran.com/en/ramadan2026), [bn](https://quran.com/bn/ramadan2026), [sw](https://quran.com/sw/ramadan2026)).
- **Ramadan Legacy:** 30 günlük plan ve günlük paylaşım ("Ramadan Reflections") vardı, ama kaynaklar 2015–2016'dan. Güncel mağaza sayfası bulunamadı; uygulamanın hâlâ yayında olduğu doğrulanamadı ([ProductiveMuslim](https://productivemuslim.com/app-review-ramadan-legacy/)).

---

## B. Sosyal medya (Ramazan 2026)

**Genel gözlemler:**
- **Saat.** Suudi Arabistan'daki içerik üreticilerine göre etkileşim terâvihten sonra ve sahurdan önce zirve yapıyor, öğleden sonra düşüyor. "İftardan önce paylaşırsam etkileşim düşüyor" diyen bir üretici var ([Arab News](https://www.arabnews.com/node/2636507); sayısal veri yok, görüşmeye dayalı). TikTok'un kendi araştırması ise markalı etkinliğe en çok iftardan önceki saatlerde katılım olduğunu söylüyor ([TikTok Ads](https://ads.tiktok.com/business/ms/blog/the-beautiful-wait-understanding-ramadan-on-tiktok)). İki kaynak çelişiyor; bölgeye göre denemek gerekir.
- **Ne iyi gidiyor.** Sade, gerçek hayattan, telefonla çekilmiş videolar cilalı prodüksiyonu geçiyor. Kısa Kur'an okuma challenge'ları her yıl tekrarlanıyor ([Arab News](https://www.arabnews.com/node/2636507)).
- **Hacim.** Comscore'a göre 2026'da Ramazan ve Raya etkileşimi geçen yıla göre %30 arttı; veri Malezya ağırlıklı ([Comscore](https://www.comscore.com/chi/Insights/Infographics/Fast-Facts-2026-Ramadan-and-Raya-celebrations-on-social-media)).
- **Hashtag'ler.** 2026 için resmî bir liste bulunamadı. 2025'te TikTok #Ramadan2025, #suhoor ve #iftar'ı öne çıkarmıştı ([TikTok Newsroom](https://newsroom.tiktok.com/celebrating-ramadan-2025-with-tiktok?lang=en-GB)). Pillars'ın gönderilerinde #islamicreminder, #muslimtiktok, #ramadan görülüyor.

### İçerik türleri tablosu

| Tür | Örnek | Platform | Hesap | Kaynak |
|---|---|---|---|---|
| Kısa video: dinî hatırlatma | "Çok endişelenen bir Müslümansan bunu dinle"; #ramadan etiketli en çok beğenilen gönderi yaklaşık 96,2 bin beğeni, 364 yorum (tarihi tutarsız önizleme) | TikTok | @thepillarsapp | [TikTok](https://www.tiktok.com/@thepillarsapp/video/7262311347881397537) |
| Kısa video: unutulan sünnet | "Bu unutulan sünneti biliyor muydun?" | TikTok | @thepillarsapp | [TikTok](https://www.tiktok.com/@thepillarsapp/video/7316546897664052512) |
| Ürünü estetik bir nesne gibi gösterme | "Pillars uygulaması bir sanat eseri" | TikTok | @thepillarsapp | [TikTok](https://www.tiktok.com/@thepillarsapp/video/7047927790485687558) |
| Kullanıcı ve üretici videosu (UGC) | Üreticiler iftar/sahur geri sayımını ve namaz takibini gösteriyor, "Ramazan'da mutlaka indir" diyor (Zaid El-Omar dahil; biri yaklaşık 2,4 bin beğeni) | TikTok | üçüncü kişiler | [TikTok discover](https://www.tiktok.com/discover/pillars-prayer-app) |
| Hesap büyüklüğü | Yaklaşık 94,8 bin takipçi, 2,4 milyon beğeni (anlık görüntü, tarih belirsiz) | TikTok | @thepillarsapp | aynı |
| Kampanya ve tema dizisi | Re:Charge'ın beş teması, Ummah Pro fotoğraf paylaşımı, bedel umresi ödülü | uygulama içi; sosyal medya kısmı doğrulanamadı | Muslim Pro | [bülten](https://natlawreview.com/press-releases/ramadan-2026-muslim-pro-launches-ramadan-re-charge-support-sustained-faith) |
| Mini dizi ve belgesel | *Rise of Mercy*, *Light of Transit*, çocuk içerikleri | Qalbox (uygulama içi video) | Muslim Pro | aynı |
| Influencer işbirliği | Medina Grillo'yla kısa video: Instagram'da 2 milyonu aşkın, TikTok'ta 282 binin üzerinde izlenme; sonraki hafta dilekçe imzası günde yaklaşık 900 arttı (yılı belirsiz, ödül adayı) | Instagram, TikTok | Islamic Relief UK | [Third Sector Awards](https://www.thirdsectorawards.com/finalists/this-ramadan-were-all-thinking-about-one-thing-hns19cbw8x3bldh) |
| Gıda yardımı haberleri | 34 ülkede 535 binden fazla kişiye Ramazan paketi | site, haber | Islamic Relief | [islamic-relief.org](https://islamic-relief.org/news/islamic-relief-kicks-off-ramadan-food-packs-for-over-500000-people-in-34-countries/) |
| E-postayla günlük challenge | Mülk suresiyle 30 gün; çok dilli açılış sayfası | e-posta, site | Quran.com | [Quran.com](https://quran.com/en/ramadan2026) |
| Uygulama içi kısa video | "Athan Stories"; ayet paylaşım kartı | uygulama içi; Instagram @athan.app | Athan (IslamicFinder) | [App Store](https://apps.apple.com/app/id505858403) |
| Gece sahur rutini videoları | Sahurdan önce hızlı yemek hazırlığı, su içme hatırlatması | TikTok, Instagram, Snapchat | Suudi içerik üreticileri | [Arab News](https://www.arabnews.com/node/2636507) |

**Doğrulanamayanlar:**
- Muslim Pro, Athan, Umma ve Quran.com'un Instagram, TikTok ve X'teki 2026 gönderileri, paylaşım sıklıkları ve etkileşim sayıları.
- İmsakiye kartı ve karusel örnekleri.
- Umma'nın 2026 Ramazan özelliği. Aramada çıkmadı; Muslim Pro'nun Ummah Pro'su ile karıştırılmamalı.

### Saat Tarih gibi küçük ve reklamsız bir ürün için 10 içerik fikri
1. **"Camin mi, uygulaman mı?" kısa videosu.** 30 saniyede vakitlerin neden farklı çıktığı (18°, 15°, Unified, Diyanet) ve uygulamada yöntem seçimi. Avrupa ve Kuzey Amerika'daki en gerçek kafa karışıklığı bu (A2).
2. **Her şehir için hazır imsakiye kartı.** Londra, Paris, Berlin, Stockholm, Toronto, Sidney… Yöntem adı kartın üstünde. Uygulamadaki imsakiye görselini 19 dilde paylaşılabilir yapmak yeterli.
3. **"Bu Ramazan kuzeyde oruç kaç saat?" karşılaştırması.** Oslo, Tromsø, Reykjavik ve Sidney'in Şubat 2027 süreleri. Yüksek enlemin bu yıl neden kolay olduğunu ve birkaç yıl sonra neden zorlaşacağını anlatan bir karusel.
4. **Müslüman olmayan iş arkadaşına tek sayfalık kart.** "Oruç tutan iş arkadaşınız için 5 şey" (iş yemeği, toplantı saati, varsaymamak). Kullanıcı paylaşsın diye nötr dilde. CAIR, UCL ve LSE'nin önerilerine dayanır ve kaynak gösterilir.
5. **"İlk Ramazanım" serisi.** Yeni Müslümanlar için 7 kısa sayfa ya da video (kimler muaf, sahur, niyet, iftar, terâvih isteğe bağlı mı). Yaygın ve kaliteli bir rakip yok.
6. **Gece paylaşımı.** Terâvihten sonra ve sahurdan önce, telefonla çekilmiş sade "sahura 2 saat 14 dakika" geri sayım videosu. Cilasız içerik iyi gidiyor; maliyeti yok.
7. **Hatim planı kartı.** "Günde 20 sayfa = 30 günde hatim" ya da "Mülk suresini 30 günde ezberle". Hesap yok, liderlik tablosu yok, yalnız telefonda takip. Bunu gizlilikle konumlandırmak yerinde olur.
8. **"Takip yok" görseli.** Uygulamadaki söz sayfasından tek görsel: reklam yok, üyelik yok, takip yok. Pillars'ın blogu bu karşılaştırmayı rakiplere karşı zaten kullanıyor; biz kendi sözümüzü sade dille, isim vermeden söyleriz.
9. **Kadir gecesi ve son on gece hatırlatma kartı.** Bölgeye göre tek ve çift gece tarihleri. Ramazan'ın başladığı gün ülkeye göre bir gün farklı (8 ya da 9 Şubat); kart bunu açıkça yazsın.
10. **Kullanıcının iftar sofrası fotoğrafını tebrik kartına çevirmek.** Uygulamadaki tebrik kartlarına "iftar" ve "bayram" vesilesi; kullanıcı kendi paylaşır, biz yalnız seçme ve yeniden paylaşma yaparız. Ödül ve yarışma yok.

---

## İçgörüler

1. **2027'nin asıl sorunu imsak ve yatsı açısı.** Şubat'ta kuzeyde günler kısa, uzun oruç tartışması bu yıl gündemde olmayacak. Avrupa ve İngiltere'de "uygulama camiyle uymuyor" şikâyeti ise sürecek. Bizde 14 yöntem var, ama "cami takvimi" ve "yakın şehrin takvimini izle" seçeneği yok. Yüksek enlem kuralları da yalnız "gecenin yedide biri". Pillars ve MAWAQIT cami takvimiyle öne geçiyor.
2. **Başlangıç günü herkes için aynı değil.** Suudi Arabistan ve BAE 8 Şubat, Pakistan 9 Şubat bekliyor; azınlık cemaatleri de farklı makamları izliyor. Takvim, sayaç ve paylaşım kartları "hangi güne göre" sorusunu kullanıcıya bırakmalı. Bizde hicri ±1 gün ayarı zaten var; Ramazan'da bunu görünür kılmak yeter.
3. **Gizlilik farklılaştırıcı.** İncelenen 15 namaz uygulamasının 7'si takip beyan ediyor, en büyükler reklam gösteriyor ve ABD'de güvenlik kaygısı yüksek. Reklamsız, üyeliksiz, takipsiz olmak güçlü bir mesaj. Pillars bunu kendi pazarlamasında zaten kullanıyor; bizim söz sayfamız aynı kitleye hitap ediyor.
4. **Pillars'ta olmayan Kur'an, hatim ve zekât bizde var.** Muslim Pro'da var, ama reklamlı ve hesap istiyor. Bizim konumumuz: "Pillars'ın sadeliği + Muslim Pro'nun içeriği, hesapsız."
5. **Yeni Müslümanlar ve Müslüman olmayan çevre boş alan.** İş yeri ve okul için kurumların rehberleri var, ama uygulama içinde paylaşılabilir kısa bir rehber yok. "Kutlama kartları" gibi nötr bir paylaşım aracı Müslüman olmayan arkadaşlarla bağ kurabilir.
6. **Sosyal medyada cila değil gerçeklik kazanıyor.** Gece ve sahur saatinde çekilen sade videolar ve günlük dinî hatırlatmalar en çok etkileşim alıyor. Pillars'ın en büyük TikTok başarısı bir Ramazan özelliği değil, bir hatırlatma videosu. Küçük ekip için uygun: günde bir kısa hatırlatma ve bir sayaç yeterli.
7. **Challenge'lar topluluk istiyor.** Ramadan Challenge cami ve MSA grupları kuruyor, Muslim Pro ödül veriyor. Bizde halkalar ve gruplar zaten var: bir hatim halkasını cami veya aile ile paylaşmak, hesap isteyen ama reklamsız bir alternatif olur.
8. **Dikkat.** Fetva konusunda taraf tutmamak gerek. "Yerel camine ya da kurumuna sor" çizgisi, üstüne seçenekler. Rakiplerin hiçbiri yüksek enlemi açıkça anlatmıyor; Pillars'ın blogu da bu konuyu hiç ele almıyor.

## Kaynaklar
- Tarihler: [Gulf News](https://gulfnews.com/uae/ramadan/when-is-ramadan-2027-the-expected-date-moon-sighting-and-eid-explained-1.500630523), [Daily Pakistan](https://en.dailypakistan.com.pk/10-Dec-2026/ramadan-2027-expected-to-start-on-february-8-check-eidul-fitr-dates), [The National](https://www.thenationalnews.com/news/uae/2026/10/06/ramadan-2027-uae-dates-eid-al-fitr-holiday/)
- Yüksek enlem: [Khaleej Times](https://www.khaleejtimes.com/uae/ramadan-2026-countries-longest-shortest-fasting-hours), [Arab News](https://www.arabnews.com/node/1492966/amp), [Republika](https://en.republika.co.id/berita/nqnkyp), [Gulf News görüş](https://gulfnews.com/opinion/op-eds/the-length-of-the-day-of-fasting-1.1845355), [Newsweek](https://www.newsweek.com/new-ramadan-rules-help-nordic-muslims-fasting-2-603684), [Malay Mail](https://malaymail.com/news/life/2025/03/05/marking-ramadan-at-canadas-little-mosque-on-the-tundra/168617), [RCI](https://www.rcinet.ca/eye-on-the-arctic/2016/06/07/observing-ramadan-in-canadas-arctic/)
- Takvim çatışması: [Islam21c](https://www.islam21c.com/latest/prayer-fasting-ramadan-timetables/), [Wifaq ul-Ulama](https://www.wifaqululama.co.uk/salahtimes/), [salahtimes](https://www.salahtimes.com/faq/twilight), [MAWAQIT](https://mawaqit.net/nl)
- İş ve okul: [CAIR](https://www.cair.com/wp-content/uploads/2026/02/RamadanToolkit2026.pdf), [ING](https://ing.org/what-employers-and-educators-need-to-know-about-accommodations-for-ramadan-and-the-holiday-eid-ul-fitr/), [UCL](https://www.ucl.ac.uk/equality-diversity-inclusion/equality-areas/religion-and-belief-equality/ramadan-information-ucl-staff-and-students), [LSE](https://info.lse.ac.uk/staff/divisions/equity-diversity-and-inclusion/EDI-and-you/Religion-and-belief/Supporting-students-and-staff-during-Ramadan.aspx), [NHS Employers](https://nhsemployers.org/articles/access-guidance-support-your-workforce-during-ramadan), [SHRM](https://www.shrm.org/topics-tools/news/inclusion-diversity/supporting-muslim-employees-ramadan), [PBS](https://www.pbs.org/newshour/nation/for-u-s-muslims-immigration-crackdowns-new-war-and-anti-muslim-rhetoric-cloud-ramadan)
- Yeni Müslümanlar: [Reverts Guide](https://apps.apple.com/us/app/reverts-guide/id6739176328), [Halal Times](https://www.halaltimes.com/converts-first-ramadan-2027/), [MuslimMatters](https://muslimmatters.org/2026/02/25/my-first-ramadan-as-a-convert-the-lengths-small-acts-of-kindness-can-go/)
- Rakipler: [Muslim Pro bülteni](https://natlawreview.com/press-releases/ramadan-2026-muslim-pro-launches-ramadan-re-charge-support-sustained-faith), [Pillars blog](https://thepillarsapp.com/blog/best-ramadan-apps), [Ramadan Challenge](https://apps.apple.com/us/app/-/id1006351719), [Quran.com](https://quran.com/en/ramadan2026), [Athan](https://apps.apple.com/app/id505858403), [ProductiveMuslim / Ramadan Legacy](https://productivemuslim.com/app-review-ramadan-legacy/)
- Sosyal medya: [TikTok @thepillarsapp örnekleri](https://www.tiktok.com/discover/pillars-prayer-app), [Third Sector Awards / Islamic Relief](https://www.thirdsectorawards.com/finalists/this-ramadan-were-all-thinking-about-one-thing-hns19cbw8x3bldh), [Islamic Relief](https://islamic-relief.org/news/islamic-relief-kicks-off-ramadan-food-packs-for-over-500000-people-in-34-countries/), [Arab News](https://www.arabnews.com/node/2636507), [Comscore](https://www.comscore.com/chi/Insights/Infographics/Fast-Facts-2026-Ramadan-and-Raya-celebrations-on-social-media), [TikTok Newsroom](https://newsroom.tiktok.com/celebrating-ramadan-2025-with-tiktok?lang=en-GB), [TikTok Ads](https://ads.tiktok.com/business/ms/blog/the-beautiful-wait-understanding-ramadan-on-tiktok)


---

## biz

RAMAZAN VE İBADET ENVANTERİ: SAAT TARİH'TE BUGÜN NE VAR (25 Aralık 2026, yalnız depodaki koddan)

Kaynak notu: Bütün bulgular /home/user/datetimehour deposundaki koddan geliyor; web'e bakılmadı. "Doğrulanamadı" yazanlar cihazda ya da dış kaynakta denenmedi. Kısaltmalar: A = mobile/android/app/src/main/kotlin/tr/bumba/time/, I = mobile/ios/App/Sources/.

Genel kural: Vakitler kapalıyken bütün ibadet bölümü gizli. Tümü'ndeki İbadet kareleri `feature = Tab.PRAYER` taşır, `visible()` bunları süzer (A/AllScreen.kt:163-172, 213). Vakitler tanıtımda yalnız tr, ar, id, ur, fa, bn dillerinde soruluyor (A/Onboarding.kt:99). Hazır düzen de yalnız bu dillerde Vakitler'i alt çubuğa koyuyor (A/Onboarding.kt:150).

## 1) Ramazan özellik envanteri

| Özellik | iOS | Android | Site | Doğru çalıştığı yer ve dil | Nerede, kaç dokunuş | Kanıt |
|---|---|---|---|---|---|---|
| İmsakiye (görsel, paylaşılır) | Var. Sade kart: yalnız imsak ve iftar sütunu, uygulama renginde, 390 pt | Var. Altı vakitli, yeşil-altın renkli tuval görseli, 1080 px | Var, il ve ilçe sayfalarında | 19 dil (metin `imsakiye.*`, sitede `prayer.im*`). Vakitler kullanıcının seçtiği yöntemle hesaplanıyor; Kemenag'da sahur sütunu ihtiyat imsakı | Vakitler › en altta "Daha fazla" › İmsakiye. Vakitler alt çubuktaysa 2 dokunuş. Tümü aramasında yok | A/PrayerScreen.kt:177; A/Imsakiye.kt:68-77, 150-157; I/PrayerTab.swift:459-500, 527; src/js/imsakiye.js:26-44 |
| İmsakiyedeki Ramazan tarihleri | Seçili hicri takvime kaydırılıyor | Seçili hicri takvime kaydırılıyor | Hep Diyanet tarihleri | Uygulamada Diyanet, Kemenag ya da ±1 gün; sitede kaydırma yok | — | A/Data.kt:137-139; I/CalendarData.swift:100; src/js/imsakiye.js:27 (`T.ramadans` sabit) |
| İftar/sahur sayacı (ikinci sayaç) | Var | Var | Yok | Hicri ayı 9 olan günlerde | Vakitler › Daha fazla › Ayrıntılar: 2 dokunuş, gizli kalıyor. Ana sayaçta "İftar" yazmıyor, "Akşam" yazıyor | A/PrayerScreen.kt:246, 292-300; I/PrayerTab.swift:148, 224-238 |
| "İftar" / "Sahur (imsak)" adı | Widget, Live Activity, Apple Watch | Widget, kalıcı bildirim | Yok | 19 dil (`live.iftar`, `live.sahur`) | Kilit ekranı anahtarı (`live.prayer`) varsayılan kapalı, Bildirimler ayarında | A/Place.kt:237-241; A/Widgets.kt:85; A/LiveNotifications.kt:31, 138-141; I/LiveActivities.swift:127-129; I/Schedule.swift:41; mobile/ios/Watch/Sources/WatchApp.swift:34-38 |
| Vakit bildirimi ve ezan | Var. Ezan bildirim sesi olarak çalıyor; tam ezan yalnız uygulama açıkken | Var. Ezan ön plan hizmetinden çalıyor (`AdhanService`) | Yok | İki ezan kaydı: Azeez 5 sn ve Medine. Ramazan'da bildirim metni "İftar" demiyor | Vakitler › zil düğmesi: 1 dokunuş | A/PrayerAlerts.kt:96; A/AdhanService.kt:24; I/PrayerNotifier.swift:140, 233 |
| Sahur için gerçek alarm | Var (iOS 26 ve sonrası, AlarmKit) | Var | Yok | Seçilen her vakit için, önümüzdeki 3 gün | Bildirim ayarları içinde | A/PrayerExtras.kt:235; I/PrayerExtras.swift:240 |
| Ramazan'a kalan gün | Var | Var | Sitede `/geri-sayim/ramazan/` var | Vakitler'deki "Yaklaşan:" satırı ve Dini günler sayfası | Vakitler sayfasında görünür | A/WorshipExtras.kt:130-137, 160-163 |
| Zamanlayıcıda hazır hedefler (Ramazan, bayramlar) | Var | Var | — | Vakitler kapalıyken de görünüyor; 23 Nisan, 19 Mayıs, 30 Ağustos ve 29 Ekim ile aynı listede | Tümü › Zamanlayıcı | A/TimerScreen.kt:122-131; I/Countdowns.swift:97 |
| Takvimde Ramazan gölgesi | Var | Var | Var (yıllık takvim) | Yalnız Vakitler açıksa (`CalView.religious`) | Takvim sekmesi | A/CalendarScreen.kt:228, 304, 469 |
| Günün duası (Ramazan) | Var | Var | Yok | Kur'an dualarından sırayla, Ramazan'ın günü sayısına göre | İbadet › Okumalar: 2-3 dokunuş | A/Religion.kt:352-374; I/Religion.swift:392-423 |
| Oruç takibi, kaza orucu, sebep, hayız arası | Var | Var | Yok | İçinde bulunulan ya da son Ramazan'ın günleri | Vakitler'deki 4 kareden "Takip": 2 dokunuş | A/Religion.kt:630-719; I/Religion.swift:823-880 |
| Tebrik kartları ("Ramazan Kerim") | Var | Var | Yok | Ramazan'da kendiliğinden o vesile seçiliyor; Arapça satır var | Tümü › Gün ve plan, ayrıca İbadet sayfası | A/Greetings.kt:55-69, 99-107; I/Greetings.swift:88 |
| Kâbe canlı ve Cuma hutbesi bağlantısı | Var | Var | Var | YouTube yayını, `KSA Qur'an` kanalı | Tümü › İbadet: 2 dokunuş | A/Kaaba.kt:47-49 |
| Zekât ve fitre | Var | Var | Var | Fitre yalnız Diyanet TL'si (240 TL, 2026) ya da BAZNAS rupisi | Tümü › Zekât | A/Religion.kt:756-758, 845-858; src/data/fitre.json |
| Hicri takvim ayarı (Diyanet/Kemenag, ±1) | Var | Var | Sitede yalnız çeviricide | Endonezya'da Kemenag kendiliğinden; başka yerde Diyanet, elle ±1 | Vakitler › Daha fazla › Hesap yöntemi | A/Hijri.kt:22-70; I/Hijri.swift:10-63 |
| Hesap yöntemi ve Hanefî ikindi | 14 yöntem | 14 yöntem | 14 yöntem | Bölgeye göre varsayılan (aşağıda) | Hesap yöntemi sayfası | src/js/prayer-calc.js:208-226, 273-282; A/PrayerExtras.kt:77-81 |
| Endonezya'ya özel isbat akşamı bildirimi | Var | Var | — | Yalnız Kemenag takviminde, Şaban/Ramazan/Zilkade'nin 29'unda | Bildirimler | A/FeatureNotifier.kt:218-221 |
| Sünnet oruç bildirimleri | Var | Var | — | Varsayılan kapalı; Ramazan'da atlanıyor | Bildirimler | A/FeatureNotifier.kt:57, 602-618 |
| Kadir Gecesi ve Ramazan'ın ilk günü bildirimi | Var | Var | — | Takvim bildirimi, saat 09.00; yalnız Vakitler açıkken dini günler | Bildirimler › Takvim | A/FeatureNotifier.kt:163, 235 |
| Kur'an | Var | Var | Yok | Arapça (Tanzil) + İngilizce Pickthall meali. tr ve az'da Diyanet meal sitesine, id'de Kemenag'a bağlantı; diğer dillerde meal bağlantısı yok. İngilizce meal yalnız en ve de'de kendiliğinden açık | Vakitler kareleri: 2 dokunuş | A/Religion.kt:116, 123-130, 230 |
| Teravih, son on gece, itikâf, Kadir'e özel ekran | Yok | Yok | Yok | — | — | Kodda karşılığı bulunmadı (grep "teravih/tarawih" boş) |

## 2) Bölgesel uygunluk

**Türkiye**
- Güçlü:
  - Varsayılan Diyanet yöntemi, il/ilçe verisi ve Diyanet tarihleri.
  - Bayram namazı satırı (A/PrayerScreen.kt, `BayramRow`, yalnız Diyanet).
  - Fitre TL.
  - Kur'an'da Diyanet meal bağlantısı.
  - Kerahat, ezani saat ve ek vakitler.
  - Vakitler tanıtımda ilk soru, hazır düzende alt çubukta.
- Zayıf:
  - İftar sayacı Ayrıntılar'da gizli.
  - Ana sayaç ve vakit bildirimi "İftar" demiyor, "Akşam" diyor.
  - İmsakiye aramada çıkmıyor.

**Endonezya / Malezya**
- Güçlü:
  - Endonezya'da Kemenag yöntemi varsayılan (20°/18°, ihtiyat dakikaları, ihtiyat imsakı satırı, duha) (prayer-calc.js:221, 275).
  - Kemenag hicri takvimi ve isbat bildirimi.
  - İmsakiyede sahur sütunu ihtiyat imsakı (A/Imsakiye.kt:74-76).
  - BAZNAS fitrahı (Rp).
  - Kur'an'da Kemenag bağlantısı.
  - Endonezce imsakiye başlığı yerel ("Jadwal Imsakiyah").
- Zayıf:
  - Malezya, Singapur ve Brunei'de yöntem Singapur (20/18), ama ihtiyat dakikası yok. JAKIM'ın ihtiyat kuralı doğrulanamadı.
  - Malezya'da hicri takvim Diyanet; Kemenag yalnız Endonezya saat diliminde kendiliğinden geliyor (A/Hijri.kt:65).
  - Malayca arayüz dili yok: uygulama İngilizce açılıyor, Vakitler sorulmuyor.
  - Endonezya'da Ramazan 1448 başlangıcı Kemenag verisinde yok; MABIMS hesabından geliyor (src/data/hijri-id.json'da yalnız 1448-10 = 10.03.2027 var). Başlangıç tarihi doğrulanamadı.

**Güney Asya (Pakistan, Hindistan, Bangladeş)**
- Güçlü:
  - Karaçi yöntemi + Hanefî ikindi varsayılan; Kerala'da Şâfiî (prayer-calc.js:277-280).
  - ur ve bn'de Vakitler ilk soru.
- Zayıf:
  - Hicri takvim varsayılanı Diyanet (Türkiye). Bu ülkelerde Ramazan ve bayram çoğu yıl bir gün sonra başlıyor; uygulama bunu yalnız elle ±1 ayarıyla karşılıyor, bölgeye göre kendiliğinden yapmıyor. Sonuç: "Ramazan" algılaması, iftar/sahur etiketi ve oruç takibi günleri kayabilir.
  - Yerel takvimlerdeki "sehri sonu" ihtiyatı yok (yalnız Kemenag'da var).
  - Kur'an meali Urduca ve Bengalce değil, İngilizce; o da kendiliğinden kapalı.
  - Hintçe arayüzde Vakitler sorulmuyor (hi, `PRAYER_FIRST_LANGS` listesinde değil).
  - Fitre TL gösteriliyor, yerel para birimi yok.

**Arap dünyası**
- Güçlü:
  - Arapça arayüz ve Vakitler ilk soru.
  - Umm al-Qura, Mısır, Körfez, Kuveyt ve Katar yöntemleri seçilebilir.
  - Kâbe canlı.
  - Arapça tebrik satırı.
- Zayıf (en büyük risk):
  - Suudi Arabistan, Körfez, Mısır ve Fas için bölge varsayılanı yok; varsayılan Diyanet (prayer-calc.js:281). Diyanet'in Türkiye'ye özgü temkin düzeltmeleri de ekleniyor: akşam +7,9 dk, güneş −7,1 dk (prayer-calc.js:20). Bu yüzden iftar, yerel ezandan yaklaşık 8 dk sonra görünür; kullanıcı ile cami arasında çelişki çıkar.
  - Umm al-Qura'da yatsı hep akşam +90 dk; Ramazan'daki 120 dk kuralı kodda yok (prayer-calc.js:212, "120" araması boş).
  - Hicri takvim Diyanet; Suudi Umm al-Qura ile bir gün fark olabilir, yalnız elle ±1 ile düzeliyor.
  - Fitre TL.

**Yüksek enlem: Avrupa ve Kuzey Amerika**
- Güçlü:
  - Açı oluşmadığında "gecenin yedide biri" kuralı devreye giriyor; site, Swift ve Kotlin'de aynı (prayer-calc.js:67-72; SaatCore PrayerTimes.swift:182; core PrayerTimes.kt:186).
  - ISNA, Fransa (12°) ve Rusya yöntemleri var.
  - Ramazan 2027, 8 Şubat – 8 Mart arasına düşüyor (src/data/holidays.json); bu tarihlerde 60° kuzeye kadar açılar oluşur, bu Ramazan için kural pek devreye girmez.
- Zayıf:
  - Varsayılan yine Diyanet ve temkin düzeltmeleri. Kuzey Amerika'da ISNA, Fransa'da UOIF gibi bölge varsayılanı yok.
  - Yüksek enlem kuralı seçilemiyor (orta gece, açıya göre, en yakın enlem yok). Ramazan yaza kaydıkça sorun olacak.
  - en, fr, de, ru arayüzlerinde Vakitler sorulmuyor. Batı'daki Müslüman, Vakitler'i "Ekle" menüsünden ya da Tümü'nden kendisi bulmak zorunda.
  - Kerahat ve ezani saat gibi Türkiye kavramları Diyanet yöntemindeki herkese görünüyor.

## 3) Ramazan'da kafa karıştırabilecekler

1. **Aynı bilgi farklı yerlerde farklı adla:** Widget, Live Activity, Watch ve kalıcı bildirim "İftar" diyor. Vakitler'in ana sayacı ve vakit bildirimi "Akşam" diyor. Asıl iftar sayacı Daha fazla › Ayrıntılar'da gizli (A/PrayerScreen.kt:74, 246). Ramazan'da en çok aranacak ekran iki dokunuş derinde.
2. **İmsakiye gizli:** Vakitler sayfasının en altındaki "Daha fazla" listesinde. Tümü'nün aramasına "imsakiye/iftar/sahur" kelimesi yok (A/AllScreen.kt:163-172; `words` alanında geçmiyor).
3. **İki farklı imsakiye:** iOS iki sütunlu sade kart, Android altı vakitli süslü görsel, site üçüncü bir tasarım. Paylaşılan görseller platforma göre farklı. Site imsakiyesi hicri ayardan habersiz (hep Diyanet tarihleri).
4. **Ramazan'ın ne zaman başladığına iki kaynak karar veriyor:** Biri Diyanet tablosu artı kullanıcının ayarı, öteki sitenin sabit tarihleri. Güney Asya ve Suudi Arabistan'da kendiliğinden bir gün fark ayarı yok. Hilal ayarının yeri (Vakitler › Hesap yöntemi) Ramazan arayan biri için tahmin edilir değil.
5. **Tekrar eden girişler:**
   - Tebrik kartları hem Tümü › Gün ve plan'da hem İbadet sayfasında.
   - Dini günler üç yerde: Vakitler'deki "Yaklaşan" satırı, Takvim › Daha fazla, İbadet sayfası.
   - Halkalar (ortak zikir ve hatim) hem İbadet sayfasında "Gruplar" adıyla hem Tümü › Gruplar'da (A/PrayerScreen.kt:220-228).
6. **Müslüman olmayan kullanıcıya görünenler:** Zamanlayıcının hazır hedefleri Ramazan ve bayramları Vakitler kapalıyken de herkese gösteriyor (A/TimerScreen.kt:124). Dini günlerin geri kalanı Vakitler'e bağlı süzülüyor, bu liste süzülmüyor.
7. **Türkiye'ye özel ama herkese görünenler:**
   - Zamanlayıcı hedeflerinde 23 Nisan, 19 Mayıs, 30 Ağustos ve 29 Ekim bütün dillerde.
   - Fitre "240 TL", Diyanet hesap esasındaki herkese (Endonezya dışındaki herkes) gösteriliyor (A/Religion.kt:846-857).
   - Kandil adları birçok dilde Türkçe kökenli ("Regaib Kandil", Urducada "رغائب قندیلی"; src/i18n/en.json, ur.json `calendar.events`).
   - Tebrik sözlerinde Türkçe deyimler, ör. "On bir ayın sultanı" Arapçaya "سيّد الشهور" diye çevrilmiş (app-strings.json `greet.m.ramadan.2`).
   - Bayram namazı satırı yalnız Diyanet'te; başka yöntemi seçen ya da bölge varsayılanı Diyanet olmayan kullanıcı bayram sabahı bu satırı görmüyor.
8. **Ekrandaki "kıldım" işaretleri:** `track.inline` varsayılan açık (A/WorshipExtras.kt:198). Vakitler'i açan herkesin vakit listesinde bu işaretler çıkıyor; yalnız vakit görmek isteyen için kalabalık.
9. **Kur'an'da dil tutarsızlığı:** Meal ya Arapça + İngilizce ya da Türkçe/Endonezce dış bağlantı. Urduca, Bengalce, Fransızca, Rusça ve Malayca kullanıcı Ramazan'daki en temel ihtiyacında (meal) İngilizceye düşüyor; o da kapalı başlıyor.

Doğrulanamayanlar:
- Umm al-Qura'nın 1448 Ramazan başlangıcı.
- JAKIM ihtiyat dakikaları.
- Kemenag'ın 1 Ramazan 1448 tarihi.
- iOS'ta ezanın uygulama kapalıyken davranışı (cihazda denenmedi).
