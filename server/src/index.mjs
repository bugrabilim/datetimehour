/* Saat Tarih üyelik sunucusu (hesap.time.bumba.tr; standart madde 7). Site (time.bumba.tr) statik kalır; giriş, kayıt
   ve hesap sayfası, uygulamaların API'si, ortak üyelik servisinin ürün uçları ve zamanlanmış görev uçları buradadır.
   Zorunlu ayarlardan biri eksikse üyelik kapalı açılır: sayfalar "üyelik şu an kapalı" der, uçlar 503 döner. */
import http from "node:http";
import crypto from "node:crypto";
import pg from "pg";
import { betterAuth } from "better-auth";
import { toNodeHandler, fromNodeHeaders } from "better-auth/node";
import { loadConfig, normLang } from "./config.mjs";
import { createMailer, readUnsubscribeToken, choiceToken } from "./mail.mjs";
import { authOptions } from "./auth.mjs";
import { migrate } from "./migrate.mjs";
import { createMetrics } from "./metrics.mjs";
import { runCleanup } from "./cleanup.mjs";
import { runCelebrations } from "./celebrate.mjs";
import { createCenter } from "./center.mjs";
import { createRelay } from "./relay.mjs";
import { createAccounts, profileOf } from "./accounts.mjs";
import { createRecords } from "./records.mjs";
import { linkedRoutes } from "./linked.mjs";
import { validateProfile, checkPhoto, passwordChecks } from "./profile.mjs";
import { createLimiter, ipOf } from "./limit.mjs";
import { readJson, send, json } from "./http.mjs";
import { webRoutes } from "./web.mjs";
import { panelRoutes } from "./panel.mjs";
import { createConsent } from "./consent.mjs";
import { validateFeedback, feedbackMail } from "./feedback.mjs";
import { createCircles } from "./circles.mjs";
import { createGroups } from "./groups.mjs";
import { createModeration, modToken } from "./moderation.mjs";
import { createDeletion } from "./deletion.mjs";

const SEC_HEADERS = {
  "Strict-Transport-Security": "max-age=31536000",
  "X-Content-Type-Options": "nosniff",
  "Referrer-Policy": "no-referrer",
  "Permissions-Policy": "camera=(), microphone=(), geolocation=()",
};

async function ensureAdmin(auth, pool, email) {
  if (!email) return;
  const r = await pool.query(`select id from "user" where lower(email) = $1`, [email]);
  if (!r.rowCount) {
    const u = await (await auth.$context).internalAdapter.createUser({ email, name: "admin", emailVerified: true, lang: "tr", celebrate: false, anaUrun: false });
    await pool.query(`update "user" set role = 'admin', "uyeNo" = null where id = $1`, [u.id]);
  } else {
    await pool.query(`update "user" set role = 'admin', name = 'admin', "emailVerified" = true, celebrate = false where id = $1`, [r.rows[0].id]);
  }
}

const bearerOk = (header, secret) => {
  if (!secret) return false;
  const got = Buffer.from(String(header || ""));
  const want = Buffer.from(`Bearer ${secret}`);
  return got.length === want.length && crypto.timingSafeEqual(got, want);
};

