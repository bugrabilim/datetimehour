# iOS ve Android arasındaki farklar

Kural (27 Aralık 2026, patronun isteği): iOS ile Android arasında görünür fark olmaz. Bir platform bir şeyi
yapamıyorsa öbürü de aynı sınırda kalır. Bu listede yalnız kaçınılmaz farklar durur; her biri için karar patronda.

## Giderildi
- Hava tahmini: iki platformda 10 gün (Android Open-Meteo `forecast_days=10`, iOS WeatherKit en çok 10 gün).
- Hava ekranının düzeni: konum sağ üstte, tek satırda hissedilen ve D/Y, saatlik şerit, 10 günlük tahmin.
- 27 Aralık 2026 eşitlemesi (patronun kararı: "Hepsi kalksın, 9-10 kalsın", "Apple'da kalsın"):
  - Alarm müziği: Android'de de telefondaki şarkı (30 sn'lik bölüm); Spotify/YouTube bağlantısı kalktı.
  - Odakta site engelleme (iPhone) kalktı; iki platformda uygulama engelleme.
  - WeatherKit resmî hava uyarı kartı (iPhone) kalktı.
  - Android'in kendi alarm ekranındaki eklentiler kalktı: kaydırarak durdurma, duvar kâğıdı, sallayınca erteleme, el feneri,
    geri tuşu kapatma, ses/güç tuşu, kapanınca uygulama açma, ertelemek için görev. iPhone görev ekranında da duvar kâğıdı
    ve el feneri kalktı.
  - Alarm başına titreşim ve ses düzeyi ile ışık görevi (Android) kalktı; zil sesi seçimi iki platformda var.
  - Gece modunda ışık sensörü (Android) kalktı.
  - Konuma bağlı hatırlatıcılar iki platformda kapalı.
  - Akıllı alarm iki platformda yalnız uygulama açıkken ya da uyku sesi çalarken.
  - Kilit ekranında canlı hava iki platformda en çok 8 saat, uygulama açılınca yeniden başlar.

## Kalan farklar
Patronun kararıyla kalanlar:
- Vakitte telefonu sessize alma ve Cuma sessizi 27 Aralık 2026'da Android'den de kalktı (iOS izin vermediği için iki platform eşit).
- Tam ezan: Android'de bildirim kapansa da sürer; iPhone'da uygulama kapalıyken en çok 30 sn.
- Hava verisi: iPhone Apple WeatherKit, Android Open-Meteo (simgeler ve düzen aynı; değerler biraz farklı olabilir).

Platformun karşılığıyla karşılanan, değişmeyenler:
- Siri ve Kısayollar ifadeleri; Android'de simge kısayolları ve "saat uygulaması" istekleri.
- iCloud eşitleme; Android'de Google yedeği.
- Duvar kâğıdından kesilmiş şeffaf widget (iPhone); Android'de zeminsiz ve yarı saydam widget.
- Dynamic Island ve Denetim Merkezi düğmeleri; Android'de kalıcı bildirim ve Hızlı Ayarlar.
- Mac menü çubuğu, Apple TV, Vision Pro; Android'de Android TV.
- Diğer uygulamaların üstünde yüzen saat (Android); iPhone'da resim içinde resim.
- Ekran koruyucu (Daydream) ve Wear OS saat kadranı (Apple saat kadranı yaptırmaz).
- Ekran görüntüsü uyarısı yalnız Android 14+ (iPhone'da her sürümde).
- Saat başı sesli saat: iPhone'da önceden kaydedilmiş ses dosyası (havalıda en çok 12 kayıt), Android'de anında konuşma.
- Kilit ekranında saat ve hava saatte: iPhone'daki etkinlik Apple Watch'ın akıllı yığınında kendiliğinden görünür (watchOS 11+); Android'in kalıcı bildirimleri Wear OS'a aktarılmaz (sistem kuralı), saatte aynı bilgiyi "Saat, tarih ve hava" kutucuğu ve komplikasyonu verir.
