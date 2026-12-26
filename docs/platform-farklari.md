# iOS ve Android arasındaki farklar

Kural (27 Aralık 2026, patronun isteği): iOS ile Android arasında görünür fark olmaz. Bir platform bir şeyi
yapamıyorsa öbürü de aynı sınırda kalır. Bu listede yalnız kaçınılmaz farklar durur; her biri için karar patronda.

## Giderildi
- Hava tahmini: iki platformda 10 gün (Android Open-Meteo `forecast_days=10`, iOS WeatherKit en çok 10 gün).
- Hava ekranının düzeni: konum sağ üstte, tek satırda hissedilen ve D/Y, saatlik şerit, 10 günlük tahmin.

## Kalan farklar (kararı patronda)
| Konu | iOS | Android | Neden |
|---|---|---|---|
| Hava verisi kaynağı | Apple WeatherKit (+ Apple işareti) | Open-Meteo (+ atıf) | WeatherKit Android'de anahtarlı sunucu ucu ister |
| Alarm müziği | Telefondaki şarkıdan kesit | Spotify/YouTube bağlantısı | 31 Ekim 2026 kararı; iOS bağlantıyla alarm çaldıramaz |
| Vakitte sessize alma | Yok | Var | iOS uygulamaların telefonu sessize almasına izin vermez |
| Yüzen saat | Resim içinde resim | Diğer uygulamaların üstünde pencere | Sistem farkı |
| Odakta engelleme | Ekran Süresi (uygulama, kategori, site) | Kullanım erişimi (yalnız uygulama) | Sistem farkı |
| Alarm durdurma ekranı | AlarmKit'in sistem ekranı | Uygulamanın ekranı (kaydırarak, duvar kâğıdı, sallayınca erteleme) | iOS alarm ekranını değiştirtmez |
| Konuma bağlı hatırlatıcı | Var | İlk Play sürümünde kapalı | 5 Kasım 2026 kararı (arka planda konum beyanı) |
| Işık görevi, ses düzeyi ayarı | Yok | Var | iOS ışık sensörünü ve alarm sesini vermez |
| iCloud eşitleme | Var | Google yedeği | Sistem farkı |
| Kâbe/hava canlı etkinliği | Dynamic Island, Denetim Merkezi | Kalıcı bildirim, Hızlı Ayarlar | Sistem farkı |
| Ezan vakitte | Uygulama kapalıyken yalnız bildirim sesi (en çok 30 sn) | Tam ezan (ön plan hizmeti) | iOS arka planda ses çaldırmaz |
