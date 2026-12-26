/* Web'deki giriş, kayıt ve hesap sayfaları (standart madde 7: uygulaması olan projede web'de de giriş, kayıt ve hesap
   sayfası; statik sitede bunlar üyelik sunucusunda). 19 dilde, iki temada, noindex. Sayfa iskeletini sunucu verir,
   işleri /varlik/hesap.js yapar (aynı kaynaktan JSON istekleri). Satır içi betik ve stil yok. */
import { readFileSync } from "node:fs";
import { LANGS, RTL, normLang, PRODUCT_NAME, legalLinks } from "./config.mjs";
import { readUnsubscribeToken, readChoiceToken } from "./mail.mjs";
import { readModToken } from "./moderation.mjs";
import { COUNTRIES, SOCIAL, VISIBLE_FIELDS, birthDateRange } from "./profile.mjs";

export const UI = JSON.parse(readFileSync(new URL("../i18n/account.json", import.meta.url), "utf8"));
const ASSETS = {
  "/varlik/hesap.js": ["text/javascript; charset=utf-8", new URL("../web/hesap.js", import.meta.url)],
  "/varlik/hesap.css": ["text/css; charset=utf-8", new URL("../web/hesap.css", import.meta.url)],
  "/varlik/simge.svg": ["image/svg+xml", new URL("../web/simge.svg", import.meta.url)],
};
const UMAMI_ID = "c2b00135-77be-43a8-8879-06a93dbaa8a5";
const LANG_NAMES = { tr: "Türkçe", en: "English", de: "Deutsch", az: "Azərbaycanca", ar: "العربية", id: "Bahasa Indonesia", ur: "اردو", fa: "فارسی", fr: "Français", ru: "Русский", ja: "日本語", ko: "한국어", zh: "简体中文", fil: "Filipino", th: "ไทย", es: "Español", pt: "Português", hi: "हिन्दी", bn: "বাংলা", ms: "Bahasa Melayu", uz: "Oʻzbekcha", kk: "Қазақша" };

const esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
/* [metin](adres) bağlantılarını yeni sekmede açılan bağlantıya çevirir (metnin geri kalanı kaçışlanır) */
export function linkify(s) {
  let out = "", last = 0;
  const re = /\[([^\]]+)\]\((https:\/\/[^)\s]+)\)/g;
  let m;
  while ((m = re.exec(s))) {
    out += esc(s.slice(last, m.index)) + `<a href="${esc(m[2])}" target="_blank" rel="noopener">${esc(m[1])}</a>`;
    last = re.lastIndex;
  }
  return out + esc(s.slice(last));
}

const CSP = [
  "default-src 'self'", "script-src 'self' https://istatistik.bumba.tr", "connect-src 'self' https://istatistik.bumba.tr https://bumbagroup.com",
  "img-src 'self' data: blob: https://bumbagroup.com", "style-src 'self'", "font-src 'self'", "form-action 'self' https://bumbagroup.com", "frame-ancestors 'none'", "base-uri 'none'", "object-src 'none'",
].join("; ");

function pickLang(req, url, user) {
  const q = url.searchParams.get("dil");
  if (q && LANGS.includes(normLang(q)) && normLang(q) === String(q).toLowerCase()) return q.toLowerCase();
  if (user?.lang) return normLang(user.lang);
  const al = String(req.headers["accept-language"] || "").split(",").map((x) => x.split(";")[0].trim()).filter(Boolean);
  for (const a of al) { const l = normLang(a); if (l !== "en" || /^en/i.test(a)) return l; }
  return "en";
}

