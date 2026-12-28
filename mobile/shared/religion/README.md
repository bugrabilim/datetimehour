# Kur'an ve dua verisi

`node mobile/shared/gen-religion.mjs` bu klasördeki kaynaklardan uygulamalara dosyaları yazar
(`mobile/ios/App/Resources` ve `mobile/android/app/src/main/assets`): `quran-ar.txt`, `quran-en.txt`, `quran-tl.txt`,
`quran-meta.json`, `duas.json`. CI (`.github/workflows/mobile-checks.yml`) `--check` ile güncel mi diye denetler.

## Kaynaklar ve lisanslar (30 Ekim 2026)

| Dosya | Kaynak | Lisans / durum |
|---|---|---|
| `source/quran-simple.txt` | Tanzil Projesi, Quran Text Simple 1.1 (tanzil.net/download) | CC BY 3.0. Değiştirilmeden kopyalanabilir; kaynak (Tanzil Projesi) açıkça yazılmalı ve tanzil.net'e bağlantı verilmeli; telif bloğu türetilen dosyalarda korunmalı. `quran-ar.txt` sonunda blok aynen durur; uygulamalarda Kur'an listesinin ve her surenin altında atıf + tanzil.net bağlantısı var. |
| `source/quran-uthmani.txt` | Tanzil Projesi, Quran Text Uthmani 1.1 (tanzil.net/download; vakf ve secde işaretli) | CC BY 3.0, aynı şartlar (değiştirilmeden, atıf ve bağlantı, telif bloğu `quran-uth.txt` sonunda). Yalnız tecvit görünümünde. |
| `source/tajweed-hafs.json` | cpfair/quran-tajweed, `output/tajweed.hafs.uthmani-pause-sajdah.json` (github.com/cpfair/quran-tajweed) | CC BY 4.0, atıf uygulamada (`quran.tjCredit`). 2017 Tanzil metnine göre konumlar; `gen-religion.mjs` `alignTajweed` güncel metne taşır (6236 ayetin 6216'sı oturur, 20 ayet renksiz; 27 Aralık 2026). |
| `source/quran-data.js` | Tanzil Projesi, sure ve cüz bilgisi | CC BY 3.0 (aynı atıf). |
| `source/en.pickthall.txt` | M. M. Pickthall, *The Meaning of the Glorious Koran* (1930), Tanzil'deki dijital metin | Çevirmen 1936'da vefat etti: eser kamu malı. Tanzil'in çeviriler için "ticari olmayan kullanım" şartı vardır; Saat Tarih ticari değildir (30 Ekim 2026, sahibin kararı). Dosyanın başlık bloğu korunur. |
| `source/en.transliteration.txt` | Tanzil Projesi, "Transliteration" (en.transliteration, son güncelleme 6 Eylül 2010) | Tanzil çevirileri ticari olmayan kullanım için, kaynak belirtilerek; Saat Tarih ticari değildir. `quran-tl.txt` (27 Aralık 2026): işaretler sade yazıya çevrilir (altı çizili harf ā ī ū ḥ ṣ ṭ ḍ ẓ, "AA" ʿ), başlık bloğu korunur; Nâs 6'nın sonundaki yazım hatası düzeltilir. Uygulamada sure okurken "Latin harfleriyle okunuşu göster" (`quran.tl`, varsayılan kapalı). |
| `surahs-tr.json` | Türkçe sure adları (Diyanet yazımı) | Ad listesi, telif konusu değil. |
| `duas.json` | Dualar | Kur'an'dan olanlar (`quran`: ayet ve başlangıç sözcüğü) Tanzil metninden birebir alınır; diğerlerinin Arapçası yaygın metinlerden, okunuş ve anlamlar bu proje için yazıldı. |

**Türkçe meal yok.** Kamu malı ve özgün haliyle dijital bir Türkçe meal bulunamadı: Tanzil'deki Elmalılı metni
(`tr.yazir`) sonradan sadeleştirilmiş bir baskıdır, Diyanet meali Diyanet'in hakkıdır. Sahibin kararı (30 Ekim 2026):
lisansı doğrulanamazsa yalnız Arapça metin + Diyanet'in meal sitesine bağlantı. Uygulamalar Türkçe ve Azerice
arayüzde her ayet için `https://kuran.diyanet.gov.tr/kuran?sure=S&ayet=A&mode=kuran-meal` bağlantısını verir.
Almanca arayüzde İngilizce meal gösterilir (Henning çevirisinin yalnız taranmış baskıları var).

## Diller (31 Ekim 2026)

Esmaü'l-Hüsna, hadis, dualar (başlık, ne zaman, Kur'an dışı duaların anlamı), namaz rehberi ve günün sözü sitenin on dokuz
dilindedir (tr, en, de, az, ar, id, ur, fa, fr, ru, ja, ko, zh, fil, th, es, pt, hi, bn; `gen-religion.mjs` `LANGS`, eksik dilde durur). `esma.json`
satırı: `[Arapça, Türkçe okunuş, Latin okunuş, anlam tr, en, de, az, id, ur, fa, fr, ru, ja, ko, zh, fil, th, es, pt, hi, bn]`; Arapça arayüzde yalnız ad,
Farsça ve Urducada okunuş gösterilmez (ad Arapça yazıyla okunur). `sayings.json`: her dilin kendi atasözleri (yeni
dillerde 40'ar; es, pt, hi 4 Kasım 2026, bn 10 Kasım 2026). Kur'an'dan olan duaların anlamı İngilizce Pickthall mealidir: en, de, id, fr, ru, ja, ko, zh, fil, th, es, pt, hi, bn arayüzünde
gösterilir; Arapça yazılı dillerde (ar, fa, ur) gösterilmez. Yeni dillerin anlamları Saat Tarih çevirisidir
(gözden geçirme bekler; sahibin kararıyla dil işi bitince ajanlarla).

## Güncelleme

Tanzil metni güncellenirse (tanzil.net/updates) `source/` altındaki dosya değiştirilir ve `gen-religion.mjs`
yeniden çalıştırılır. Betik ayet sayısını (6236), sure sırasını, sure başlarını ve 30 cüzü denetler; Kur'an'dan
alınan duaların sözcük sırası metinde yoksa durur.

## Dil denetimi (3 Kasım 2026)

Ajanlarla gözden geçirme yapıldı (sahibin isteği). Türkçe/İngilizce kaynak: Esma anlamları (el-Muktedir İngilizcesi
"The Omnipotent", el-Muhsî "The Enumerator", el-Bâri "The Maker", es-Samed Türkçesi), namaz rehberi (vitir vacip,
secdeler arası tekbirler ve ikinci secdedeki tesbih), iki okunuş ve üç dua metni düzeltildi; hadislerin anlamı ve
kaynağı doğru bulundu. Arapça hadis metnindeki üç yazım kusuru gösterimde temizlenir (`cleanHadithAr`). Bütün dillerin din
içeriği (`esma`, `hadith`, `duas`, `guide`, `sayings`) de denetlendi (3 Kasım 2026; ayrıntı `docs/dil-denetimi-2026-11.md`).
