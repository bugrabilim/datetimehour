#!/usr/bin/env python3
"""App Store Connect inceleme durumu ve yeniden gönderme (iOS inceleme iş akışı çalıştırır).

  durum         : uygulamanın App Store sürümlerini, inceleme gönderimlerini (öğeleriyle) ve TestFlight test gruplarını
                  (kullanıcıları ve yapılarıyla) yazar; hiçbir şey değiştirmez. Depo herkese açık olduğu için iş akışı
                  çıktısı da herkese açıktır: e-posta adresleri kısaltılarak yazılır (ör. e***@gmail.com), ad yazılmaz.
  yeniden-gonder: "Unresolved Issues" durumundaki gönderimde reddedilen öğeleri çözüldü olarak işaretler ve gönderimi
                  yeniden incelemeye yollar. Apple'ın bilgi isteğine App Store Connect'te yanıt verildikten sonra
                  "Resubmit to App Review" düğmesi kapalı kalırsa kullanılır.

Anahtar ortam değişkenlerinden gelir (ASC_KEY_ID, ASC_ISSUER_ID, ASC_KEY_P8); değerleri hiçbir yere yazılmaz.
"""
import json
import os
import sys
import time
import urllib.error
import urllib.request

import jwt

API = "https://api.appstoreconnect.apple.com/v1"
BUNDLE_ID = "tr.bumba.time"


def token():
    now = int(time.time())
    return jwt.encode(
        {"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 15 * 60, "aud": "appstoreconnect-v1"},
        os.environ["ASC_KEY_P8"],
        algorithm="ES256",
        headers={"kid": os.environ["ASC_KEY_ID"], "typ": "JWT"},
    )


def call(method, path, body=None):
    url = path if path.startswith("http") else API + path
    req = urllib.request.Request(url, method=method, data=json.dumps(body).encode() if body else None)
    req.add_header("Authorization", "Bearer " + token())
    req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req) as r:
            raw = r.read()
            return json.loads(raw) if raw else {}
    except urllib.error.HTTPError as e:
        print(f"HATA {method} {path}: {e.code} {e.read().decode(errors='replace')}")
        sys.exit(1)


def app_id():
    apps = call("GET", f"/apps?filter[bundleId]={BUNDLE_ID}")["data"]
    if not apps:
        sys.exit(f"{BUNDLE_ID} bulunamadı")
    return apps[0]["id"]


def submissions(aid):
    return call("GET", f"/reviewSubmissions?filter[app]={aid}&filter[platform]=IOS&limit=20")["data"]


def items(sid):
    return call("GET", f"/reviewSubmissions/{sid}/items?include=appStoreVersion&limit=50")["data"]


def status(aid):
    for v in call("GET", f"/apps/{aid}/appStoreVersions?limit=5")["data"]:
        a = v["attributes"]
        print(f"Sürüm {a['versionString']}: appStoreState={a.get('appStoreState')} appVersionState={a.get('appVersionState')}")
    for s in submissions(aid):
        a = s["attributes"]
        print(f"Gönderim {s['id']}: state={a.get('state')} submitted={a.get('submittedDate')}")
        for it in items(s["id"]):
            print(f"  öğe {it['id']}: state={it['attributes'].get('state')}")


def age_rating(aid):
    """Yaş derecelendirmesi: her uygulama bilgisi kaydının mağaza derecesi ve beyan yanıtları (boş olanlar None)."""
    print("--- Yaş derecelendirmesi ---")
    for info in call("GET", f"/apps/{aid}/appInfos?limit=10")["data"]:
        a = info["attributes"]
        print(f"Uygulama bilgisi {info['id']}: state={a.get('state') or a.get('appStoreState')} "
              f"appStoreAgeRating={a.get('appStoreAgeRating')}")
        # Bölgeye özgü dereceler (Avustralya, Brezilya, Fransa, Kore…) ve öbür alanlar da yazılır:
        # inceleme "derece yok" derse hangi alanın boş kaldığı buradan görülür.
        for k, v in sorted(a.items()):
            print(f"    {k} = {v}")
        decl = call("GET", f"/appInfos/{info['id']}/ageRatingDeclaration").get("data") or {}
        if not decl:
            print("  beyan yok")
            continue
        print(f"  beyan {decl['id']}:")
        for k, v in sorted(decl.get("attributes", {}).items()):
            print(f"    {k} = {v}")