export function webRoutes({ cfg, closed, accounts, center, consent, deletion, moderation }) {
  function page(res, { lang, title, body, data = {}, stats = true, theme = "system", status = 200 }) {
    const t = UI[lang];
    const dir = RTL.has(lang) ? "rtl" : "ltr";
    const cfgData = { lang, t, siteUrl: cfg.siteUrl + (lang === "tr" ? "/" : `/${lang}/`), siteOrigin: cfg.siteUrl, ...data, umami: stats ? { id: UMAMI_ID, host: new URL(cfg.publicUrl).host } : null, langs: LANGS.map((l) => [l, LANG_NAMES[l]]) };
    const html = `<!doctype html><html lang="${lang}" dir="${dir}" data-theme="${esc(theme)}"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex, nofollow">
<meta name="referrer" content="no-referrer"><title>${esc(title)} · ${PRODUCT_NAME}</title>
<link rel="icon" href="/varlik/simge.svg"><link rel="stylesheet" href="/varlik/hesap.css">
<script type="application/json" id="hesap-veri">${JSON.stringify(cfgData).replace(/</g, "\\u003c")}</script>
<script src="/varlik/hesap.js" defer></script></head>
<body><header class="top"><a class="brand" href="${esc(cfg.siteUrl)}${lang === "tr" ? "/" : `/${lang}/`}"><img src="/varlik/simge.svg" alt="" width="28" height="28"> ${PRODUCT_NAME}</a>
<label class="lang"><span class="sr">${esc(t.language)}</span><select data-lang>${LANGS.map((l) => `<option value="${l}"${l === lang ? " selected" : ""}>${esc(LANG_NAMES[l])}</option>`).join("")}</select></label></header>
<main id="main" class="wrap">${body}</main>
${footer(lang, cfg, res.req?.url)}
<div class="cookie" id="cookie-bar" role="region" aria-label="${esc(t.cbLabel)}" hidden><p>${esc(t.cbText)} <a href="https://bumbagroup.com/cerez-politikasi${lang === "tr" ? "" : "?dil=en"}" target="_blank" rel="noopener">${esc(data.cookie?.policy || "")}</a></p>
<div class="row"><button type="button" data-cookie="accept">${esc(data.cookie?.accept)}</button><button type="button" data-cookie="reject">${esc(data.cookie?.reject)}</button><button type="button" data-cookie="prefs">${esc(data.cookie?.prefs)}</button></div></div>
<dialog id="cookie-dialog"><h2>${esc(data.cookie?.title)}</h2><h3>${esc(data.cookie?.necessary)}</h3><p>${esc(t.cbNecessaryText)}</p>
<label class="check"><input type="checkbox" data-cookie-stats> ${esc(data.cookie?.stats)}</label><p class="muted">${esc(data.cookie?.statsText)}</p>
<div class="row"><button type="button" data-cookie="save">${esc(data.cookie?.save)}</button></div></dialog>
</body></html>`;
    res.writeHead(status, { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "private, no-store", "Content-Security-Policy": CSP, "X-Frame-Options": "DENY" });
    res.end(html);
  }
  /* Standart 5.23: kayıt ve giriş ekranında ortak metinlere ya da hesap silme sayfasına ayrı bağlantı satırı yok
     (bağlantılar yalnız onay cümlesinin içinde); hesap sayfasında her sekmenin altında ortak metinler (legalP). */
  const legal = legalLinks;
  const cookieTexts = (lang) => COOKIE[lang] || COOKIE.en;

  const fill = (str, v) => String(str).replace(/\{(\w+)\}/g, (_, n) => (v[n] != null ? v[n] : ""));
  const listOf = (lang, names) => { try { return new Intl.ListFormat(lang, { type: "conjunction" }).format(names); } catch { return names.join(", "); } };
  async function readForm(req) {
    const chunks = [];
    let n = 0;
    for await (const ch of req) { n += ch.length; if (n > 8192) break; chunks.push(ch); }
    return new URLSearchParams(Buffer.concat(chunks).toString("utf8"));
  }
  const fmtDay = (lang, iso) => { try { return new Intl.DateTimeFormat(`${lang === "zh" ? "zh-CN" : lang}-u-nu-latn`, { dateStyle: "long", timeZone: "UTC" }).format(new Date(iso)); } catch { return String(iso).slice(0, 10); } };
  const shell = (inner) => `<section class="card">${inner}</section>`;
  const msg = (text, kind = "") => `<p class="msg ${kind}" role="status">${esc(text)}</p>`;

  return async function handle(req, res, url, ctx) {
    const p = url.pathname;
    if (ASSETS[p] && req.method === "GET") {
      const [type, file] = ASSETS[p];
      res.writeHead(200, { "Content-Type": type, "Cache-Control": "public, max-age=3600" });
      res.end(readFileSync(file));
      return true;
    }
    const pages = ["/", "/giris", "/kayit", "/sifre", "/dogrulandi", "/hesap", "/hesap/rozetler", "/kutlama", "/sifre-sec", "/hata-bildir", "/silme-onay", "/topluluk-kurallari", "/moderasyon"];
    if (!pages.includes(p) || !["GET", "POST"].includes(req.method) || (req.method === "POST" && !["/kutlama", "/sifre-sec", "/silme-onay", "/moderasyon"].includes(p))) return false;
    // Rozetler ve kayıtlar artık hesap sayfasının sekmesi (madde 7: kullanım verisi ayrı sayfaya konmaz)
    if (p === "/hesap/rozetler") {
      const l = url.searchParams.get("dil");
      res.writeHead(301, { Location: `/hesap?sekme=rozetler${l ? `&dil=${encodeURIComponent(l)}` : ""}`, "Cache-Control": "no-store" });
      res.end();
      return true;
    }

    const s = ctx && !closed && ["/", "/giris", "/kayit", "/hesap"].includes(p) ? await ctx.session(req) : null;
    const user = s?.user || null;
    const lang = pickLang(req, url, user);
    const t = UI[lang];
    const theme = user?.theme || "system";
    const base = { lang, theme, data: { cookie: cookieTexts(lang) } };

    if (closed) {
      page(res, { ...base, title: t.title, body: shell(`<h1>${esc(t.title)}</h1>${msg(t.closed)}`), status: 503, stats: false });
      return true;
    }
    // Siteden gelen "Hesabım" bağlantısı dönülecek sayfayı taşır (donus: sitede bir yol); girişten sonra oraya dönülür
    // (sahibin kararı, 15 Kasım 2026). Yalnız sitenin kendi yolu kabul edilir, başka adrese yönlendirme yapılamaz.
    const donus = safeReturn(url.searchParams.get("donus"));
    const go = (to) => { res.writeHead(303, { Location: `${to}?dil=${lang}${donus ? `&donus=${encodeURIComponent(donus)}` : ""}`, "Cache-Control": "no-store" }); res.end(); return true; };

    if (p === "/") return go(user ? "/hesap" : "/giris");
    if ((p === "/giris" || p === "/kayit") && user && !url.searchParams.has("adim")) return go("/hesap");
    // Demo vitrini (23 Aralık 2026, patronun isteği; uygulamalardaki "Demoyu gez"in web karşılığı): hesapsız, örnek
    // bilgilerle salt okunur hesap sayfası; istekler hesap.js'te şablondan cevaplanır, sunucuya yazma gitmez.
    const demo = p === "/hesap" && !user && url.searchParams.get("demo") === "1";
    if (p === "/hesap" && !user && !demo) return go("/giris");

    const pw = `<div class="pw-rule" data-pw-rule><p>${esc(t.pwRuleTitle)}</p><ul>${["pwLen", "pwDigit", "pwCase", "pwSymbol"].map((k) => `<li data-rule="${k}">${esc(t[k])}</li>`).join("")}</ul></div>`;

    // Hata bildirimi (sahibin isteği, 15 Kasım 2026): hesap gerekmez; sitedeki ayarlar menüsünden, geldiği sayfayla
    if (p === "/hata-bildir") {
      const privacy = `${cfg.siteUrl}${lang === "tr" ? "/gizlilik/#hata-bildirimi" : `/${lang}/privacy/#report-problem`}`;
      const back = donus ? `<p><a href="${esc(cfg.siteUrl + donus)}">${esc(t.toSite)}</a></p>` : "";
      page(res, { ...base, title: t.fbTitle, data: { ...base.data, donus }, body: shell(`<h1>${esc(t.fbTitle)}</h1><p class="muted">${esc(t.fbIntro)}</p>
<form data-form="feedback" novalidate><label>${esc(t.fbMessage)}<textarea name="mesaj" rows="7" maxlength="4000" required></textarea></label>
<label>${esc(t.fbEmail)}<input type="email" name="eposta" autocomplete="email"></label>
<label class="sr" aria-hidden="true">Site<input type="text" name="site" tabindex="-1" autocomplete="off"></label>
<div data-msg></div><button type="submit" class="primary">${esc(t.fbSend)}</button></form>
<p class="muted">${esc(t.fbPrivacy)} <a href="${esc(privacy)}" target="_blank" rel="noopener">${esc(t.fbPrivacyLink)}</a></p>${back}`) });
      return true;
    }
    if (p === "/giris") {
      page(res, { ...base, title: t.signIn, data: { ...base.data, donus }, body: shell(`<h1>${esc(t.signIn)}</h1><p class="muted">${esc(t.intro)}</p>${url.searchParams.get("secildi") === "1" ? msg(t.mergedSignIn, "ok") : ""}
<form data-form="signin" novalidate><label>${esc(t.email)}<input type="email" name="email" autocomplete="username" required></label>
<label>${esc(t.password)}<input type="password" name="password" autocomplete="current-password" required></label>
<div data-msg></div><button type="submit" class="primary">${esc(t.signIn)}</button></form>
<p><button type="button" class="link" data-show="forgot">${esc(t.forgot)}</button></p>
<form data-form="forgot" hidden novalidate><p>${esc(t.forgotLead)}</p><label>${esc(t.email)}<input type="email" name="email" autocomplete="email" required></label><div data-msg></div><button type="submit">${esc(t.forgotSend)}</button></form>
<p class="muted">${esc(t.noAccount)} <a href="/kayit?dil=${lang}">${esc(t.signUp)}</a></p>
<p><a class="button" href="/hesap?demo=1&amp;dil=${lang}">${esc(t.demoButton)}</a></p><p class="muted">${esc(t.demoNote)}</p>`) });
      return true;
    }
    if (p === "/kayit") {
      page(res, { ...base, title: t.signUp, body: shell(`<h1>${esc(t.signUp)}</h1><p class="muted">${esc(t.intro)}</p>
<form data-form="signup" novalidate><label>${esc(t.email)}<input type="email" name="email" autocomplete="email" required></label>
<div data-bumba hidden><p>${esc(t.bumbaQ)}</p><p class="muted">${esc(t.bumbaNote)}</p><div class="row"><button type="button" class="primary" data-bumba-yes>${esc(t.yes)}</button><button type="button" data-bumba-no>${esc(t.no)}</button></div></div>
<div data-signup-rest><label>${esc(t.password)}<input type="password" name="password" autocomplete="new-password" required aria-describedby="pwr"></label><div id="pwr">${pw}</div>
<div data-msg></div><button type="submit" class="primary">${esc(t.signUp)}</button><p class="consent">${linkify(consent ? consent.get(lang).metin : t.consent)}</p></div></form>
<form data-form="link" hidden novalidate><h2>${esc(t.bumbaSignIn)}</h2><p class="muted">${esc(t.bumbaNote)}</p><label>${esc(t.email)}<input type="email" name="email" autocomplete="username" readonly></label>
<label>${esc(t.password)}<input type="password" name="password" autocomplete="current-password" required></label><div data-msg></div><button type="submit" class="primary">${esc(t.signIn)}</button>
<p><button type="button" class="link" data-link-forgot>${esc(t.forgot)}</button></p></form>
<div data-done hidden>${msg(t.signedUp, "ok")}<button type="button" data-resend>${esc(t.resend)}</button></div>
<p class="muted">${esc(t.haveAccount)} <a href="/giris?dil=${lang}">${esc(t.signIn)}</a></p>`) });
      return true;
    }
    if (p === "/sifre") {
      const token = url.searchParams.get("token") || "";
      page(res, { ...base, stats: false, title: t.resetTitle, data: { ...base.data, token }, body: shell(`<h1>${esc(t.resetTitle)}</h1>
${token ? `<form data-form="reset" novalidate><label>${esc(t.newPassword)}<input type="password" name="password" autocomplete="new-password" required></label>${pw}
<label>${esc(t.newPassword2)}<input type="password" name="password2" autocomplete="new-password" required></label><div data-msg></div><button type="submit" class="primary">${esc(t.resetSave)}</button></form>` : msg(t.resetBad, "err")}
<div data-done hidden>${msg(t.resetDone, "ok")}<p><a class="button primary" href="/giris?dil=${lang}">${esc(t.signIn)}</a></p></div>`) });
      return true;
    }
    if (p === "/dogrulandi") {
      const k = url.searchParams.get("k");
      const step = url.searchParams.get("adim");
      const err = url.searchParams.get("error");
      let text = t.verifiedOk, kind = "ok";
      if (err) { text = t.verifiedErr; kind = "err"; }
      else if (step === "eposta-onay") text = t.verifiedStep;
      else if (k) {
        const r = (await ctx.pool.query(`select result from verify_ref where k = $1`, [k])).rows[0];
        if (r?.result === "bumba") { text = t.verifiedBumba; kind = ""; }
        else if (r?.result === "eposta") text = t.verifiedChanged;
        else if (r?.result === "kapali") { text = t.verifiedErr; kind = "err"; }
      }
      page(res, { ...base, stats: false, title: t.title, body: shell(`<h1>${esc(t.title)}</h1>${msg(text, kind)}<p><a class="button primary" href="/giris?dil=${lang}">${esc(t.signIn)}</a></p>`) });
      return true;
    }
    if (p === "/kutlama") {
      const userId = readUnsubscribeToken(cfg.secret, url.searchParams.get("k"));
      const k = esc(url.searchParams.get("k") || "");
      const body = !userId ? msg(t.unsubBad, "err") : req.method === "POST" ? msg(t.unsubDone, "ok")
        : `<p>${esc(t.unsubAsk)}</p><form method="post" action="/kutlama?dil=${lang}&amp;k=${k}"><button type="submit" class="primary">${esc(t.unsubButton)}</button></form>`;
      page(res, { ...base, stats: false, title: t.unsubTitle, body: shell(`<h1>${esc(t.unsubTitle)}</h1>${body}`) });
      return true;
    }
    // "Hesaplarınız birleştirildi" e-postasındaki şifre seçimi (madde 7): oturum açmaz, yalnız seçimi yapar; seçim
    // yapıldıysa (ekrandan ya da bu bağlantıdan) merkezde bekleyen seçim kalmaz ve bağlantı geçersiz olur
    if (p === "/sifre-sec") {
      const k = url.searchParams.get("k") || "";
      const userId = readChoiceToken(cfg.secret, k);
      const u = userId ? (await ctx.pool.query(`select email, "uyeNo" from "user" where id = $1`, [userId])).rows[0] : null;
      const bad = () => page(res, { ...base, stats: false, title: t.mergedTitle, body: shell(`<h1>${esc(t.mergedTitle)}</h1>${msg(t.mergedLinkBad, "err")}<p><a class="button primary" href="/giris?dil=${lang}">${esc(t.signIn)}</a></p>`) });
      if (!u || u.uyeNo == null) { bad(); return true; }
      if (req.method === "POST") {
        const body = await readForm(req);
        const r = await center.sifreSec(Number(u.uyeNo), String(body.get("site") || ""));
        if (!r.ok) { bad(); return true; }
        page(res, { ...base, stats: false, title: t.mergedTitle, body: shell(`<h1>${esc(t.mergedTitle)}</h1>${msg(t.mergedDone, "ok")}<p><a class="button primary" href="/giris?dil=${lang}">${esc(t.signIn)}</a></p>`) });
        return true;
      }
      const q = await center.sorgula(u.email, Number(u.uyeNo));
      const opts = Array.isArray(q.data?.sifreSecimi) ? q.data.sifreSecimi : [];
      if (!q.ok || !opts.length) { bad(); return true; }
      const names = listOf(lang, opts.map((x) => String(x.ad)));
      page(res, { ...base, stats: false, title: t.mergedTitle, body: shell(`<h1>${esc(t.mergedTitle)}</h1><p>${esc(fill(t.mergedText, { urunler: names, no: u.uyeNo }))}</p>
<form method="post" action="/sifre-sec?dil=${lang}&amp;k=${esc(k)}" class="choices">${opts.map((x) => `<button type="submit" name="site" value="${esc(x.site)}" class="primary">${esc(fill(t.mergedChoice, { ad: x.ad }))}</button>`).join("")}</form>
<p class="muted">${esc(t.mergedNote)}</p>`) });
      return true;
    }
    // Silme onayı (standart 5.21): e-postadaki bağlantı giriş istemez; açmak silmez, "Onaylıyorum" (POST) siler
    // Topluluk kuralları (halkalar ve gruplar; Apple 1.2): uygulamalardaki kurma ve katılma ekranları buraya bağlanır
    if (p === "/topluluk-kurallari") {
      const items = ["rules1", "rules2", "rules3", "rules4"].map((k) => `<li>${esc(t[k])}</li>`).join("");
      page(res, { ...base, title: t.rulesTitle, body: shell(`<h1>${esc(t.rulesTitle)}</h1><p>${esc(t.rulesLead)}</p><ul>${items}</ul><p class="muted">${esc(t.rulesAgree)}</p>`) });
      return true;
    }
    // Yönetici sayfası (moderation.mjs): bildirim e-postasındaki imzalı bağlantı. Türkçe, dizine girmez; açmak bir şey
    // yapmaz, işlemler POST ile.
    if (p === "/moderasyon") {
      const form = req.method === "POST" ? await readForm(req) : null;
      const k = String((form ? form.get("k") : url.searchParams.get("k")) || "");
      const spec = readModToken(cfg.secret, k);
      const out = (inner) => page(res, { ...base, lang: "tr", stats: false, title: "Bildirim", body: shell(`<h1>Bildirim</h1>${inner}`) });
      if (!spec || !moderation) { out(msg("Bağlantı geçersiz ya da süresi dolmuş.", "err")); return true; }
      let done = "";
      if (form) {
        const op = form.get("islem");
        if (op === "gizle") { await moderation.hide(spec); done = "İçerik gizlendi."; }
        else if (op === "uzaklastir") { await moderation.ban(spec); done = "İçerik gizlendi, kişi bütün halka ve gruplardan çıkarıldı ve yenisine katılamaz."; }
        else if (op === "geri") { await moderation.unban(spec); done = "Uzaklaştırma kaldırıldı."; }
      }
      const st = await moderation.look(spec);
      const what = spec.h === "ad" ? (spec.s === "halka" ? "Halka adı" : "Grup adı") : spec.h.startsWith("istek:") ? "Alarm isteğinin etiketi" : "Üyenin görünen adı";
      const btn = (op, label, cls = "") => `<form method="post" action="/moderasyon"><input type="hidden" name="k" value="${esc(k)}"><input type="hidden" name="islem" value="${op}"><button type="submit"${cls ? ` class="${cls}"` : ""}>${esc(label)}</button></form>`;
      const state = st.var ? `<p><strong>${esc(what)}:</strong> ${esc(st.metin)}</p><p class="muted">${st.gizli ? "Şu an gizli." : "Şu an görünüyor."}</p>` : `<p class="muted">İçerik artık yok (silinmiş ya da kişi ayrılmış).</p>`;
      const banState = spec.u ? `<p class="muted">${st.uzaklastirildi ? "Yazan kişi topluluktan uzaklaştırılmış." : "Yazan kişi uzaklaştırılmamış."}</p>` : "";
      const actions = [st.var && !st.gizli ? btn("gizle", "İçeriği gizle") : "", spec.u && !st.uzaklastirildi ? btn("uzaklastir", "Gizle ve kişiyi topluluktan uzaklaştır", "danger") : "", st.uzaklastirildi ? btn("geri", "Uzaklaştırmayı kaldır") : ""].join("");
      out(`${done ? msg(done, "ok") : ""}<p class="muted">${spec.s === "halka" ? "Halka" : "Grup"}: ${esc(spec.id)}</p>${state}${banState}<div class="row">${actions}</div>`);
      return true;
    }
    if (p === "/silme-onay") {
      const k = req.method === "POST" ? String((await readForm(req)).get("k") || "") : String(url.searchParams.get("k") || "");
      const toSite = `<p><a class="button" href="${esc(cfg.siteUrl)}${lang === "tr" ? "/" : `/${lang}/`}">${esc(t.toSite)}</a></p>`;
      const out = (inner) => page(res, { ...base, stats: false, title: t.delConfirmTitle, body: shell(`<h1>${esc(t.delConfirmTitle)}</h1>${inner}`) });
      if (req.method === "POST") {
        const kind = await deletion.confirm(k);
        out(kind ? `${msg(kind === "hesap" ? t.deleted : t.delBadgesDone, "ok")}${toSite}` : `${msg(t.delLinkBad, "err")}${toSite}`);
        return true;
      }
      const r = await deletion.peek(k);
      if (!r) { out(`${msg(t.delLinkBad, "err")}${toSite}`); return true; }
      const what = r.tur === "hesap" ? t.delConfirmAccount : t.delConfirmBadges;
      out(`<p>${esc(what)}</p><p class="muted">${esc(fill(t.delConfirmUntil, { tarih: fmtDay(lang, r.sonGun) }))}</p>
<form method="post" action="/silme-onay?dil=${lang}" class="danger-zone"><input type="hidden" name="k" value="${esc(k)}"><button type="submit" class="danger">${esc(t.delConfirmButton)}</button></form>
<p class="muted">${esc(t.delConfirmIgnore)}</p>`);
      return true;
    }
    if (p === "/hesap") {
      const range = birthDateRange();
      const sec = (id, n, title, inner) => `<section class="card" id="${id}" aria-labelledby="${id}-h"><h3 id="${id}-h"><span class="num">${n}</span> ${esc(title)}</h3>${inner}</section>`;
      const opt = (v, l, sel) => `<option value="${esc(v)}"${sel ? " selected" : ""}>${esc(l)}</option>`;
      const legalP = `<p class="muted legal"><a href="${esc(legal(lang).notice)}" target="_blank" rel="noopener">${esc(t.notice)}</a> · <a href="${esc(legal(lang).terms)}" target="_blank" rel="noopener">${esc(t.terms)}</a></p>`;
      const TABS = ["profil", "guvenlik", "tercihler", "uyelikler", "veri", "rozetler"];
      const tab = TABS.includes(url.searchParams.get("sekme")) ? url.searchParams.get("sekme") : "profil";
      const tabTitle = { profil: t.tabProfile, guvenlik: t.tabSecurity, tercihler: t.tabPrefs, uyelikler: t.tabMembership, veri: t.tabData, rozetler: t.badgesTitle };
      // Sekmeli düzen (madde 7): beş sekme + sitenin kendi kullanım verisi; sekme adreste (?sekme=), telefon genişliğinde
      // açılır kapanır bölümler (aynı başlıklar). Her sekmenin altında ortak aydınlatma metni ve sözleşme bağlantısı.
      const panel = (id, inner) => `<section class="tabpanel${id === tab ? " on" : ""}" id="tab-${id}" data-tab="${id}" role="tabpanel" aria-labelledby="tl-${id}">
<h2 class="acc-head"><button type="button" data-acc="${id}" aria-expanded="${id === tab}" aria-controls="tb-${id}">${esc(tabTitle[id])}</button></h2>
<div class="tab-body" id="tb-${id}">${inner}${legalP}</div></section>`;
      const demoBar = demo ? `<div class="msg ok" role="status"><strong>${esc(t.demoOn)}</strong> · ${esc(t.demoReadOnly)} <a href="/giris?dil=${lang}">${esc(t.demoExit)}</a></div>` : "";
      const body = `<h1>${esc(t.title)}</h1>${demoBar}
<section class="card" data-choice hidden aria-live="polite"><h2>${esc(t.mergedTitle)}</h2><p data-choice-text></p><div class="choices" data-choice-buttons></div><p class="muted">${esc(t.mergedNote)}</p><div data-msg></div><p><button type="button" data-signout>${esc(t.signOut)}</button></p></section>
<div data-account><p class="row"><button type="button" data-signout>${esc(t.signOut)}</button></p>
<nav class="tabs" role="tablist" aria-label="${esc(t.title)}">${TABS.map((id) => `<a role="tab" id="tl-${id}" href="/hesap?sekme=${id}&amp;dil=${lang}" data-tab-link="${id}" aria-controls="tab-${id}" aria-selected="${id === tab}"${id === tab ? "" : ' tabindex="-1"'}>${esc(tabTitle[id])}</a>`).join("")}</nav>
${panel("profil", `${sec("profil", 1, t.profile, `<form data-form="profile" novalidate><p class="muted">${linkify(t.optionalNote)}</p>
<div class="photo"><img data-photo alt="" width="96" height="96" hidden><div><label class="button">${esc(t.photoChoose)}<input type="file" accept="image/*" data-photo-input class="sr"></label> <button type="button" data-photo-remove hidden>${esc(t.photoRemove)}</button><p class="muted">${esc(t.photoNote)}</p></div></div>
<div class="grid"><label>${esc(t.firstName)}<input name="ad" maxlength="100" autocomplete="given-name"></label><label>${esc(t.lastName)}<input name="soyad" maxlength="100" autocomplete="family-name"></label>
<label>${esc(t.nickname)}<input name="takmaAd" maxlength="60" autocomplete="nickname"></label>
<label>${esc(t.birthDate)}<input type="date" name="dogumTarihi" min="${range.earliest}" max="${range.latest}"></label>
<label>${esc(t.gender)}<select name="cinsiyet">${opt("", t.none)}${opt("kadin", t.genderF)}${opt("erkek", t.genderM)}${opt("belirtmek-istemiyorum", t.genderN)}</select></label>
<label>${esc(t.country)}<select name="ulke" data-countries></select></label>
<fieldset class="phone"><legend>${esc(t.phone)}</legend><label><span class="sr">${esc(t.phoneCode)}</span><select name="ulkeKodu" data-dial></select></label><label><span class="sr">${esc(t.phoneNumber)}</span><input name="numara" inputmode="tel" autocomplete="tel-national" placeholder="${esc(t.phoneNumber)}"></label></fieldset>
<label>${esc(t.city)}<input name="sehir" maxlength="100" autocomplete="address-level2"></label><label>${esc(t.job)}<input name="meslek" maxlength="100" autocomplete="organization-title"></label></div>
<label>${esc(t.about)}<textarea name="hakkimda" maxlength="160" rows="3" aria-describedby="about-h"></textarea></label><p class="muted" id="about-h">${esc(t.aboutHint)}</p>
<fieldset><legend>${esc(t.social)}</legend><div data-social></div><button type="button" data-social-add>${esc(t.socialAdd)}</button></fieldset>
<div data-msg></div><button type="submit" class="primary">${esc(t.save)}</button></form>`)}
${sec("gorunurluk", 2, t.visibility, `<form data-form="visibility" novalidate><label class="check"><input type="checkbox" name="acik"> ${esc(t.showProfile)}</label>
<fieldset><legend>${esc(t.visibleFields)}</legend><div class="checks">${VISIBLE_FIELDS.map((f) => `<label class="check"><input type="checkbox" name="alan" value="${f}"> ${esc(t[FIELD_LABEL[f]])}</label>`).join("")}</div></fieldset>
<p class="muted">${esc(t.emailNever)}</p><p data-display-name class="muted"></p><div data-msg></div><button type="submit" class="primary">${esc(t.save)}</button></form>`)}
`)}
${panel("guvenlik", `${sec("eposta", 3, t.emailSection, `<p data-email class="strong"></p><form data-form="email" novalidate><label>${esc(t.newEmail)}<input type="email" name="email" autocomplete="email" required></label><label>${esc(t.passwordCurrent)}<input type="password" name="current" autocomplete="current-password" required></label><div data-msg></div><button type="submit" class="primary">${esc(t.changeEmail)}</button></form>`)}${sec("sifre", 4, t.passwordSection, `<form data-form="password" novalidate><label>${esc(t.passwordCurrent)}<input type="password" name="current" autocomplete="current-password" required></label>
<label>${esc(t.newPassword)}<input type="password" name="password" autocomplete="new-password" required></label>${pw}<div data-msg></div><button type="submit" class="primary">${esc(t.changePassword)}</button></form>`)}
${sec("oturumlar", 7, t.sessions, `<ul class="list" data-sessions></ul><button type="button" data-close-others>${esc(t.closeOthers)}</button>`)}
`)}
${panel("tercihler", `${sec("tercihler", 5, t.prefs, `<form data-form="prefs" novalidate><div class="grid"><label>${esc(t.language)}<select name="lang">${LANGS.map((l) => opt(l, LANG_NAMES[l], l === lang)).join("")}</select></label>
<label>${esc(t.theme)}<select name="theme">${opt("system", t.themeSystem)}${opt("light", t.themeLight)}${opt("dark", t.themeDark)}</select></label>
<label>${esc(t.timeZone)}<select name="timeZone" data-zones></select></label></div><div data-msg></div><button type="submit" class="primary">${esc(t.save)}</button></form>`)}
${sec("epostalar", 6, t.emails, `<form data-form="emails" novalidate><label class="check"><input type="checkbox" name="kutlama"> ${esc(t.celebrate)}</label><p class="muted">${esc(t.celebrateNote)}</p><div data-msg></div><button type="submit" class="primary">${esc(t.save)}</button></form>
<h4>${esc(t.list)}</h4><p class="muted">${esc(t.listNote)}</p><p><a href="${esc(cfg.siteUrl)}${lang === "tr" ? "/" : `/${lang}/`}#liste-form">${esc(t.listJoin)}</a></p>`)}
`)}
${panel("uyelikler", `${sec("uyelik", 8, t.membership, `<dl class="facts"><dt>${esc(t.memberNo)}</dt><dd data-no></dd><dt>${esc(t.memberSince)}</dt><dd data-since></dd></dl>
<h4>${esc(t.products)}</h4><p class="muted">${esc(t.productsNote)}</p><ul class="list" data-products></ul><div class="row"><button type="button" data-open-all>${esc(t.openAll)}</button></div><div data-msg-products></div>`)}
`)}
${panel("veri", `${sec("verilerim", 9, t.download, `<p class="muted">${esc(t.downloadNote)}</p><a class="button" href="/v1/verilerim" download>${esc(t.download)}</a>`)}
${sec("sil", 10, t.delete, `<p><a href="/hesap?sekme=veri&amp;dil=${lang}#verilerim" data-goto="verilerim">${esc(t.deleteDownloadFirst)}</a></p><h4>${esc(t.deleteKeptTitle)}</h4><p class="muted">${esc(t.deleteKept)}</p>
<div class="card pending" data-delete-pending hidden><p data-delete-pending-text></p><p class="muted">${esc(t.delPending)}</p><button type="button" data-delete-cancel>${esc(t.delCancel)}</button></div>
<form data-form="delete" class="danger-zone" novalidate><p>${esc(t.deleteLead)}</p>
<label>${esc(t.deletePassword)}<input type="password" name="password" autocomplete="current-password"></label><div data-msg></div><button type="submit" class="danger">${esc(t.delete)}</button></form>`)}
`)}
${panel("rozetler", `<section class="card" id="rozetler"><h3>${esc(t.badgesTitle)}</h3><p class="muted">${esc(t.badgesNote)}</p><div data-badges></div></section><section class="card" id="kayitlar"><h3>${esc(t.recordsTitle)}</h3><p class="muted">${esc(t.recordsNote)}</p><div data-records></div></section>`)}
</div>`;
      page(res, { ...base, title: t.title, data: { ...base.data, countries: COUNTRIES, social: SOCIAL, badgeNames: BADGE_NAMES[lang] || BADGE_NAMES.en, demo }, body });
      return true;
    }
    return false;
  };
}

