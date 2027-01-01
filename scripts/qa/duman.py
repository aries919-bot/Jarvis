#!/usr/bin/env python3
"""Emülatörde duman testi: her ekranı açar, temel işlemleri yapar, çökmeleri yazar.
Sonuç ve küçültülmüş ekran görüntüleri iş günlüğüne basılır."""
import base64, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

PKG = "com.cem.jarvis"
results, shots = [], []


def adb(*args, timeout=60):
    try:
        return subprocess.run(["adb", *args], capture_output=True, timeout=timeout).stdout.decode("utf-8", "replace")
    except subprocess.TimeoutExpired:
        return ""


def sh(cmd, timeout=60):
    return adb("shell", cmd, timeout=timeout)


def nodes():
    for _ in range(3):
        sh("rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml")
        xml = adb("exec-out", "cat", "/sdcard/u.xml")
        try:
            return list(ET.fromstring(xml).iter("node"))
        except ET.ParseError:
            time.sleep(1.5)
    return []


def screen_text():
    return "\n".join((n.get("text") or "") + " " + (n.get("content-desc") or "") for n in nodes())


def center(n):
    a = list(map(int, re.findall(r"\d+", n.get("bounds"))))
    return (a[0] + a[2]) // 2, (a[1] + a[3]) // 2


def find(label, exact=True, field=False):
    for n in nodes():
        if field and "EditText" not in (n.get("class") or ""):
            continue
        for v in (n.get("text"), n.get("content-desc"), n.get("hint")):
            if v and (v == label if exact else label in v):
                return n
    return None


def tap(label, exact=True, scrolls=6, field=False):
    for i in range(scrolls + 1):
        n = find(label, exact, field)
        if n is not None:
            x, y = center(n)
            sh(f"input tap {x} {y}")
            time.sleep(1.2)
            return True
        if i < scrolls:
            sh("input swipe 300 1300 300 700 300")
            time.sleep(0.6)
    return False


def keyboard_shown():
    return "mInputShown=true" in sh("dumpsys input_method")


def type_into(label, value):
    if not tap(label, exact=False, field=True):
        return False
    sh("input text '%s'" % value.replace(" ", "%s"))
    time.sleep(0.6)
    if keyboard_shown():
        sh("input keyevent 4")
        time.sleep(0.8)
    return True


def crashes():
    log = adb("logcat", "-d", "-v", "brief", "AndroidRuntime:E", "ActivityManager:E", "*:S")
    if "FATAL EXCEPTION" in log or f"ANR in {PKG}" in log:
        return "\n".join(log.splitlines()[:60])
    return ""


def alive():
    return PKG in sh("dumpsys activity activities | grep -E 'ResumedActivity|mResumedActivity'")


def shot(name):
    adb("shell", "screencap -p /sdcard/s.png")
    local = f"/tmp/{len(shots):02d}-{name}.png"
    adb("pull", "/sdcard/s.png", local)
    if os.path.exists(local):
        jpg = local[:-4] + ".jpg"
        subprocess.run(["convert", local, "-resize", "300x", "-quality", "55", jpg])
        shots.append(jpg)


def check(name, ok, detail=""):
    boom = crashes()
    if boom:
        ok, detail = False, boom
        adb("logcat", "-c")
    results.append((name, ok, detail))
    print(("GECTI " if ok else "KALDI ") + name, flush=True)
    if detail and not ok:
        print(detail, flush=True)


def launch():
    sh(f"am force-stop {PKG}")
    sh(f"am start -W -n {PKG}/.MainActivity")
    time.sleep(3)


def tool(page):
    sh(f"am force-stop {PKG}")
    sh(f"am start -W -n {PKG}/.tools.ToolsActivity --es page {page}")
    time.sleep(2.5)


def drawer():
    menu = ["Ana Sayfa", "Ara", "Günlük Özet", "İş ve Kariyer", "Sana Uygun: Kamu", "Sana Uygun: Özel", "KPSS", "Piyasa Merkezi", "Bütçe", "Hava Durumu", "Film ve Dizi",
            "Haberler", "Ajanda, Alışkanlık ve Odak", "Özetle", "Ön Yazı ve Mülakat", "Çalışma Takibi", "Başvuru Dosyam", "Sohbet Geçmişi",
            "Hatırlatmalar", "Favoriler", "Hakkında", "Ayarlar"]
    for i, item in enumerate(menu):
        try:
            launch()
            ok = tap("Menü")
            if i == 0:
                time.sleep(1)
                shot("cekmece")
            ok = ok and (tap(item, scrolls=3) or tap(item, exact=False, scrolls=2))
            time.sleep(2)
            shot(f"menu{i}")
            check(f"menü: {item}", ok and alive(), "" if ok else "menüde bulunamadı. Ekran:\n" + screen_text()[:1500])
        except Exception as e:
            check(f"menü: {item}", False, repr(e))