def version_age(aid):
    """Sürüme bağlı eski beyan (API'de kullanımdan kalkan yol) ve sürümün aygıt/derece ile ilgili alanları."""
    print("--- Sürümler (yaş derecesiyle ilgili) ---")
    for v in call("GET", f"/apps/{aid}/appStoreVersions?limit=5")["data"]:
        a = v["attributes"]
        print(f"Sürüm {a.get('versionString')} ({v['id']}): platform={a.get('platform')} "
              f"reviewType={a.get('reviewType')} releaseType={a.get('releaseType')}")
        url = API + f"/appStoreVersions/{v['id']}/ageRatingDeclaration"
        req = urllib.request.Request(url)
        req.add_header("Authorization", "Bearer " + token())
        try:
            with urllib.request.urlopen(req) as r:
                d = (json.loads(r.read() or b"{}").get("data") or {})
            if d:
                empty = [k for k, x in sorted(d.get("attributes", {}).items()) if x is None]
                print(f"  sürüme bağlı beyan {d['id']}: boş alanlar = {', '.join(empty) or '-'}")
            else:
                print("  sürüme bağlı beyan yok")
        except urllib.error.HTTPError as e:
            print(f"  sürüme bağlı beyan okunamadı: {e.code}")


def mask(email):
    if not email or "@" not in email:
        return "(e-posta yok)"
    user, domain = email.split("@", 1)
    return user[:1] + "***@" + domain


def beta_groups(aid):
    """TestFlight grupları: iç/dış, otomatik dağıtım, kullanıcılar (kısaltılmış e-posta, durum) ve gruptaki yapılar."""
    groups = call("GET", f"/apps/{aid}/betaGroups?limit=50")["data"]
    print(f"--- TestFlight grupları ({len(groups)}) ---")
    for g in groups:
        a = g["attributes"]
        kind = "iç" if a.get("isInternalGroup") else "dış"
        auto = " · otomatik dağıtım açık" if a.get("hasAccessToAllBuilds") else ""
        link = " · herkese açık bağlantı açık" if a.get("publicLinkEnabled") else ""
        print(f"Grup \"{a.get('name')}\" ({kind}{auto}{link})")
        testers = call("GET", f"/betaGroups/{g['id']}/betaTesters?limit=200")["data"]
        print(f"  kullanıcılar ({len(testers)}):")
        for t in testers:
            ta = t["attributes"]
            print(f"    {mask(ta.get('email'))} · {ta.get('inviteType') or '-'} · {ta.get('state') or '-'}")
        builds = call("GET", f"/betaGroups/{g['id']}/builds?limit=200")["data"]
        nums = sorted((b["attributes"].get("version") for b in builds), key=lambda v: int(v) if str(v).isdigit() else 0)
        print(f"  yapılar ({len(builds)}): {', '.join(map(str, nums)) or '-'}")


def resubmit(aid):
    open_subs = [s for s in submissions(aid) if s["attributes"].get("state") == "UNRESOLVED_ISSUES"]
    if not open_subs:
        print("Çözülmemiş sorunlu gönderim yok; yapılacak bir şey yok.")
        return
    for s in open_subs:
        for it in items(s["id"]):
            if it["attributes"].get("state") == "REJECTED":
                call("PATCH", f"/reviewSubmissionItems/{it['id']}",
                     {"data": {"type": "reviewSubmissionItems", "id": it["id"], "attributes": {"resolved": True}}})
                print(f"Öğe {it['id']} çözüldü olarak işaretlendi")
        r = call("PATCH", f"/reviewSubmissions/{s['id']}",
                 {"data": {"type": "reviewSubmissions", "id": s["id"], "attributes": {"submitted": True}}})
        print(f"Gönderim {s['id']} yeniden incelemeye yollandı: state={r['data']['attributes'].get('state')}")


