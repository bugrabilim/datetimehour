# Uygulama ekranlarının gözden geçirilmesi (27 Aralık 2026, patronun isteği)

Sırayla bakılır; patron "tamam" deyince ekran bitti sayılır. iOS ve Android aynı tutulur (görünür fark yok).

Durum: ✓ patron onayladı · ◐ 27 Aralık gecesi ilkelere göre düzenlendi, patronun bakışını bekliyor · boş: değişmedi

İlkeler: `docs/tasarim-ilkeleri-2026-12.md`. Geri alma: `git revert <commit>`.

## Alt çubuk
1. ◐ Saat (saat ekranı) ve tam ekran saat
2. ✓ Hava (27 Aralık 2026, kilitlendi)
3. ◐ Takvim (ay görünümü, gün ayrıntısı, "Daha fazla": takvim yaprağı, dini günler, takvimler ve ülke)
4. ✓ Vakitler ana sayfası (27 Aralık 2026)
5. ◐ Dünya saatleri
6. ◐ Tümü (21 kare, arama, Ayarlar dişlisi)

## Vakitler altı
7. ✓ Vakit bildirimleri (27 Aralık 2026)
8. Vakitler › Daha fazla (Kıble, Kur'an, Zikirmatik, Takip, Ayrıntılar, paylaş, aylık, yöntem, imsakiye)
9. İbadet sayfası (diğer ibadet bölümleri)
10. Hesap yöntemi
11. Aylık çizelge, imsakiye
12. ◐ Kıble ve yakındaki camiler
13. ◐ Kur'an (sure listesi, sure sayfası)
14. ◐ Zikirmatik
15. ◐ Namaz ve oruç takibi
16. ◐ Okumalar (dualar, Esma, hadis)
17. ◐ Namaz rehberi
18. ◐ Kâbe canlı
19. ◐ Zekât, Miras, Elifba
20. ◐ Tebrik kartları
21. Ramazan kartı (yalnız Ramazan'da görünür)

## Süre ve alarm
22. ◐ Alarm (liste, düzenleyici, kapatma görevleri, alarm çalınca)
23. ◐ Zamanlayıcı (süre, aralık, tarihe kadar)
24. ◐ Kronometre
25. ◐ Uyku
26. ◐ Satranç saati

## Gün ve plan
27. ◐ Toplantı planlayıcı
28. ◐ Gruplar ve halkalar

## Gök ve dünya
29. ◐ Mevsimler (Ay, gece gökyüzü, Güneş yolu, fotoğraf ışığı)

## Ayarlar
30. Ayarlar ana sayfası
31. Alt çubuk
32. Bildirimler (genel)
33. Saat görünümü, kadranlar, widget galerisi
34. Uygulama rengi
35. Saat ekranını düzenle
36. İzinler
37. Dil
38. Hesap (giriş, kayıt, hesap sayfası, demo)
39. Rozetler
40. Hakkında, hata bildir, paylaş/QR

## İlk açılış
41. Tanıtım (söz, bilgi, hava, vakitler)

## 27 Aralık gecesi commit'leri (geri almak için)
- `0f5c4a1` ortak alt düğmeler, Saat
- `d8e4df0` Takvim
- `5c65521` Dünya saatleri
- `bb14398` Tümü ve araç sayfalarında başlık yok
- `999800a` Alarm
- `2ce41f8` Zamanlayıcı, Kronometre, Uyku
- `bc4b5fb` Mevsimler
- `caba750` ibadet sayfalarında başlık yok
- `6c306fe` kıble, zikirmatik, takip açıklamaları