def flows():
    launch()
    ok = tap("Menü") and tap("Ara", scrolls=3)
    time.sleep(2)
    ok = ok and type_into("Sayfa, sohbet, görev, not, ilan, film…", "butce")
    time.sleep(1)
    shot("arama")
    text = screen_text()
    check("genel arama: sonuç", ok and "Bütçe" in text, text[:1500])
    ok = tap("Bütçe")
    time.sleep(2)
    text = screen_text()
    check("genel arama: sayfaya gidiyor", ok and "Tutar" in text, text[:1500])

    tool("study")
    ok = type_into("Konu", "tarih") and type_into("Süre (dakika)", "45") and tap("Kaydet")
    shot("calisma")
    text = screen_text()
    check("çalışma kaydı", ok and "45 dk" in text, text[:1500])
    tool("study")
    ok = tap("Deneme") and type_into("GY doğru", "40") and type_into("GY yanlış", "8") and tap("Neti hesapla ve kaydet")
    shot("deneme")
    text = screen_text()
    check("deneme neti", ok and "38 net" in text, text[:1500])
    tool("dossier")
    ok = tap("Adli sicil kaydı")
    time.sleep(1)
    shot("dosya")
    text = screen_text()
    check("belge işaretleme", ok and "1/11 belge hazır" in text, text[:1500])
    ok = tap("Notlar") and type_into("Kurum veya mülakat", "DSI notu") and tap("Notu kaydet")
    text = screen_text()
    check("kurum notu", ok and "DSI notu" in text, text[:1500])

    tool("budget")
    ok = type_into("Tutar", "1250") and tap("Kaydet")
    shot("butce")
    text = screen_text()
    check("bütçe: gider kaydı", ok and "1.250,00" in text, text[:1500])

    tool("agenda")
    ok = type_into("Görev", "deneme gorevi") and tap("Ekle")
    shot("ajanda")
    text = screen_text()
    check("ajanda: görev ekleme", ok and "deneme gorevi" in text, text[:1500])

    ok = tap("Alışkanlık", scrolls=0) or (tool("agenda") or tap("Alışkanlık"))
    ok = ok and type_into("Yeni alışkanlık", "su ic") and tap("Ekle")
    text = screen_text()
    check("alışkanlık ekleme", ok and "su ic" in text, text[:1500])

    tool("agenda")
    ok = tap("Odak") and tap("25 dakika başlat")
    time.sleep(2)
    shot("odak")
    text = screen_text()
    check("odak: başlat", ok and "Durdur" in text and re.search(r"2[45]:\d\d", text) is not None, text[:1500])
    check("odak: durdur", tap("Durdur") and "25 dakika başlat" in screen_text())

    tool("weather")
    time.sleep(10)
    shot("hava")
    text = screen_text()
    check("hava: veri geliyor", "Güncelleme" in text, text[:1500])

    tool("letter")
    ok = type_into("Kurum", "DSI") and type_into("Pozisyon", "Tekniker") and tap("Metni oluştur")
    sh("input swipe 300 1400 300 500 300")
    time.sleep(1)
    shot("onyazi")
    check("ön yazı: metin", ok and find("Kopyala") is not None or tap("Kopyala"))

    tool("summary")
    ok = type_into("Metin", "Basvurular 15.01.2027 tarihinde sona erer. Adaylarin KPSS puani en az 70 olmalidir. Ilan DSI tarafindan yayimlandi.") and tap("Özetle", scrolls=2)
    # Başlık da "Özetle" olduğu için düğmeyi sonuncu eşleşmeden seç.
    buttons = [n for n in nodes() if n.get("text") == "Özetle"]
    if buttons:
        x, y = center(buttons[-1])
        sh(f"input tap {x} {y}")
        time.sleep(1.5)
    shot("ozet")
    text = screen_text()
    check("özetle: metin", ok and "15.01.2027" in text and "Kopyala" in text, text[:1500])

    launch()
    ok = type_into("Aries'e yaz", "butce")
    ok = ok and tap("Gönder", scrolls=0)
    time.sleep(3)
    shot("sohbet")
    check("sohbet: mesaj gönderme", ok and alive(), screen_text()[:800])


