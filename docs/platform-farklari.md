# iOS ve Android arasındaki farklar

Kural (27 Aralık 2026, patronun isteği): iOS ile Android arasında görünür fark olmaz. Bir platform bir şeyi
yapamıyorsa öbürü de aynı sınırda kalır. Bu listede yalnız kaçınılmaz farklar durur; her biri için karar patronda.

## Giderildi
- Hava tahmini: iki platformda 10 gün (Android Open-Meteo `forecast_days=10`, iOS WeatherKit en çok 10 gün).
- Hava ekranının düzeni: konum sağ üstte, tek satırda hissedilen ve D/Y, saatlik şerit, 10 günlük tahmin.

## Kalan farklar (kararı patronda)
Yalnız iPhone'da olanlar:
1. Alarm müziği telefondaki şarkıdan (Android'de Spotify/YouTube bağlantısı; Android'de alarm sesi sistemin zil sesi seçicisinden).
2. Odakta site engelleme (Ekran Süresi). Android yalnız uygulamayı engeller.
3. Hava uyarıları (WeatherKit resmî uyarıları). Open-Meteo'da yok.
4. Siri ve Kısayollar ifadeleri. Android'de simge kısayolları ve "saat uygulaması" istekleri var.
5. iCloud eşitleme. Android'de Google yedeği.
6. Duvar kâğıdından kesilmiş şeffaf widget. Android'de zeminsiz ve yarı saydam widget.
7. Dynamic Island ve Denetim Merkezi düğmeleri. Android'de kalıcı bildirim ve Hızlı Ayarlar.
8. Mac menü çubuğu, Apple TV, Vision Pro uygulamaları. Android'de Android TV.

Yalnız Android'de olanlar:
9. Vakitte telefonu sessize alma ve Cuma sessizi (iOS izin vermez).
10. Tam ezan: Android'de bildirim kapansa da sürer; iPhone'da uygulama kapalıyken en çok 30 sn.
11. Uygulamanın kendi alarm ekranı: kaydırarak durdurma, duvar kâğıdı, sallayınca erteleme, el feneri, çalarken geri tuşu kapalı (iPhone'da Apple'ın sistem ekranı; bunlar yalnız görev ekranında).
12. Alarm başına zil sesi, titreşim ve ses düzeyi; ışık görevi.
13. Gece modunda ışık sensörü (iOS sensörü vermez).
14. Diğer uygulamaların üstünde yüzen saat (iPhone'da resim içinde resim).
15. Ekran koruyucu (Daydream) ve Wear OS saat kadranı (Apple saat kadranı yaptırmaz).
16. Ekran görüntüsü uyarısı yalnız Android 14+ (iPhone'da her sürümde).

Farklı çalışanlar:
17. Hava verisi: iPhone Apple WeatherKit, Android Open-Meteo (simgeler ve düzen aynı; değerler biraz farklı olabilir).
18. Konuma bağlı hatırlatıcılar: iPhone'da var, Android'de ilk Play sürümünde kapalı.
19. Akıllı alarm: Android'de ekran kapalıyken de sürer; iPhone'da yalnız uygulama açıkken ya da uyku sesi çalarken.
20. Saat başı sesli saat: iPhone'da önceden kaydedilmiş ses dosyası (havalıda en çok 12 kayıt), Android'de anında konuşma.
21. Kilit ekranında canlı hava: iPhone en çok 8 saat tutar, Android sürekli.
