# Ekran düzeni ilkeleri (27 Aralık 2026)

Patronun Hava, Vakitler ve vakit bildirimleri sayfalarında yaptığı değişikliklerden çıkarıldı; bütün ekranlara uygulanır.
iOS ve Android aynı.

1. **Başlık yok.** Sekme ve araç ekranlarının en üstünde sayfa adı yazmaz; ne olduğu içerikten anlaşılır. Alt sayfada
   yalnız geri oku. (Hava, Vakitler, vakit bildirimleri.) Ayarların liste sayfalarında başlık kalır (yön bulmak için).
2. **Bağlam sağ üstte.** Konum ya da sayfanın tek denetimi (ekle, ayarlar) sağ üstte, köşeden içeride, en az 44/48 nokta
   dokunma alanı.
3. **Bir kahraman öğe.** Ekranın ana bilgisi büyük: sıcaklık, tarih ve sayaç, saat, sıradaki alarm, kalan süre.
4. **Açıklama metni ana ekranda yok.** İki satırı aşan not, renk açıklaması, kaynak yazısı "Nasıl çalışır?"a ya da
   "Daha fazla"ya gider.
5. **En altta en çok iki düğme.** Ana eylem ve "Daha fazla" yan yana, yarım genişlik, çerçeveli (Vakitler'deki gibi).
   Üstteki yazı bağlantısı biçimindeki "Daha fazla" kalkar.
6. **Seyrek kullanılan seçenek görünmez.** Az kullanılan anahtarlar ve listeler "Daha fazla" sayfasında; varsayılanlar
   açık, kullanıcıya iş bırakılmaz.
7. **Canlılık.** Konuya uyan sahne ya da hareket (hava sahnesi, Kâbe ve tavaf); hareketi azalt açıksa durur.
8. **Emoji yok.** Bayrak dahil; simgeler iki tonlu ya da Meteocons.

Geri alma: her ekran ayrı commit'te ("Ekran düzeni: …"); beğenilmeyen ekran `git revert <commit>` ile tek başına
geri alınır. Başlangıç noktası `03c8746`.


## "Daha fazla" penceresi (1 Ocak 2027)

Her "Daha fazla" alttan açılan aynı penceredir, başında "Daha fazla" başlığı; açılır menü, ortada pencere ya da ayrı sayfa kullanılmaz. Android `MoreSheet`, iOS `.moreSheet`; kareli içerik `MoreTilesContent` / `MoreTilesSheet`.