PREFS = f"/data/data/{PKG}/shared_prefs/j.xml"


def set_look(mode, scale):
    """Tema ve yazı boyutunu tercih dosyasına yazar (dosyanın sahibi değişmesin diye üstüne yazılır)."""
    sh(f"am force-stop {PKG}")
    xml = sh(f"cat {PREFS}")
    if "</map>" not in xml:
        return False
    xml = re.sub(r'\s*<string name="aries_(theme_mode|font_scale|accent_choice)">[^<]*</string>', "", xml)
    extra = (f'<string name="aries_theme_mode">{mode}</string>'
             f'<string name="aries_font_scale">{scale}</string>')
    open("/tmp/j.xml", "w").write(xml.replace("</map>", extra + "</map>"))
    adb("push", "/tmp/j.xml", "/data/local/tmp/j.xml")
    sh(f"cat /data/local/tmp/j.xml > {PREFS}")
    return True


def look():
    """Açık tema + çok büyük yazı: her ana ekran açılıyor mu, görüntüsü nasıl."""
    for mode, scale, tag in (("light", "xlarge", "acik"), ("ultra_purple", "xlarge", "buyuk")):
        adb("logcat", "-c")
        ok = set_look(mode, scale)
        launch()
        shot(f"{tag}-ana")
        tap("Menü")
        time.sleep(1)
        shot(f"{tag}-cekmece")
        for page in ("today", "budget", "dossier", "agenda"):
            tool(page)
            shot(f"{tag}-{page}")
        tool("weather")
        time.sleep(3)
        if tap("değiştir", exact=False, scrolls=0):
            shot(f"{tag}-diyalog")
        pages = ["CareerActivity", "FinanceActivity", "NewsActivity"] if tag == "acik" else ["CareerActivity"]
        for name in pages:
            activity(name)
            time.sleep(6)
            shot(f"{tag}-{name}")
        check(f"görünüm: {mode} + {scale}", ok and not crashes(), crashes() or "")
    set_look("ultra_purple", "normal")


def rotation():
    tool("budget")
    type_into("Tutar", "77")
    sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1")
    time.sleep(3)
    shot("yatay")
    check("döndürme: yazılan korunuyor", alive() and "77" in screen_text(), screen_text()[:800])
    sh("settings put system user_rotation 0")
    time.sleep(2)


def reminder():
    """Sohbetten hatırlatma kurulur; bildirim gerçekten geliyor mu."""
    launch()
    hour, minute = (int(x) for x in sh("date +%H:%M").strip().split(":"))
    total = (hour * 60 + minute + 2) % 1440
    ok = type_into("Aries'e yaz", f"takvime saat {total // 60:02d}:{total % 60:02d} su ic ekle")
    ok = ok and tap("Gönder", scrolls=0)
    time.sleep(4)
    launch()
    found, start = False, time.time()
    while ok and not found and time.time() - start < 200:
        time.sleep(10)
        found = "Zamanı geldi" in sh("dumpsys notification --noredact")
    sh("cmd statusbar expand-notifications")
    time.sleep(2)
    shot("bildirim")
    sh("cmd statusbar collapse")
    check("hatırlatma: bildirim geliyor", found, sh("dumpsys alarm | grep -i jarvis | head -5"))


def activity(name):
    sh(f"am force-stop {PKG}")
    sh(f"am start -W -n {PKG}/.{name}")
    time.sleep(4)
    if find("Şimdi geç") is not None or find("Kariyer Profil", exact=False) is not None:
        tap("Şimdi geç", scrolls=3)
        time.sleep(2)


def clickables():
    out = []
    for n in nodes():
        if n.get("clickable") != "true" or n.get("package") != PKG or "EditText" in n.get("class", ""):
            continue
        label = n.get("text") or n.get("content-desc") or " ".join(
            c.get("text") for c in n.iter("node") if c.get("text"))
        label = label.strip()[:40]
        if label and label != "Geri" and label not in [o[0] for o in out]:
            out.append((label, center(n)))
    return out


