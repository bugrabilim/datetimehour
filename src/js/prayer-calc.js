/* Namaz vakitleri hesabı (astronomik; dış veri yok). Güneş konumu PrayTimes tarzı düşük duyarlıklı formüllerle.
   Yöntem: İmsak 18°, Yatsı 17° (Diyanet ile uyumlu), ikindi gölge katsayısı 1, resmî vakitlere uyum için küçük düzeltmeler.
   Tarayıcıda window.sthPrayer, Node'da module.exports olarak kullanılır. */
(function (root) {
  "use strict";
  var D2R = Math.PI / 180, R2D = 180 / Math.PI;
  var sin = function (d) { return Math.sin(d * D2R); };
  var cos = function (d) { return Math.cos(d * D2R); };
  var tan = function (d) { return Math.tan(d * D2R); };
  var asin = function (x) { return Math.asin(x) * R2D; };
  var acos = function (x) { return Math.acos(x) * R2D; };
  var acot = function (x) { return Math.atan(1 / x) * R2D; };
  var atan2 = function (y, x) { return Math.atan2(y, x) * R2D; };
  var fixAngle = function (a) { a = a - 360 * Math.floor(a / 360); return a; };
  var fixHour = function (h) { h = h - 24 * Math.floor(h / 24); return h; };

  var PARAMS = {
    fajr: 18, isha: 17, sunrise: 0.833, sunset: 0.833, asrFactor: 1,
    // dakika cinsinden düzeltmeler (resmî vakitlerle karşılaştırılarak ayarlandı)
    adj: { fajr: 0, sunrise: -7.1, dhuhr: 5.1, asr: 4.5, maghrib: 7.9, isha: 0.9 }
  };

  function julian(y, m, d) {
    if (m <= 2) { y -= 1; m += 12; }
    var A = Math.floor(y / 100), B = 2 - A + Math.floor(A / 4);
    return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + B - 1524.5;
  }
  function sunPos(jd) {
    var D = jd - 2451545.0;
    var g = fixAngle(357.529 + 0.98560028 * D);
    var q = fixAngle(280.459 + 0.98564736 * D);
    var L = fixAngle(q + 1.915 * sin(g) + 0.020 * sin(2 * g));
    var e = 23.439 - 0.00000036 * D;
    var RA = fixHour(atan2(cos(e) * sin(L), cos(L)) / 15);
    return { decl: asin(sin(e) * sin(L)), eqt: q / 15 - RA };
  }

  /* Bir gün için vakitler (yerel saat olarak ondalık saat). tz: UTC'ye göre saat farkı. */
  function times(y, m, d, lat, lon, tz, opt) {
    var P = opt || PARAMS;
    var jd = julian(y, m, d) - lon / (360);
    var midDay = function (t) { return fixHour(12 - sunPos(jd + t).eqt); };
    var angleTime = function (alt, t, ccw) { // alt: ufkun altındaki açı (derece, pozitif = altında)
      var decl = sunPos(jd + t).decl;
      var a = (-sin(alt) - sin(decl) * sin(lat)) / (cos(decl) * cos(lat));
      if (a < -1 || a > 1) return NaN;
      return midDay(t) + (ccw ? -1 : 1) * acos(a) / 15;
    };
    var asrTime = function (t) {
      var decl = sunPos(jd + t).decl;
      var altAbove = acot(P.asrFactor + tan(Math.abs(lat - decl)));
      return angleTime(-altAbove, t, false);
    };
    var base = 12 + tz - lon / 15;
    var t0 = { fajr: 5, sunrise: 6, dhuhr: 12, asr: 13, sunset: 18, isha: 18 };
    for (var k in t0) t0[k] = t0[k] / 24;
    var r = {
      fajr: angleTime(P.fajr, t0.fajr, true),
      sunrise: angleTime(P.sunrise, t0.sunrise, true),
      dhuhr: midDay(t0.dhuhr),
      asr: asrTime(t0.asr),
      maghrib: angleTime(P.sunset, t0.sunset, false),
      isha: angleTime(P.isha, t0.isha, false)
    };
    var off = tz - lon / 15;
    for (var n in r) r[n] = r[n] + off;
    // Yüksek enlemlerde (beyaz geceler) imsak/yatsı açısı hiç oluşmuyorsa: gecenin yedide biri kuralı.
    // Kullanıcı kural seçtiyse (P.highLat, 26 Aralık 2026; PrayTimes.org'daki yüksek enlem yöntemleri) imsak güneşten,
    // yatsı akşamdan gecenin şu payından uzak düşemez: "seventh" 1/7, "midnight" 1/2, "angle" açı/60.
    if (!isNaN(r.sunrise) && !isNaN(r.maghrib)) {
      var night = 24 - (r.maghrib - r.sunrise);
      var rule = P.highLat;
      if (!rule) {
        if (isNaN(r.fajr)) r.fajr = r.sunrise - night / 7;
        if (isNaN(r.isha)) r.isha = r.maghrib + night / 7;
      } else {
        var part = function (angle) { return rule === "midnight" ? 0.5 : rule === "angle" ? angle / 60 : 1 / 7; };
        var pf = night * part(P.fajr), pi = night * part(P.isha);
        if (isNaN(r.fajr) || r.sunrise - r.fajr > pf) r.fajr = r.sunrise - pf;
        if (isNaN(r.isha) || r.isha - r.maghrib > pi) r.isha = r.maghrib + pi;
      }
    }
    // Yatsı akşamdan sabit dakika sonra (Ümmü'l-Kura, Körfez, Katar)
    if (P.ishaMin) r.isha = r.maghrib + P.ishaMin / 60;
    var a = P.adj;
    r.fajr += a.fajr / 60; r.sunrise += a.sunrise / 60; r.dhuhr += a.dhuhr / 60;
    r.asr += a.asr / 60; r.maghrib += a.maghrib / 60; r.isha += a.isha / 60;
    return r;
  }

  /* Kıble (30 Ekim 2026): Kâbe'ye büyük daire başlangıç yönü (kuzeyden saat yönünde, derece) ve uzaklık (km) */
  var KAABA = { lat: 21.422487, lon: 39.826206 };
  function qibla(lat, lon) {
    var dl = KAABA.lon - lon;
    var bearing = fixAngle(atan2(sin(dl), cos(lat) * tan(KAABA.lat) - sin(lat) * cos(dl)));
    var c = sin(lat) * sin(KAABA.lat) + cos(lat) * cos(KAABA.lat) * cos(dl);
    var km = Math.acos(Math.max(-1, Math.min(1, c))) * 6371.0088;
    return { bearing: bearing, km: km };
  }

  /* Güneşin yüksekliği ve azimutu (derece; azimut kuzeyden saat yönünde) — UT ondalık saatinde */
  function sunAltAz(y, m, d, ut, lat, lon) {
    var p = sunPos(julian(y, m, d) + ut / 24);
    var H = 15 * (ut + p.eqt + lon / 15 - 12); // saat açısı
    var alt = asin(sin(lat) * sin(p.decl) + cos(lat) * cos(p.decl) * cos(H));
    var az = fixAngle(atan2(sin(H), cos(H) * sin(lat) - tan(p.decl) * cos(lat)) + 180);
    return { alt: alt, az: az };
  }

  /* Kıble saati: Güneşin kıble yönünde olduğu an (gölge kıbleye ters düşer); yerel ondalık saat, gündüz yoksa NaN.
     Gündüz 5 dk adımla taranır, azimut farkının işaret değiştirdiği aralık ikiye bölünür. */
  function qiblaTime(y, m, d, lat, lon, tz) {
    var q = qibla(lat, lon).bearing;
    var diff = function (ut) { var a = sunAltAz(y, m, d, ut, lat, lon); return { alt: a.alt, f: ((a.az - q + 540) % 360) - 180 }; };
    var step = 5 / 60, prev = diff(-tz);
    for (var ut = -tz + step; ut <= 24 - tz + 1e-9; ut += step) {
      var cur = diff(ut);
      if (prev.alt > 0 && cur.alt > 0 && prev.f <= 0 && cur.f > 0 && cur.f - prev.f < 90) {
        var lo = ut - step, hi = ut;
        for (var i = 0; i < 30; i++) { var mid = (lo + hi) / 2; if (diff(mid).f <= 0) lo = mid; else hi = mid; }
        return (lo + hi) / 2 + tz;
      }
      prev = cur;
    }
    return NaN;
  }

  /* Rashdul Qiblat (10 Kasım 2026, Endonezya araştırması): Güneş'in Kâbe'nin tam üstünden geçtiği iki an (Mayıs ve Temmuz).
     O anda Güneş'in göründüğü her yerde güneşe dönen kıbleye döner. Mayıs 15–31 ve Temmuz 5–31 arasında Kâbe'de öğle
     anında Güneş'i başucuna en yakın getiren gün seçilir; dönüş [Mayıs, Temmuz] UTC ms. Kemenag 2025–2027 ile aynı dakika. */
  function rashdulQiblat(y) {
    var noon = function (m, d) {
      var jd = julian(y, m, d), t = 12 - KAABA.lon / 15;
      for (var i = 0; i < 3; i++) t = 12 - sunPos(jd + t / 24).eqt - KAABA.lon / 15;
      return { jd: jd, t: t, zd: Math.abs(sunPos(jd + t / 24).decl - KAABA.lat) };
    };
    return [[5, 15, 31], [7, 5, 31]].map(function (r) {
      var best = null;
      for (var d = r[1]; d <= r[2]; d++) { var n = noon(r[0], d); if (!best || n.zd < best.zd) best = n; }
      return Math.round((best.jd - 2440587.5) * 86400000 + best.t * 3600000);
    });
  }

  /* Güneşin belli bir yüksekliğe (derece, ufkun üstü pozitif) sabah çıktığı ve akşam indiği an; yerel ondalık saat,
     o gün oluşmuyorsa NaN. Vakitlerdeki gibi düzeltmesiz, ikinci yaklaşımla (30 Ekim 2026: altın ve mavi saat). */
  function sunAltTimes(y, m, d, lat, lon, tz, alt) {
    var jd = julian(y, m, d) - lon / 360;
    var at = function (t, ccw) {
      var p = sunPos(jd + t);
      var a = (sin(alt) - sin(p.decl) * sin(lat)) / (cos(p.decl) * cos(lat));
      if (a < -1 || a > 1) return NaN;
      return fixHour(12 - p.eqt) + (ccw ? -1 : 1) * acos(a) / 15;
    };
    var rise = at(6 / 24, true), set = at(18 / 24, false);
    if (!isNaN(rise)) rise = at(rise / 24, true);
    if (!isNaN(set)) set = at(set / 24, false);
    var off = tz - lon / 15;
    return { rise: rise + off, set: set + off };
  }

  /* Geleneksel Hint zaman dilimleri (10 Kasım 2026, Hindistan araştırması §2.2; Drik Panchang Delhi 8 Kasım 2026 ile ±1 dk).
     Gün doğumu ve batımı Güneş −0,833° (düzeltmesiz). Gündüz 8 parçaya bölünür; Rahu Kaal, Yamaganda ve Gulika haftanın
     gününe göre birer parçadır. Abhijit gündüzün 15 muhurtasının 8.si, Brahma muhurta önceki gecenin (batış–doğuş) 15
     muhurtasının 14.sü. Dönüş yerel ondalık saat [başlangıç, bitiş] çiftleri; Güneş doğmuyor ya da batmıyorsa null. */
  var KAAL = { rahu: [8, 2, 7, 5, 6, 4, 3], yamaganda: [5, 4, 3, 2, 1, 7, 6], gulika: [7, 6, 5, 4, 3, 2, 1] };
  function hinduKaal(y, m, d, lat, lon, tz) {
    var t = sunAltTimes(y, m, d, lat, lon, tz, -0.833);
    var p = new Date(Date.UTC(y, m - 1, d - 1));
    var prev = sunAltTimes(p.getUTCFullYear(), p.getUTCMonth() + 1, p.getUTCDate(), lat, lon, tz, -0.833);
    if (!isFinite(t.rise) || !isFinite(t.set) || !isFinite(prev.set)) return null;
    var dow = Math.floor(julian(y, m, d) + 1.5) % 7; // 0 = pazar
    var part = (t.set - t.rise) / 8, mu = (t.set - t.rise) / 15, nmu = (t.rise + 24 - prev.set) / 15;
    var seg = function (n) { return [t.rise + (n - 1) * part, t.rise + n * part]; };
    return { sunrise: t.rise, sunset: t.set, rahu: seg(KAAL.rahu[dow]), yamaganda: seg(KAAL.yamaganda[dow]), gulika: seg(KAAL.gulika[dow]),
      abhijit: [t.rise + 7 * mu, t.rise + 8 * mu], brahma: [t.rise - 2 * nmu, t.rise - nmu] };
  }

  /* Altın saat (Güneş +6° ile −4° arası) ve mavi saat (−4° ile −6° arası); sabah ve akşam [başlangıç, bitiş] */
  var LIGHT = { golden: 6, edge: -4, blue: -6 };
  function lightHours(y, m, d, lat, lon, tz) {
    var g = sunAltTimes(y, m, d, lat, lon, tz, LIGHT.golden), e = sunAltTimes(y, m, d, lat, lon, tz, LIGHT.edge), b = sunAltTimes(y, m, d, lat, lon, tz, LIGHT.blue);
    return { blueAm: [b.rise, e.rise], goldenAm: [e.rise, g.rise], goldenPm: [g.set, e.set], bluePm: [e.set, b.set] };
  }

  /* Kerahat vakitleri (yaklaşık): Diyanet'in yayımladığı bir dakika ölçüsü yok; takvimlerde yaygın olan 45 dakika
     kullanılır. İşrak: güneş vaktinden 45 dk sonrasına; istiva: öğleden 45 dk önceden öğleye; isfirar: akşamdan
     45 dk önceden akşama. r: times() sonucu. */
  var KERAHAT_MIN = 45;
  function kerahat(r) {
    var k = KERAHAT_MIN / 60;
    return { israk: [r.sunrise, r.sunrise + k], istiva: [r.dhuhr - k, r.dhuhr], isfirar: [r.maghrib - k, r.maghrib] };
  }

  /* Bayram namazı (2. analiz #56): Diyanet'in yayımladığı bayram namazı saatleri güneş vaktinden 38 dakika sonradır
     (İstanbul 30.3.2025 07:22 ve Bursa 20.3.2026 07:38 ile birebir). Resmî saat il müftülüğünün duyurusudur. */
  var BAYRAM_MIN = 38;
  function bayram(r) { return r.sunrise + BAYRAM_MIN / 60; }

  /* Ek vakitler (2. analiz #59; Diyanet yayımlamaz, Türkiye Takvimi'nin tanımlarıyla yaklaşık): işrak ve isfirar Güneş
     ufkun 5° üstündeyken, iştibak-ı nücûm 10° ve işâ-i sânî 19° altındayken; dahve-i kübrâ imsak ile akşamın ortası;
     gece akşamdan imsaka kadar sayılır (ertesi günün imsakı yerine o günün imsakı, birkaç dakikalık fark): gece yarısı,
     teheccüd (son üçte birin başı), seher (son altıda birin başı). Saatler 0–24 dışına taşabilir (gece yarısından sonra). */
  var EXTRA = { israk: 5, istibak: -10, isaSani: -19 };
  function extraTimes(y, m, d, lat, lon, tz, r) {
    var up = sunAltTimes(y, m, d, lat, lon, tz, EXTRA.israk), st = sunAltTimes(y, m, d, lat, lon, tz, EXTRA.istibak),
      is2 = sunAltTimes(y, m, d, lat, lon, tz, EXTRA.isaSani);
    var night = r.fajr + 24 - r.maghrib;
    return {
      israk: up.rise, duha: (r.fajr + r.maghrib) / 2, isfirar: up.set, istibak: st.set, isaSani: is2.set,
      midnight: r.maghrib + night / 2, tahajjud: r.maghrib + night * 2 / 3, seher: r.maghrib + night * 5 / 6
    };
  }

  /* Hesap yöntemleri (30 Ekim 2026): Diyanet varsayılandır ve Türkiye'de resmî vakit odur. Diğerleri yaygın
     kurumların açılarıdır (PrayTimes.org ve kurumların yayımladığı değerler): imsak ve yatsı açısı, yatsı için akşamdan
     sonra sabit dakika (ishaMin), akşam için açı (maghrib; Caferî yöntemleri). Diyanet dışındakilerde dakika düzeltmesi
     yoktur. İkindi: gölge katsayısı 1 (asr-ı evvel; Şafiî, Mâlikî, Hanbelî ve Diyanet) ya da 2 (asr-ı sânî; Hanefî). */
  var METHODS = {
    diyanet: { fajr: 18, isha: 17, adj: PARAMS.adj },
    mwl: { fajr: 18, isha: 17 },
    isna: { fajr: 15, isha: 15 },
    egypt: { fajr: 19.5, isha: 17.5 },
    makkah: { fajr: 18.5, ishaMin: 90, ramadanIshaMin: 120 },
    karachi: { fajr: 18, isha: 18 },
    tehran: { fajr: 17.7, isha: 14, maghrib: 4.5 },
    jafari: { fajr: 16, isha: 14, maghrib: 4 },
    gulf: { fajr: 19.5, ishaMin: 90 },
    kuwait: { fajr: 18, isha: 17.5 },
    qatar: { fajr: 18, ishaMin: 90 },
    singapore: { fajr: 20, isha: 18 },
    /* Kemenag (Endonezya, 10 Kasım 2026; docs/arastirma-endonezya-2026-11.md 1.1): imsak 20°, yatsı 18°, güneş ve akşamda
       ufuk 1° altı (alçak yerler; yaylada Kemenag 2° alıyor, eşik bilinmediği için uygulanmaz), ihtiyat dakikaları,
       başlangıçlar yukarı, güneş aşağı yuvarlanır; ayrıca imsak uyarısı (sabahtan 10 dk önce) ve duha (Güneş +4,5°,
       +2 dk) satırları. Kemenag'ın SIHAT tablolarıyla 7 şehirde 213 günün %97'si birebir, hepsi ±1 dk. */
    kemenag: { fajr: 20, isha: 18, sunrise: 1, maghrib: 1, adj: { fajr: 2, sunrise: -2, dhuhr: 3, asr: 2, maghrib: 2, isha: 2 }, round: "ceil", imsakMin: 10, duhaAlt: 4.5, duhaMin: 2 },
    france: { fajr: 12, isha: 12 },
    russia: { fajr: 16, isha: 15 }
  };
  var METHOD_IDS = Object.keys(METHODS);
  var ZERO_ADJ = { fajr: 0, sunrise: 0, dhuhr: 0, asr: 0, maghrib: 0, isha: 0 };
  /** Yöntem ve ikindi seçiminden times() parametresi; bilinmeyen yöntem Diyanet sayılır. */
  function methodParams(id, hanafi) {
    if (id === "diyanet" || !METHODS[id]) { if (!hanafi) return PARAMS; id = "diyanet"; }
    var m = METHODS[id];
    return {
      fajr: m.fajr, isha: m.isha || 0, ishaMin: m.ishaMin || 0, sunrise: m.sunrise || 0.833, sunset: m.maghrib || 0.833,
      asrFactor: hanafi ? 2 : 1, adj: m.adj || ZERO_ADJ, round: m.round || "", imsakMin: m.imsakMin || 0,
      duhaAlt: m.duhaAlt || 0, duhaMin: m.duhaMin || 0, ramadanIshaMin: m.ramadanIshaMin || 0
    };
  }
  /* Güne özel parametre (26 Aralık 2026, Ramazan rakip analizi #2–#3): Ümmü'l-Kura'da Ramazan'da yatsı akşamdan 120 dk
     sonra (ramadanIshaMin); kullanıcının dakika düzeltmesi (user: {fajr, sunrise, dhuhr, asr, maghrib, isha}, ±dakika)
     yöntemin düzeltmesine eklenir. Değişiklik yoksa aynı nesne döner. */
  var HIGH_LAT = ["seventh", "midnight", "angle"];
  function dayParams(P, ramadan, user, highLat) {
    P = P || PARAMS;
    var useR = !!(ramadan && P.ramadanIshaMin);
    var hasU = false;
    if (user) for (var k in user) if (user[k]) hasU = true;
    var useL = HIGH_LAT.indexOf(highLat) >= 0;
    if (!useR && !hasU && !useL) return P;
    var q = {};
    for (var n in P) q[n] = P[n];
    if (useL) q.highLat = highLat;
    if (useR) q.ishaMin = P.ramadanIshaMin;
    if (hasU) {
      var a = P.adj || ZERO_ADJ, b = {};
      for (var j in ZERO_ADJ) b[j] = (a[j] || 0) + ((user && user[j]) || 0);
      q.adj = b;
    }
    return q;
  }

  /* Ondalık saati gece yarısından dakikaya çevirir: "ceil" yönteminde (Kemenag) başlangıçlar yukarı, güneş aşağı
     yuvarlanır (milyonda bir dakikalık kayan nokta payıyla); diğerlerinde en yakın dakika. */
  var EPS_MIN = 1e-6;
  function toMin(v, P, key) {
    if (v == null || !isFinite(v)) return null;
    var x = v * 60;
    if (P && P.round === "ceil") return key === "sunrise" ? Math.floor(x + EPS_MIN) : Math.ceil(x - EPS_MIN);
    return Math.round(x);
  }
  /* Yöntemin ek satırları (yalnız Kemenag): imsak uyarısı = sabah − imsakMin, duha = Güneş duhaAlt° + duhaMin dk;
     dakika olarak, yoksa null. fajrMin: toMin ile yuvarlanmış sabah. */
  function methodRows(y, m, d, lat, lon, tz, P, fajrMin) {
    if (!P || !P.imsakMin) return null;
    var du = sunAltTimes(y, m, d, lat, lon, tz, P.duhaAlt).rise;
    return {
      imsak: fajrMin == null ? null : fajrMin - P.imsakMin,
      duha: isFinite(du) ? toMin(du + P.duhaMin / 60, P, "duha") : null
    };
  }

  /* Bölgeye göre varsayılan yöntem (10 Kasım 2026; 26 Aralık 2026 Ramazan rakip analizi #1 ile genişledi): kullanıcı yöntem
     seçmediyse yerin saat dilimine (Kerala için koordinata) bakılır. Endonezya Kemenag; Malezya, Singapur, Brunei Singapur
     (20°/18°); Pakistan, Hindistan, Bangladeş, Afganistan Karaçi + Hanefî (Kerala ve Lakşadvip'te standart ikindi);
     Suudi Arabistan ve Yemen Ümmü'l-Kura; BAE, Umman, Bahreyn Körfez; Kuveyt Kuveyt; Katar Katar; Mısır, Libya, Sudan,
     Suriye, Lübnan, Ürdün, Filistin Mısır; İran Tahran; Fas, Cezayir, Tunus MWL; ABD ve Kanada ISNA; Rusya Rusya;
     Türkiye, Kuzey Kıbrıs, Azerbaycan ve Orta Asya Diyanet (değişmedi; kurumların yöntemi doğrulanmadı). Diğer her yerde
     arayüz Türkçe ya da Azericeyse Diyanet (yurt dışındaki Türk camileri Diyanet vaktini kullanır), değilse MWL (18°/17°,
     Diyanet'in temkin dakikaları olmadan). Kimsenin mezhebi sorulmaz; seçim her zaman değiştirilebilir. */
  var REGION_TZ = {
    "Asia/Jakarta": "ID", "Asia/Pontianak": "ID", "Asia/Makassar": "ID", "Asia/Jayapura": "ID", "Asia/Ujung_Pandang": "ID",
    "Asia/Kuala_Lumpur": "MY", "Asia/Kuching": "MY", "Asia/Singapore": "SG", "Singapore": "SG", "Asia/Brunei": "BN",
    "Asia/Karachi": "PK", "Asia/Kolkata": "IN", "Asia/Calcutta": "IN", "Asia/Dhaka": "BD", "Asia/Dacca": "BD", "Asia/Kabul": "AF",
    "Europe/Istanbul": "TR", "Asia/Istanbul": "TR", "Turkey": "TR", "Asia/Famagusta": "TR",
    "Asia/Riyadh": "SA", "Asia/Aden": "YE", "Asia/Dubai": "AE", "Asia/Muscat": "OM", "Asia/Bahrain": "BH",
    "Asia/Kuwait": "KW", "Asia/Qatar": "QA",
    "Africa/Cairo": "EG", "Egypt": "EG", "Africa/Tripoli": "LY", "Libya": "LY", "Africa/Khartoum": "SD",
    "Asia/Damascus": "SY", "Asia/Beirut": "LB", "Asia/Amman": "JO", "Asia/Gaza": "PS", "Asia/Hebron": "PS",
    "Asia/Tehran": "IR", "Iran": "IR",
    "Africa/Casablanca": "MA", "Africa/El_Aaiun": "MA", "Africa/Algiers": "DZ", "Africa/Tunis": "TN",
    "Asia/Baku": "AZ", "Asia/Tashkent": "UZ", "Asia/Samarkand": "UZ", "Asia/Almaty": "KZ", "Asia/Qostanay": "KZ",
    "Asia/Qyzylorda": "KZ", "Asia/Aqtobe": "KZ", "Asia/Aqtau": "KZ", "Asia/Atyrau": "KZ", "Asia/Oral": "KZ",
    "Asia/Bishkek": "KG", "Asia/Dushanbe": "TJ", "Asia/Ashgabat": "TM",
    "America/New_York": "US", "America/Chicago": "US", "America/Denver": "US", "America/Phoenix": "US",
    "America/Los_Angeles": "US", "America/Anchorage": "US", "America/Detroit": "US", "America/Boise": "US",
    "America/Indiana/Indianapolis": "US", "America/Kentucky/Louisville": "US", "America/Juneau": "US", "Pacific/Honolulu": "US",
    "US/Eastern": "US", "US/Central": "US", "US/Mountain": "US", "US/Pacific": "US",
    "America/Toronto": "CA", "America/Montreal": "CA", "America/Vancouver": "CA", "America/Edmonton": "CA",
    "America/Winnipeg": "CA", "America/Halifax": "CA", "America/St_Johns": "CA", "America/Regina": "CA", "America/Moncton": "CA",
    "Europe/Moscow": "RU", "Europe/Kaliningrad": "RU", "Europe/Samara": "RU", "Europe/Volgograd": "RU", "Europe/Saratov": "RU",
    "Europe/Ulyanovsk": "RU", "Europe/Astrakhan": "RU", "Europe/Kirov": "RU", "Asia/Yekaterinburg": "RU", "Asia/Omsk": "RU",
    "Asia/Novosibirsk": "RU", "Asia/Barnaul": "RU", "Asia/Tomsk": "RU", "Asia/Novokuznetsk": "RU", "Asia/Krasnoyarsk": "RU",
    "Asia/Irkutsk": "RU", "Asia/Yakutsk": "RU", "Asia/Vladivostok": "RU", "W-SU": "RU"
  };
  var REGION_METHOD = {
    SA: "makkah", YE: "makkah", AE: "gulf", OM: "gulf", BH: "gulf", KW: "kuwait", QA: "qatar",
    EG: "egypt", LY: "egypt", SD: "egypt", SY: "egypt", LB: "egypt", JO: "egypt", PS: "egypt",
    IR: "tehran", MA: "mwl", DZ: "mwl", TN: "mwl", US: "isna", CA: "isna", RU: "russia",
    TR: "diyanet", AZ: "diyanet", UZ: "diyanet", KZ: "diyanet", KG: "diyanet", TJ: "diyanet", TM: "diyanet"
  };
  function regionOf(tz) { return REGION_TZ[tz] || ""; }
  /* lang: arayüz dili (isteğe bağlı); tablodaki bölgelerde etkisiz. */
  function defaultMethod(tz, lat, lon, lang) {
    var r = regionOf(tz);
    if (r === "ID") return { m: "kemenag", h: 0 };
    if (r === "MY" || r === "SG" || r === "BN") return { m: "singapore", h: 0 };
    if (r === "PK" || r === "IN" || r === "BD" || r === "AF") {
      var shafii = r === "IN" && lat >= 8 && lat <= 12.8 && lon >= 71.5 && lon <= 77.4; // Kerala ve Lakşadvip
      return { m: "karachi", h: shafii ? 0 : 1 };
    }
    if (REGION_METHOD[r]) return { m: REGION_METHOD[r], h: 0 };
    return { m: (lang === "tr" || lang === "az") ? "diyanet" : "mwl", h: 0 };
  }

  var api = { times: times, PARAMS: PARAMS, METHODS: METHODS, METHOD_IDS: METHOD_IDS, methodParams: methodParams, dayParams: dayParams, HIGH_LAT: HIGH_LAT, toMin: toMin, methodRows: methodRows, regionOf: regionOf, defaultMethod: defaultMethod, julian: julian, sunPos: sunPos, qibla: qibla, qiblaTime: qiblaTime, rashdulQiblat: rashdulQiblat, sunAltAz: sunAltAz, KAABA: KAABA, sunAltTimes: sunAltTimes, lightHours: lightHours, LIGHT: LIGHT, hinduKaal: hinduKaal, KAAL: KAAL, kerahat: kerahat, KERAHAT_MIN: KERAHAT_MIN, bayram: bayram, BAYRAM_MIN: BAYRAM_MIN, extraTimes: extraTimes, EXTRA: EXTRA };
  if (typeof module !== "undefined" && module.exports) module.exports = api;
  else root.sthPrayer = api;
})(typeof window !== "undefined" ? window : globalThis);