/* Girişten sonra dönülecek site yolu: "/" ile başlar, "//" ya da "/\" ile başlamaz, kontrol karakteri ve boşluk yok */
export function safeReturn(v) {
  const x = String(v || "");
  if (!x || x.length > 300 || !x.startsWith("/") || x.startsWith("//") || x.startsWith("/\\")) return null;
  if (/[\s\\\u0000-\u001f\u007f]/.test(x)) return null;
  return x;
}

const FIELD_LABEL = { ad: "firstName", soyad: "lastName", takmaAd: "nickname", foto: "photo", dogumTarihi: "birthDate", cinsiyet: "gender", telefon: "phone", ulke: "country", sehir: "city", meslek: "job", hakkimda: "about", sosyal: "social" };
const DATA = JSON.parse(readFileSync(new URL("../data/web-texts.json", import.meta.url), "utf8"));
const COOKIE = DATA.cookie;
const BADGE_NAMES = DATA.badges;
const ROZET = DATA.rozet;
/* Altbilgi (standart madde 1, 5.44; sitedeki build.mjs listForm/socialRow/legalRow ile aynı iskelet): 1. satırda liste
   formu (yalnız katılım talebi, 5.43), Bumba Group'un sekiz hesabı ve Life rozeti; 2. satırda telif ve hukuki bağlantılar.
   Liste formunun betiği hesap.js'te; betiksizde form doğrudan gönderilir, sonuç #liste-tamam / #liste-hata ile döner. */
