/* Kâbe canlı (28 Kasım 2026): Suudi Yayın Kurumu'nun resmî KSA Qur'an TV kanalı, YouTube'un gelişmiş gizlilik oynatıcısıyla
   (youtube-nocookie.com), yayının video kimliğiyle (src/data/kaaba.json; kanal adresiyle gömme oynamıyor). Oynatıcı yalnız "Harita ve dış veri" izniyle eklenir; izin yoksa yer tutucu ve "Canlı yayını göster"
   düğmesi (düğme izni açar, consent.js kaydeder ve sth-consent olayını yayar). Görüntü YouTube'dan doğrudan gelir. */
(function () {
  "use strict";
  var doc = document;
  var root = doc.querySelector("[data-kaaba]");
  if (!root) return;
  var box = root.querySelector("[data-kb-player]"), ph = root.querySelector("[data-kb-ph]");
  /* Mekke ya da Medine (26 Aralık 2026): seçim yalnız bu sayfada, kaydedilmez */
  var SRC = { mecca: root.getAttribute("data-kb-src") || "", medina: root.getAttribute("data-kb-src-medina") || "" };
  var src = SRC.mecca, pick = "mecca";
  var heading = root.querySelector("[data-kb-heading]"), h0 = heading ? heading.textContent : "";
  Array.prototype.forEach.call(root.querySelectorAll("[data-kb-pick]"), function (b) {
    b.addEventListener("click", function () {
      var v = b.getAttribute("data-kb-pick");
      if (v === pick || !SRC[v]) return;
      pick = v; src = SRC[v];
      Array.prototype.forEach.call(root.querySelectorAll("[data-kb-pick]"), function (o) {
        var on = o.getAttribute("data-kb-pick") === v;
        o.setAttribute("aria-pressed", on ? "true" : "false");
        o.classList.toggle("btn-ghost", !on);
      });
      Array.prototype.forEach.call(root.querySelectorAll("[data-kb-for]"), function (p) { p.hidden = p.getAttribute("data-kb-for") !== v; });
      if (heading) heading.textContent = v === "medina" ? heading.getAttribute("data-kb-h-medina") : h0;
      if (frame) { frame.remove(); frame = null; }
      show();
    });
  });
  var S = window.sth || {}, X = (S.T && S.T.kb) || {};
  var allowed = function () { return !!(window.sthConsent && window.sthConsent.ext()); };
  var frame = null;
  function show() {
    if (!box || src.indexOf("https://www.youtube-nocookie.com/embed/") !== 0) return;
    if (!allowed()) {
      if (frame) { frame.remove(); frame = null; }
      if (ph) ph.hidden = false;
      box.classList.remove("is-live");
      return;
    }
    if (frame) return;
    var f = doc.createElement("iframe");
    f.src = src + "&hl=" + encodeURIComponent(S.lang || "en");
    f.title = X.title || "YouTube";
    f.setAttribute("allow", "autoplay; encrypted-media; picture-in-picture; fullscreen");
    f.setAttribute("referrerpolicy", "strict-origin-when-cross-origin");
    f.setAttribute("allowfullscreen", "");
    if (ph) ph.hidden = true;
    box.appendChild(f); box.classList.add("is-live");
    frame = f;
  }
  window.addEventListener("sth-consent", show);
  show();
})();