export async function createApp(cfg, { pool, mailer, center, fetchImpl } = {}) {
  if (!cfg.open) {
    console.error("[ayar] üyelik kapalı; eksik: " + cfg.missing.join(", "));
    const web = webRoutes({ cfg, closed: true });
    const server = http.createServer(async (req, res) => {
      for (const [k, v] of Object.entries(SEC_HEADERS)) res.setHeader(k, v);
      const url = new URL(req.url, "http://x");
      if (url.pathname === "/saglik") return json(res, 200, { durum: "kapali" });
      if (url.pathname.startsWith("/api/") || url.pathname.startsWith("/v1/") || url.pathname.startsWith("/gorev/")) return json(res, 503, { hata: "kapali" });
      if (await web(req, res, url, null)) return;
      return send(res, 404, "Bulunamadı / Not found");
    });
    return { server, closed: true, close: () => new Promise((r) => server.close(r)) };
  }

  pool ||= new pg.Pool({ connectionString: cfg.databaseUrl, max: 10 });
  // Veritabanı kısa süre kapanınca boştaki bağlantının hatası süreci düşürmesin (tek kapsül, 12 Aralık 2026)
  pool.on("error", (e) => console.error("[veritabanı]", e?.message || e));
  mailer ||= createMailer(cfg);
  center ||= createCenter(cfg, fetchImpl);
  // Kayıttaki onay cümlesi merkezden (standart 5.20); testlerde sahte merkez
  const consent = createConsent({ url: `${cfg.centerUrl}/onay-cumlesi`, fetchImpl: fetchImpl || fetch });
  consent.start();
  // Merkeze iletim; ulaşılamazsa bırakılmaz, 10 dakikada bir yeniden denenir (5.22)
  let accounts = null;
  const relay = createRelay({ pool, center, accounts: () => accounts });
  const options = authOptions(cfg, pool, mailer, center, relay);
  await migrate(options, pool);
  const auth = betterAuth(options);
  // Yönetici hesabı (madde 10): sabit bilgilerdeki adres, görünen adı "admin". Üye değildir: kayıt sayfasından açılamaz,
  // ortak üyelik servisine gitmez (numara almaz). Yoksa kurulumda şifresiz açılır; şifre "Şifremi unuttum"la belirlenir.
  await ensureAdmin(auth, pool, cfg.adminEmail);
  const metrics = createMetrics(pool);
  const authHandler = toNodeHandler(auth);
  accounts = createAccounts({ pool, auth });
  if (!cfg.noTimers) relay.start();
  const records = createRecords(pool);
  // Bildirim e-postasındaki yönetici bağlantısı (moderation.mjs; Apple 1.2: içeriği kaldırma, yazanı uzaklaştırma)
  const modLink = (spec) => `${cfg.publicUrl}/moderasyon?k=${modToken(cfg.secret, spec)}`;
  const circles = createCircles({ pool, mailer, adminEmail: cfg.adminEmail, modLink });
  const groups = createGroups({ pool, mailer, adminEmail: cfg.adminEmail, modLink });
  const moderation = createModeration({ pool, circles, groups });
  accounts.hooks.beforeGone = async (userId) => { await circles.onUserGone(userId); await groups.onUserGone(userId); };
  const limit = createLimiter(pool, cfg.rateLimit);
  const linked = linkedRoutes({ cfg, auth, accounts, mailer, json, readJson });
  // Silme onayı (standart 5.21): onaydan sonraki asıl işlem ve bilgilendirme e-postası
  // Silme yalnız Saat Tarih'teki hesabı siler (5.21: bütün ürünlerden birden silme ve merkezin `sil` ucu kalktı)
  async function performDeletion(user, kind) {
    if (kind === "rozetler") {
      await records.clearBadges(user.id);
      await mailer.send("dataDeleted", user.email, user.lang, {}).catch(() => {});
      return;
    }
    if (user.uyeNo != null) await tell("ayril", { uyeNo: Number(user.uyeNo) });
    await accounts.deleteLocal(user.id);
    await mailer.send("deleted", user.email, user.lang, {}).catch(() => {});
  }
  const deletion = createDeletion({ pool, mailer, publicUrl: cfg.publicUrl, perform: performDeletion, normLang });
  const web = webRoutes({ cfg, closed: false, accounts, center, consent, deletion, moderation });
  const panel = panelRoutes({ cfg, pool, accounts, records, mailer, metrics, relay, json, readJson });
  const ctxP = auth.$context;

  const session = (req) => auth.api.getSession({ headers: fromNodeHeaders(req.headers) }).catch(() => null);
  const tell = relay.tell;
  async function verifyPassword(userId, password) {
    const hash = await accounts.passwordHash(userId);
    if (!hash) return false;
    return (await ctxP).password.verify({ hash, password: String(password || "") }).catch(() => false);
  }
  /* Silme isteği: şifre ya da son 24 saatte açılmış oturum (şifre yazıldıysa doğru olmalı) */
  async function deleteAllowed(s, user, sifre) {
    const fresh = Date.now() - new Date(s.session.createdAt).getTime() < 24 * 3600 * 1000;
    if (sifre) return verifyPassword(user.id, sifre);
    return fresh;
  }
  /* Tarayıcıdan çerezle gelen değiştirici isteklerde başka siteden gönderim engellenir (uygulamalar Origin göndermez) */
  const sameOrigin = (req) => {
    const o = req.headers.origin;
    return !o || o === cfg.publicUrl;
  };
  async function profileView(user) {
    const r = await pool.query(`select photo from "user" where id = $1`, [user.id]);
    return { ...profileOf(user), foto: r.rows[0]?.photo || null };
  }
  async function accountView(user) {
    return {
      eposta: user.email,
      uyeNo: user.uyeNo != null ? Number(user.uyeNo) : null,
      uyelikTarihi: new Date(user.createdAt).toISOString(),
      dil: user.lang, tema: user.theme || "system", saatDilimi: user.timeZone || null,
      kutlama: user.celebrate !== false,
      profil: await profileView(user),
      silmeIstegi: await deletion.pending(user.id),
    };
  }

  const isAdmin = (u) => String(u?.email || "").toLowerCase() === cfg.adminEmail;
  const listOf = (lang, names) => {
    try { return new Intl.ListFormat(normLang(lang), { type: "conjunction" }).format(names); } catch { return names.join(", "); }
  };
  /* Birleşme: numara en eski hesabınki (yeniNo), profil merkezin birleştirdiği profil (en eski hesabınki, boş alanları
     öbüründen). Şifre değişmez (gelen sifreOzeti null; şifre sifre-sec'le gelir). */
  async function applyMerge(user, d) {
    const no = Number(d.yeniNo);
    if (Number.isInteger(no) && no !== Number(user.uyeNo)) await (await accounts.ia()).updateUser(user.id, { uyeNo: no, updatedAt: new Date() });
    if (d.hesap?.profil) await accounts.writeProfile(user.id, d.hesap.profil);
    // Ana ürün bilgisi yalnız bu yanıttadır (merkez birleşmeyi başlatan ürüne ayrıca guncelle göndermez)
    if (typeof d.hesap?.anaUrun === "boolean") await accounts.applyChange(user, { anaUrun: d.hesap.anaUrun });
  }

  async function api(req, res, p, url) {
    const m = req.method;
    // Kayıt sayfası: yazılan e-posta başka bir Bumba ürününde kayıtlı mı (bağlı üyelik sorusu; kayıt deneme sınırı geçerli)
    if (p === "/v1/uyelik/sorgula" && m === "POST") {
      if (!(await limit(`sorgula:${ipOf(req)}`, 300, 3))) return json(res, 429, { hata: "sinir" });
      const b = await readJson(req);
      const email = String(b.eposta || "").trim().toLowerCase();
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return json(res, 400, { hata: "eposta" });
      if (await accounts.userByEmail(email)) return json(res, 200, { durum: "yok" });
      const q = await center.sorgula(email);
      // Ortak servis cevap vermezse kayıt açılmaz (5.22); ekran "birkaç dakika sonra yeniden deneyin" der
      if (cfg.centerKey && !q.ok) return json(res, 503, { hata: "merkez" });
      return json(res, 200, { durum: q.ok && q.data?.durum === "var" ? "var" : "yok" });
    }
    // Bağlı üyelik sorusundaki giriş ekranında "Şifremi unuttum" (5.22): üyenin burada hesabı yok; bağlantıyı merkez
    // gönderir, yeni şifre bumbagroup.com'da belirlenir ve bağlı bütün ürünlere geçer. Hesap burada açıksa (409
    // `burada-acik`) kendi sıfırlamamız. Yanıt hesabın varlığını ele vermez.
    if (p === "/v1/uyelik/sifirla-iste" && m === "POST") {
      if (!(await limit(`sifirla-iste:${ipOf(req)}`, 300, 3))) return json(res, 429, { hata: "sinir" });
      if (!sameOrigin(req)) return json(res, 403, { hata: "kaynak" });
      const b = await readJson(req);
      const email = String(b.eposta || "").trim().toLowerCase();
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return json(res, 400, { hata: "eposta" });
      const own = () => auth.api.requestPasswordReset({ body: { email } }).catch(() => null);
      if (await accounts.userByEmail(email)) { await own(); return json(res, 200, { tamam: true }); }
      const r = await center.call("sifirla-iste", { eposta: email, dil: normLang(b.dil) });
      if (r.status === 409) { await own(); return json(res, 200, { tamam: true }); }
      if (r.status === 429) return json(res, 429, { hata: "sinir" });
      if (!r.ok) return json(res, 503, { hata: "merkez" });
      return json(res, 200, { tamam: true });
    }
    // "Evet"ten sonra giriş: ortak servis şifreyi doğrular, hesap burada açılır, oturum Better Auth'un girişiyle
    if (p === "/v1/uyelik/bagla" && m === "POST") {
      const b = await readJson(req);
      const email = String(b.eposta || "").trim().toLowerCase();
      if (!(await limit(`bagla:${email}`, 900, 5)) || !(await limit(`bagla-ip:${ipOf(req)}`, 60, 5))) return json(res, 429, { hata: "sinir" });
      if (!sameOrigin(req)) return json(res, 403, { hata: "kaynak" });
      const r = await center.bagla(email, String(b.sifre || ""));
      if (r.status === 429) return json(res, 429, { hata: "sinir" });
      if (!r.ok || !r.data?.gecerli || !r.data.hesap) return json(res, 401, { hata: "bilgiler" });
      const h = r.data.hesap;
      if (!(await accounts.userByEmail(h.eposta))) await accounts.createFromHesap({ ...h, anaUrun: false }, { lang: normLang(b.dil) });
      const out = await auth.api.signInEmail({ body: { email: h.eposta, password: String(b.sifre || "") }, headers: fromNodeHeaders(req.headers), asResponse: true });
      const headers = {};
      out.headers.forEach((v, k) => { if (k !== "content-length") headers[k] = v; });
      const setCookie = out.headers.getSetCookie?.() || [];
      if (setCookie.length) headers["set-cookie"] = setCookie;
      res.writeHead(out.status, { ...headers, "Cache-Control": "no-store" });
      return res.end(Buffer.from(await out.arrayBuffer()));
    }

    // Kayıt ekranındaki onay cümlesi (uygulamalar; merkezden, sürümüyle)
    if (p === "/v1/onay-cumlesi" && m === "GET") {
      const c = consent.get(url.searchParams.get("dil"));
      return json(res, 200, { surum: c.surum, kod: c.kod, rtl: c.rtl, metin: c.metin }, { "Cache-Control": "public, max-age=300" });
    }

    // Hata bildirimi (hesap gerekmez): yalnız e-postayla sahibe; IP başına saatte 5 (günlük toplam sınır yok: standart 5.33, kota merkezde izlenir; 25 Kasım 2026 patronun kararı)
    if (p === "/v1/geri-bildirim" && m === "POST") {
      if (!sameOrigin(req)) return json(res, 403, { hata: "kaynak" });
      const b = await readJson(req, 32 * 1024);
      if (b.site) return json(res, 200, { tamam: true }); // tuzak alan: botlar doldurur, sessizce atılır
      const f = validateFeedback(b);
      if (f.hata) return json(res, 400, { hata: f.hata });
      if (!(await limit(`fb:${ipOf(req)}`, 3600, 5))) return json(res, 429, { hata: "sinir" });
      const mail = feedbackMail(f, cfg.siteUrl);
      try {
        await mailer.sendRaw({ to: cfg.adminEmail, ...mail });
      } catch {
        return json(res, 503, { hata: "gonderilemedi" });
      }
      return json(res, 200, { tamam: true });
    }

    const s = await session(req);
    if (!s) return json(res, 401, { hata: "oturum" });
    const user = (await pool.query(`select * from "user" where id = $1`, [s.user.id])).rows[0];
    if (!user) return json(res, 401, { hata: "oturum" });
    if (m !== "GET" && !sameOrigin(req)) return json(res, 403, { hata: "kaynak" });

    if (p === "/v1/hesap" && m === "GET") return json(res, 200, await accountView(user));
    if (p === "/v1/profil" && m === "POST") {
      const b = await readJson(req);
      const clean = validateProfile(b.profil || {});
      await accounts.writeProfile(user.id, clean);
      if (user.uyeNo != null) await tell("guncelle", { uyeNo: Number(user.uyeNo), degisiklik: { profil: { ...clean, foto: (await profileView(user)).foto } } });
      return json(res, 200, { profil: clean });
    }
    if (p === "/v1/profil/foto" && m === "POST") {
      const b = await readJson(req, 3 * 1024 * 1024);
      const foto = await checkPhoto(b.foto);
      await (await accounts.ia()).updateUser(user.id, { photo: foto, updatedAt: new Date() });
      if (user.uyeNo != null) await tell("guncelle", { uyeNo: Number(user.uyeNo), degisiklik: { profil: { ...profileOf(user), foto } } });
      return json(res, 200, { foto });
    }
    if (p === "/v1/kutlama" && m === "POST") {
      const b = await readJson(req);
      const on = b.acik === true;
      await pool.query(`update "user" set celebrate = $1 where id = $2`, [on, user.id]);
      if (user.uyeNo != null) await tell("guncelle", { uyeNo: Number(user.uyeNo), degisiklik: { kutlama: on } });
      return json(res, 200, { kutlama: on });
    }
    // E-posta değiştirme (madde 7): önce mevcut şifre, sonra eski adrese onay, en son yeni adrese doğrulama.
    // Better Auth'un /change-email ucu dışarıdan doğrudan çağrılamaz (auth.mjs); buradan şifre denetlenince çağrılır.
    if (p === "/v1/eposta" && m === "POST") {
      const b = await readJson(req);
      if (!(await limit(`eposta:${user.id}`, 900, 5))) return json(res, 429, { hata: "sinir" });
      if (isAdmin(user)) return json(res, 403, { hata: "yonetici" });
      if (!(await verifyPassword(user.id, b.sifre))) return json(res, 401, { hata: "sifre" });
      const newEmail = String(b.eposta || "").trim().toLowerCase();
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(newEmail) || newEmail === cfg.adminEmail) return json(res, 400, { hata: "eposta" });
      try {
        await auth.api.changeEmail({ body: { newEmail, callbackURL: `${cfg.publicUrl}/hesap?sekme=profil` }, headers: fromNodeHeaders(req.headers) });
        return json(res, 200, { tamam: true });
      } catch (e) {
        const code = e?.body?.code || "";
        if (!e?.statusCode && !e?.status) throw e;
        return json(res, 400, { hata: code === "EMAIL_TAKEN" || code === "COULDNT_UPDATE_YOUR_EMAIL" ? "eposta-alinmis" : "eposta" });
      }
    }
    if (p === "/v1/sifre-kurali" && m === "POST") {
      const b = await readJson(req);
      return json(res, 200, passwordChecks(b.sifre));
    }
    // Girişten sonra (web hesap sayfası ve uygulamalar her açılışta): aynı e-postayla başka bir Bumba ürününde ayrı
    // hesap varsa sormadan birleşir (madde 7); şifre değişmez, üye hangi ürünün şifresiyle süreceğini seçer
    // (`sifreSecimi` doluysa seçim ekranı; seçilene kadar hesap sayfası açılmaz, ekranda yalnız seçim ve "Çıkış").
    if (p === "/v1/uyelik/durum" && m === "POST") {
      if (user.uyeNo == null || isAdmin(user)) return json(res, 200, { birlesti: false, sifreSecimi: [] });
      const q = await center.sorgula(user.email, Number(user.uyeNo));
      if (!q.ok) return json(res, 200, { birlesti: false, sifreSecimi: [], merkez: false });
      let secim = Array.isArray(q.data?.sifreSecimi) ? q.data.sifreSecimi : [];
      let birlesti = false;
      if (q.data?.ayriHesap) {
        const r = await center.birlestir(Number(user.uyeNo), user.email);
        if (r.ok && r.data?.birlesti) {
          birlesti = true;
          await applyMerge(user, r.data);
          secim = Array.isArray(r.data.sifreSecimi) ? r.data.sifreSecimi : [];
          const no = Number(r.data.yeniNo);
          const url = `${cfg.publicUrl}/sifre-sec?dil=${normLang(user.lang)}&k=${choiceToken(cfg.secret, user.id)}`;
          await mailer.send("merged", user.email, user.lang, { urunler: listOf(user.lang, secim.map((x) => x.ad)), no, url }).catch(() => {});
        }
      }
      const fresh = (await pool.query(`select "uyeNo" from "user" where id = $1`, [user.id])).rows[0];
      return json(res, 200, { birlesti, uyeNo: fresh?.uyeNo != null ? Number(fresh.uyeNo) : null, sifreSecimi: secim.map((x) => ({ site: String(x.site), ad: String(x.ad) })) });
    }
    if (p === "/v1/uyelik/sifre-sec" && m === "POST") {
      const b = await readJson(req);
      if (user.uyeNo == null || !b.site) return json(res, 400, { hata: "site" });
      const r = await center.sifreSec(Number(user.uyeNo), String(b.site));
      if (r.status === 404) return json(res, 404, { hata: "secim-yok" });
      if (!r.ok) return json(res, 503, { hata: "merkez" });
      // Başka ürünün şifresi seçildiyse merkezin guncelle'si buradaki özeti değiştirir ve oturumlar kapanır:
      // istemci hata yerine "seçtiğiniz şifreyle yeniden girin" iletisiyle giriş ekranına gider
      const still = await session(req);
      return json(res, 200, still?.user ? { tamam: true } : { tamam: true, yenidenGiris: true });
    }
    if (p === "/v1/uyelik/urunler" && m === "GET") {
      const r = await center.urunler(Number(user.uyeNo));
      if (!r.ok) return json(res, 503, { hata: "merkez" });
      return json(res, 200, { urunler: Array.isArray(r.data) ? r.data : r.data?.urunler || [] });
    }
    if (p === "/v1/uyelik/ac" && m === "POST") {
      const b = await readJson(req);
      if (!(await verifyPassword(user.id, b.sifre))) return json(res, 401, { hata: "sifre" });
      const hesap = await accounts.toHesap(user);
      const r = await center.ac(Number(user.uyeNo), Array.isArray(b.hedefler) ? b.hedefler : [], hesap);
      if (!r.ok) return json(res, 503, { hata: "merkez" });
      return json(res, 200, r.data);
    }
    // "Öbür Bumba ürünlerinde üyeliğim"de kapatma yok (5.21): başka üründeki hesap o ürünün hesap sayfasından silinir
    if (p === "/v1/kayitlar" && m === "GET") return json(res, 200, { kayitlar: await records.list(user.id, url.searchParams.get("since")), simdi: Date.now() });
    if (p === "/v1/kayitlar" && m === "POST") {
      const b = await readJson(req, 6 * 1024 * 1024);
      await records.put(user.id, b.degisiklik);
      return json(res, 200, { tamam: true, simdi: Date.now() });
    }
    if (p === "/v1/rozetler" && m === "GET") return json(res, 200, { rozetler: await records.badges(user.id) }, { "Cache-Control": "private, no-store" });
    if (p === "/v1/rozetler" && m === "POST") {
      const b = await readJson(req);
      return json(res, 200, { rozetler: await records.addBadges(user.id, b.rozetler) });
    }
    // Rozetleri silme de onaylıdır (standart 5.21): istek + e-postadaki bağlantı
    if (p === "/v1/rozetler/sil" && m === "POST") {
      const b = await readJson(req);
      if (!(await deleteAllowed(s, user, b.sifre))) return json(res, 401, { hata: "sifre" });
      if (!(await limit(`silme:${user.id}`, 3600, 5))) return json(res, 429, { hata: "sinir" });
      return json(res, 200, { bekliyor: true, istek: await deletion.request(user, "rozetler") });
    }
    if (p === "/v1/silme-istegi" && m === "GET") return json(res, 200, { istek: await deletion.pending(user.id) }, { "Cache-Control": "private, no-store" });
    if (p === "/v1/silme-istegi/iptal" && m === "POST") return json(res, 200, { iptal: await deletion.cancel(user.id) });
    // Verilerimi indir (KVKK md. 11): hesap, profil (fotoğraf dahil), onay kaydı, oturumlar (IP yok), kayıtlar, rozetler
    if (p === "/v1/verilerim" && m === "GET") {
      const ss = await pool.query(`select "createdAt", "updatedAt", "expiresAt", "userAgent", client from session where "userId" = $1 order by "createdAt"`, [user.id]);
      const data = {
        hesap: await accountView(user),
        onay: { zaman: user.consentAt ? new Date(user.consentAt).toISOString() : null, surum: user.consentVersion },
        oturumlar: ss.rows,
        kayitlar: await records.list(user.id),
        rozetler: await records.badges(user.id),
        halkalar: await circles.exportOf(user.id),
        ...(await groups.exportOf(user.id)),
        olusturma: new Date().toISOString(),
      };
      return json(res, 200, data, { "Content-Disposition": 'attachment; filename="saat-tarih-hesap.json"' });
    }
    // Hesabı sil (madde 7, "Silme onayı"): şifre ya da son 24 saatte açılmış oturum; hemen silinmez, e-postadaki
    // bağlantıyla onaylanınca silinir. Yalnız Saat Tarih'teki hesap silinir; öbür Bumba ürünlerindeki hesaplar kalır.
    if (p === "/v1/hesap/sil" && m === "POST") {
      const b = await readJson(req);
      if (!(await deleteAllowed(s, user, b.sifre))) return json(res, 401, { hata: "sifre" });
      if (!(await limit(`silme:${user.id}`, 3600, 5))) return json(res, 429, { hata: "sinir" });
      return json(res, 200, { bekliyor: true, istek: await deletion.request(user, "hesap") });
    }
    // Ortak zikir ve hatim halkaları (üyelik aşama 2; circles.mjs). Kişi başına dakikada 120 istek.
    if (cfg.circles && (p === "/v1/halkalar" || p.startsWith("/v1/halka"))) {
      if (!(await limit(`halka:${user.id}`, 60, 120))) return json(res, 429, { hata: "sinir" });
      try {
        return await circleApi(user, req, res, p, m);
      } catch (e) {
        if (e.hata) return json(res, e.status, { hata: e.hata });
        throw e;
      }
    }
    // Ortak gruplar ve anonim hava bildirimi (aşama 2d; groups.mjs). Kişi başına dakikada 120 istek.
    if (cfg.groups && (p === "/v1/gruplar" || p.startsWith("/v1/grup") || p === "/v1/hava-bildirim")) {
      if (!(await limit(`grup:${user.id}`, 60, 120))) return json(res, 429, { hata: "sinir" });
      try {
        return await groupApi(user, req, res, p, m, url);
      } catch (e) {
        if (e.hata) return json(res, e.status, { hata: e.hata });
        throw e;
      }
    }
    return json(res, 404, { hata: "yok" });
  }

  async function groupApi(user, req, res, p, m, url) {
    const lang = normLang(user.lang);
    const nc = { "Cache-Control": "private, no-store" };
    if (p === "/v1/gruplar" && m === "GET") return json(res, 200, { gruplar: await groups.list(user) }, nc);
    if (p === "/v1/hava-bildirim" && m === "GET") return json(res, 200, await groups.weatherNear(url.searchParams.get("enlem"), url.searchParams.get("boylam")), nc);
    const b = m === "POST" ? await readJson(req) : {};
    if (p === "/v1/hava-bildirim" && m === "POST") return json(res, 200, await groups.weatherReport(user, b));
    if (p === "/v1/grup" && m === "POST") return json(res, 200, await groups.detail(user, await groups.create(user, b), lang));
    if (p === "/v1/grup/onizle" && m === "POST") return json(res, 200, await groups.preview(b.kod));
    if (p === "/v1/grup/katil" && m === "POST") return json(res, 200, await groups.detail(user, await groups.join(user, b), lang));
    const mm = /^\/v1\/grup\/([A-Za-z0-9_-]{6,20})(?:\/([a-z-]+))?$/.exec(p);
    if (!mm) return json(res, 404, { hata: "yok" });
    const [, id, op] = mm;
    if (!op && m === "GET") return json(res, 200, await groups.detail(user, id, lang), nc);
    if (m !== "POST") return json(res, 404, { hata: "yok" });
    const after = async () => json(res, 200, await groups.detail(user, id, lang));
    switch (op) {
      case "yerim": await groups.setPlace(user, id, b); return after();
      case "oy": await groups.vote(user, id, b); return after();
      case "odak": await groups.focus(user, id, b.islem, b); return after();
      case "izledim": await groups.watched(user, id, b); return after();
      case "alarm": await groups.alarmRequest(user, id, b); return after();
      case "alarm-yanit": await groups.alarmAnswer(user, id, b); return after();
      case "ayril": await groups.leave(user, id); return json(res, 200, { tamam: true });
      case "cikar": await groups.kick(user, id, b.uye); return after();
      case "duzenle": await groups.edit(user, id, b); return after();
      case "sil": await groups.remove(user, id); return json(res, 200, { tamam: true });
      case "bildir": return json(res, 200, await groups.report(user, id, b));
      case "engelle": await groups.block(user, id, b.uye, b.kaldir !== true); return after();
    }
    return json(res, 404, { hata: "yok" });
  }

  async function circleApi(user, req, res, p, m) {
    const lang = normLang(user.lang);
    if (p === "/v1/halkalar" && m === "GET") {
      return json(res, 200, { halkalar: await circles.list(user, lang), riza: await circles.hasConsent(user.id) }, { "Cache-Control": "private, no-store" });
    }
    const b = m === "POST" ? await readJson(req) : {};
    if (p === "/v1/halka" && m === "POST") {
      const id = await circles.create(user, b);
      return json(res, 200, await circles.detail(user, id, lang));
    }
    if (p === "/v1/halka/onizle" && m === "POST") return json(res, 200, await circles.preview(b.kod));
    if (p === "/v1/halka/katil" && m === "POST") {
      const id = await circles.join(user, b);
      return json(res, 200, await circles.detail(user, id, lang));
    }
    if (p === "/v1/halka/riza/geri-al" && m === "POST") {
      await circles.withdraw(user);
      return json(res, 200, { tamam: true });
    }
    const mm = /^\/v1\/halka\/([A-Za-z0-9_-]{6,20})(?:\/([a-z-]+))?$/.exec(p);
    if (!mm) return json(res, 404, { hata: "yok" });
    const [, id, op] = mm;
    if (!op && m === "GET") return json(res, 200, await circles.detail(user, id, lang), { "Cache-Control": "private, no-store" });
    if (m !== "POST") return json(res, 404, { hata: "yok" });
    if (op === "zikir") return json(res, 200, { toplam: await circles.addZikir(user, id, b.ekle) });
    if (op === "cuz") { await circles.juz(user, id, b.cuz, b.islem); return json(res, 200, await circles.detail(user, id, lang)); }
    if (op === "ayril") { await circles.leave(user, id); return json(res, 200, { tamam: true }); }
    if (op === "cikar") { await circles.kick(user, id, b.uye); return json(res, 200, await circles.detail(user, id, lang)); }
    if (op === "duzenle") { await circles.edit(user, id, b); return json(res, 200, await circles.detail(user, id, lang)); }
    if (op === "sil") { await circles.remove(user, id); return json(res, 200, { tamam: true }); }
    if (op === "bildir") return json(res, 200, await circles.report(user, id, b));
    if (op === "engelle") { await circles.block(user, id, b.uye, b.kaldir !== true); return json(res, 200, await circles.detail(user, id, lang)); }
    return json(res, 404, { hata: "yok" });
  }

  async function route(req, res) {
    const url = new URL(req.url, cfg.publicUrl);
    const p = url.pathname;
    if (p.startsWith("/api/auth/")) return authHandler(req, res);
    if (p.startsWith("/api/bumba-uyelik/")) return linked(req, res, p.slice("/api/bumba-uyelik/".length));
    if (p.startsWith("/api/bumba-panel/")) return panel(req, res, p.slice("/api/bumba-panel/".length));
    if (p.startsWith("/v1/")) return api(req, res, p, url);

    if (p === "/saglik" && req.method === "GET") {
      const db = await pool.query("select 1").then(() => true, () => false);
      return json(res, db ? 200 : 503, { durum: db ? "ok" : "sorunlu", veritabani: db, surum: cfg.commit || null });
    }
    // Zamanlanmış görevler (CRON_SECRET'la; görevleri ana altyapı oturumu kurar)
    if (p === "/gorev/temizlik" && req.method === "POST") {
      if (!bearerOk(req.headers.authorization, cfg.cronSecret)) return json(res, 401, { hata: "yetki" });
      const out = await runCleanup({ pool, center, relay, mailer, adminEmail: cfg.adminEmail });
      out.halkalar = await circles.cleanup();
      out.gruplar = await groups.cleanup();
      out.silmeIstekleri = await deletion.cleanup();
      return json(res, 200, out);
    }
    if (p === "/gorev/kutlama" && req.method === "POST") {
      if (!bearerOk(req.headers.authorization, cfg.cronSecret)) return json(res, 401, { hata: "yetki" });
      return json(res, 200, await runCelebrations({ pool, mailer }));
    }
    // Kutlama e-postalarını girişsiz kapatma (e-postadaki bağlantı; tek tıkla kapatma için POST da)
    if (p === "/kutlama" && req.method === "POST") {
      const userId = readUnsubscribeToken(cfg.secret, url.searchParams.get("k"));
      if (userId) {
        const u = (await pool.query(`update "user" set celebrate = false where id = $1 returning "uyeNo"`, [userId])).rows[0];
        if (u?.uyeNo != null) await tell("guncelle", { uyeNo: Number(u.uyeNo), degisiklik: { kutlama: false } });
      }
    }
    if (p === "/robots.txt") return send(res, 200, "User-agent: *\nDisallow: /\n");
    if (await web(req, res, url, { session, pool })) return;
    return send(res, 404, "Bulunamadı / Not found");
  }

  const server = http.createServer(async (req, res) => {
    const t0 = performance.now();
    for (const [k, v] of Object.entries(SEC_HEADERS)) res.setHeader(k, v);
    res.on("finish", () => {
      if (req.url !== "/saglik") metrics.record(res.statusCode, performance.now() - t0);
    });
    try {
      await route(req, res);
    } catch (e) {
      if (e?.status && e.status < 500) {
        if (!res.headersSent) json(res, e.status, { hata: e.field ? `gecersiz:${e.field}` : e.message });
        else res.end();
        return;
      }
      console.error("[hata]", e?.message || e);
      if (!res.headersSent) send(res, 500, "Hata / Error");
      else res.end();
    }
  });

  async function close() {
    await new Promise((r) => server.close(r));
    await metrics.flush();
    metrics.stop();
    consent.stop();
    relay.stop();
    await pool.end();
  }
  return { server, auth, pool, mailer, center, relay, metrics, accounts, records, consent, circles, groups, close };
}