def membership_declarations(aid, version="1.1"):
    """Üyelik aşama 2 (halkalar, gruplar) için 1.1'in App Store bilgileri: sürüm taslağı yoksa açılır (gönderilmez),
    yeni uygulama bilgisinin yaş beyanında Kullanıcı içeriği evet, Mesajlaşma ve sohbet hayır yazılır ve İnceleme
    notu APP_REVIEW_NOTES.md'den girilir. İletişim bilgileri 1.0'dan kopyalanır, ekrana yazılmaz. Deneme hesabı ve
    Uygulama Gizliliği App Store Connect'in web sayfasında elle girilir (API anahtarıyla yazılamaz, sır depoya girmez)."""
    import time
    print(f"--- Üyelik beyanları ({version}) ---")
    vs = call("GET", f"/apps/{aid}/appStoreVersions?filter[platform]=IOS&limit=10")["data"]
    ver = next((v for v in vs if v["attributes"].get("versionString") == version), None)
    if ver is None:
        ver = call("POST", "/appStoreVersions", {"data": {"type": "appStoreVersions",
            "attributes": {"versionString": version, "platform": "IOS", "releaseType": "AFTER_APPROVAL"},
            "relationships": {"app": {"data": {"type": "apps", "id": aid}}}}})["data"]
        print(f"Sürüm {version} taslağı açıldı ({ver['id']}); incelemeye gönderilmedi")
    else:
        print(f"Sürüm {version} zaten var: {ver['attributes'].get('appStoreState')}")
    info = None
    for _ in range(10):
        infos = call("GET", f"/apps/{aid}/appInfos?limit=10")["data"]
        info = next((i for i in infos if (i["attributes"].get("state") or "") not in
                     ("READY_FOR_DISTRIBUTION", "REPLACED_WITH_NEW_INFO")), None)
        if info:
            break
        time.sleep(3)
    if not info:
        sys.exit("Düzenlenebilir uygulama bilgisi bulunamadı")
    decl = call("GET", f"/appInfos/{info['id']}/ageRatingDeclaration")["data"]
    call("PATCH", f"/ageRatingDeclarations/{decl['id']}", {"data": {"type": "ageRatingDeclarations",
         "id": decl["id"], "attributes": {"userGeneratedContent": True, "messagingAndChat": False}}})
    print(f"Yaş beyanı ({info['id']}): userGeneratedContent=True, messagingAndChat=False")
    here = os.path.dirname(os.path.abspath(__file__))
    notes = open(os.path.join(here, "..", "APP_REVIEW_NOTES.md"), encoding="utf-8").read().split("\n---\n", 1)[1].strip()
    if len(notes) > 4000:
        sys.exit(f"İnceleme notu {len(notes)} karakter, 4000'i aşıyor")
    contact = {}
    old = next((v for v in vs if v["attributes"].get("versionString") != version
                and v["attributes"].get("appStoreState") == "READY_FOR_SALE"), None)
    if old:
        d = call("GET", f"/appStoreVersions/{old['id']}/appStoreReviewDetail").get("data") or {}
        contact = {k: v for k, v in (d.get("attributes") or {}).items()
                   if k in ("contactFirstName", "contactLastName", "contactPhone", "contactEmail") and v}
    cur = call("GET", f"/appStoreVersions/{ver['id']}/appStoreReviewDetail").get("data")
    attrs = {"notes": notes}
    if cur:
        have = cur.get("attributes") or {}
        attrs.update({k: v for k, v in contact.items() if not have.get(k)})
        call("PATCH", f"/appStoreReviewDetails/{cur['id']}",
             {"data": {"type": "appStoreReviewDetails", "id": cur["id"], "attributes": attrs}})
    else:
        attrs.update(contact)
        call("POST", "/appStoreReviewDetails", {"data": {"type": "appStoreReviewDetails", "attributes": attrs,
             "relationships": {"appStoreVersion": {"data": {"type": "appStoreVersions", "id": ver["id"]}}}}})
    print(f"İnceleme notu yazıldı ({len(notes)} karakter); iletişim alanı kopyalandı: {len(contact)}/4")
    print("Elle kalanlar: deneme hesabı (Sign-In Information) ve Uygulama Gizliliği")


def review_detail(aid):
    """İnceleme bilgisi: deneme hesabı işaretli mi, ad/şifre dolu mu (değerler yazılmaz), not uzunluğu."""
    print("--- İnceleme bilgisi ---")
    for v in call("GET", f"/apps/{aid}/appStoreVersions?filter[platform]=IOS&limit=3")["data"]:
        d = call("GET", f"/appStoreVersions/{v['id']}/appStoreReviewDetail").get("data") or {}
        a = d.get("attributes") or {}
        print(f"Sürüm {v['attributes'].get('versionString')}: demoAccountRequired={a.get('demoAccountRequired')} "
              f"ad={'dolu' if a.get('demoAccountName') else 'boş'} şifre={'dolu' if a.get('demoAccountPassword') else 'boş'} "
              f"not={len(a.get('notes') or '')} karakter")


if __name__ == "__main__":
    action = sys.argv[1] if len(sys.argv) > 1 else "durum"
    aid = app_id()
    # Uygulamanın Apple kimliği (herkese açık; mağaza bağlantısı apps.apple.com/app/id<kimlik>)
    print(f"Uygulama Apple kimliği: {aid} · https://apps.apple.com/app/id{aid}")
    if action == "yeniden-gonder":
        resubmit(aid)
        print("--- güncel durum ---")
    if action == "uyelik-beyan":
        membership_declarations(aid)
        print("--- güncel durum ---")
    status(aid)
    age_rating(aid)
    version_age(aid)
    review_detail(aid)
    beta_groups(aid)