const FOUNDED = 2023;
const LIST_LANGS = ["tr", "en"];
function footer(lang, cfg, path) {
  const F = DATA.foot[lang] || DATA.foot.en, l = F.list, f = F.footer, tr = lang === "tr";
  const here = cfg.publicUrl + (String(path || "/").split("#")[0].split("?")[0] || "/") + (tr ? "" : `?dil=${lang}`);
  const privacy = cfg.siteUrl + (tr ? "/gizlilik/" : `/${lang}/privacy/`);
  const form = `<form class="liste-form" id="liste-form" action="https://bumbagroup.com/api/liste/katil" method="post" data-bad="${esc(l.badEmail)}" data-fail="${esc(l.sendFail)}">
<input type="hidden" name="site" value="saat-tarih"><input type="hidden" name="dil" value="${LIST_LANGS.includes(lang) ? lang : "en"}">
<input type="hidden" name="gizlilik" value="${esc(privacy)}"><input type="hidden" name="kaynak" value="${esc(here)}"><input type="hidden" name="donus" value="${esc(here)}">
<input class="bot-tuzagi" type="text" name="web_sitesi" tabindex="-1" autocomplete="off" aria-hidden="true">
<label for="liste-eposta" class="sr">${esc(l.label)}</label>
<div class="liste-row"><span class="liste-alan"><input id="liste-eposta" type="email" name="eposta" required maxlength="254" autocomplete="email" inputmode="email" pattern="[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}" placeholder="${esc(l.placeholder)}">
<span class="liste-tamam" id="liste-tamam" role="status" hidden>${esc(l.received)}</span></span><button type="submit" id="liste-katil">${esc(l.submit)}</button></div>
<span class="liste-hata" id="liste-hata" role="alert"></span></form>`;
  const social = `<ul class="foot-social">${DATA.social.map(([u, n, d]) => `<li><a href="${u}" rel="noopener" aria-label="Bumba Group ${n}"><svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true" focusable="false"><path fill="currentColor" d="${d}"/></svg></a></li>`).join("")}</ul>`;
  const B = "https://bumbagroup.com";
  const links = [
    [privacy, f.privacy], [`${B}${tr ? "" : "/en"}/uyelik-sozlesmesi`, f.terms], [`${B}${tr ? "" : "/en"}/uyelik-aydinlatma`, f.memberNotice],
    [`${B}/liste/aydinlatma${tr ? "" : "?dil=en"}`, l.popupTitle], [`${B}${tr ? "" : "/en"}/hesap-silme/saat-tarih`, f.deletion], [`${B}/cerez-politikasi${tr ? "" : "?dil=en"}`, F.policy],
  ].map(([u, n]) => `<li><a href="${esc(u)}" rel="noopener">${esc(n)}</a></li>`).join("");
  return `<footer class="foot"><div class="foot-row">${form}${social}<div class="foot-sign">${badge(lang)}</div></div>
<div class="foot-legal"><p class="foot-copy"><bdi>© ${FOUNDED} ${PRODUCT_NAME}.</bdi> ${esc(f.rights)}</p><ul class="foot-links" aria-label="${esc(f.legal)}">${links}<li><button type="button" class="link-btn" data-cookie="prefs">${esc(F.prefs)}</button></li></ul></div></footer>`;
}
/* Bumba rozeti (madde 1; 5.27): Türkçe sayfada Türkçe rozet, öbür dillerde İngilizce rozet ve /en/life */
function badge(lang) {
  const tr = lang === "tr";
  const f = tr ? "life" : "life-en";
  const w = tr ? 164 : 170;
  const img = (cls, file) => `<img class="${cls}" src="https://bumbagroup.com/rozet/${file}.svg" width="${w}" height="28" alt="${esc(ROZET[lang].alt)}">`;
  return `<a class="badge" href="https://bumbagroup.com/${tr ? "" : "en/"}life" rel="noopener" title="${esc(ROZET[lang].title)}">${img("only-light", f)}${img("only-dark", `${f}-koyu`)}</a>`;
}