def crawl(name, wait):
    """Ekrandaki her düğmeye tek tek basar; çökeni ve tepki vermeyeni yazar."""
    try:
        activity(name)
        time.sleep(wait)
        shot(name)
        print(f"--- {name} ekran yazısı:\n" + "\n".join(l for l in screen_text().splitlines() if l.strip())[:2500])
        items = clickables()[:22]
        dead = []
        for i, (label, (x, y)) in enumerate(items):
            activity(name)
            before = screen_text()
            sh(f"input tap {x} {y}")
            time.sleep(2.5)
            same = screen_text() == before
            if same:
                dead.append(label)
            elif i < 8:
                shot(f"{name}-{i}")
            check(f"{name}: '{label}'", True)
        print(f"TEPKISIZ {name}: {dead}", flush=True)
    except Exception as e:
        check(f"{name}: gezme", False, repr(e))


def search():
    """İlan araması uçtan uca: sonuç geliyor mu, ilk ilanın ayrıntısı açılıyor mu."""
    activity("CareerActivity")
    ok = tap("İlanları şimdi ara", scrolls=2) or tap("Ara", scrolls=0)
    start = time.time()
    while time.time() - start < 240:
        time.sleep(15)
        if find("Aranıyor", exact=False) is None and find("taranıyor", exact=False) is None:
            break
    print(f"arama süresi: {int(time.time() - start)} sn")
    for i in range(3):
        shot(f"ilan{i}")
        print(f"--- ilan listesi {i}:\n" + "\n".join(l for l in screen_text().splitlines() if l.strip())[:2000])
        sh("input swipe 500 1800 500 700 400")
        time.sleep(1.5)
    check("ilan araması", ok and alive(), screen_text()[:1500])
    suitable_sectors()
    launch()
    activity("CareerActivity")
    time.sleep(8)
    for label in ("SÖZLEŞMELİ", "İŞÇİ", "İşe Başvuru Duyurusu", "Başvuru Duyurusu", "Personeli Alımı"):
        if tap(label, exact=False, scrolls=4):
            time.sleep(25)
            for i in range(3):
                shot(f"ayrinti{i}")
                print(f"--- ayrıntı {i}:\n" + "\n".join(l for l in screen_text().splitlines() if l.strip())[:2500])
                sh("input swipe 500 1800 500 700 400")
                time.sleep(1.5)
            check("ilan ayrıntısı", alive())
            break


def suitable_sectors():
    """Menüden açılan "Sana uygun" listesinde Kamu/Özel ayrımı görünüyor mu."""
    for i, side in enumerate(("Kamu", "Özel")):
        launch()
        ok = tap("Menü") and tap(f"Sana Uygun: {side}", scrolls=3)
        time.sleep(8)
        shot(f"sana-uygun-{i}")
        text = screen_text()
        print(f"--- sana uygun {side}:\n" + "\n".join(l for l in text.splitlines() if l.strip())[:2000])
        check(f"sana uygun: {side}", ok and alive() and "Hepsi" in text and f"{side} " in text, text[:1500])


def monkey():
    launch()
    adb("logcat", "-c")
    out = sh(f"monkey -p {PKG} -s 42 --throttle 150 --pct-syskeys 0 --pct-appswitch 3 -v 2500", timeout=900)
    bad = [l for l in out.splitlines() if "CRASH" in l or "NOT RESPONDING" in l or l.startswith("// Short Msg")]
    check("rastgele 2500 dokunuş", not bad, "\n".join(bad[:10]))


def main():
    adb("root")
    time.sleep(3)
    adb("wait-for-device")
    for p in ("POST_NOTIFICATIONS", "RECORD_AUDIO", "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION",
              "BLUETOOTH_CONNECT", "READ_CONTACTS", "CALL_PHONE", "CAMERA"):
        sh(f"pm grant {PKG} android.permission.{p}")
    adb("logcat", "-G", "8M")
    adb("logcat", "-c")
    launch()
    shot("acilis")
    check("açılış", alive(), screen_text()[:800])
    if sys.argv[1:] == ["gorunum"]:
        rotation()
        reminder()
        look()
    elif sys.argv[1:] == ["ilan"]:
        search()
    else:
        drawer()
        flows()
        search()
        crawl("CareerActivity", 40)
        crawl("FinanceActivity", 12)
        crawl("NewsActivity", 8)
        rotation()
        reminder()
        look()
        monkey()
    failed = [r for r in results if not r[1]]
    print(f"\nOZET: {len(results) - len(failed)}/{len(results)} gecti")
    for name, _, _ in failed:
        print("  KALDI:", name)
    for path in shots:
        print(f"@@IMG {os.path.basename(path)}")
        print("@@B64 " + base64.b64encode(open(path, "rb").read()).decode())
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