/* Doğrudan çalıştırma */
if (import.meta.url === `file://${process.argv[1]}`) {
  const cfg = loadConfig();
  // Port hemen açılır: /canli veritabanına gitmez (kapsülün sağlık denetimi; tek kapsül, 12 Aralık 2026). Uygulama
  // veritabanı yokken kurulamazsa (göç, yönetici hesabı) süreç düşmez, artan aralıkla (en çok 60 sn) yeniden denenir;
  // o sürede öbür istekler 503 alır.
  let app = null;
  let handler = null;
  const front = http.createServer((req, res) => {
    if (req.url === "/canli") { res.writeHead(200, { "content-type": "text/plain; charset=utf-8", "cache-control": "no-store" }); return res.end("ok"); }
    if (handler) return handler(req, res);
    res.writeHead(503, { "content-type": "text/plain; charset=utf-8", "retry-after": "10" });
    res.end("Başlatılıyor / Starting");
  });
  front.listen(cfg.port, () => console.log(`Saat Tarih üyelik sunucusu :${cfg.port}`));
  const stop = () => Promise.resolve(app?.close()).catch(() => {}).finally(() => front.close(() => process.exit(0)));
  process.on("SIGTERM", stop);
  process.on("SIGINT", stop);
  for (let wait = 2; !app; wait = Math.min(60, wait * 2)) {
    try {
      app = await createApp(cfg);
      handler = app.server.listeners("request")[0];
      console.log(`Saat Tarih üyelik sunucusu hazır${app.closed ? " (üyelik kapalı)" : ""}`);
    } catch (e) {
      console.error(`[başlangıç] ${e?.message || e}; ${wait} sn sonra yeniden`);
      await new Promise((r) => setTimeout(r, wait * 1000));
    }
  }
}
