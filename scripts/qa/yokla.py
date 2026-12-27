import re, sys, urllib.request, urllib.robotparser

UA = "Mozilla/5.0 (Linux; Android 13) AriesKariyer/1.0"

def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": UA, "Accept-Language": "tr"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.geturl(), r.read().decode("utf-8", "replace")

def allowed(url):
    base = "/".join(url.split("/")[:3])
    try:
        _, txt = get(base + "/robots.txt")
    except Exception as e:
        print("robots yok", e); return True
    rp = urllib.robotparser.RobotFileParser(); rp.parse(txt.splitlines())
    return rp.can_fetch(UA, url)

def show(url, needle_re, width=1800, count=3):
    print("\n=====", url)
    if not allowed(url):
        print("robots: izin yok"); return ""
    try:
        final, html = get(url)
    except Exception as e:
        print("HATA", e); return ""
    html = re.sub(r"<(script|style)\b.*?</\1>", "", html, flags=re.S | re.I)
    html = re.sub(r"\n\s*\n+", "\n", html)
    print("final:", final, "uzunluk:", len(html))
    hits = [m.start() for m in re.finditer(needle_re, html, re.I)]
    print("eşleşme:", len(hits))
    last = -10**9; shown = 0
    for h in hits:
        if h - last < width: continue
        print("--- @", h); print(html[max(0, h - 500):h + width - 500]); last = h; shown += 1
        if shown >= count: break
    return html

show("https://kamuilan.sbb.gov.tr/", r"ilanDetay|IlanDetay", 2600, 3)
page = show("https://www.memurlar.net/ilan", r'href="/ilan/\d+/', 1500, 4)
cats = sorted(set(re.findall(r'href="((?:https://www\.memurlar\.net)?/ilankategori/[^"]+)"', page)))
print("KATEGORILER", cats)
for c in cats:
    if re.search("daimi|4-?b|kpss", c, re.I):
        show(c if c.startswith("http") else "https://www.memurlar.net" + c, r'href="/ilan/\d+/', 1500, 3)
m = re.search(r'href="((?:https://www\.memurlar\.net)?/ilan/\d+/[^"]+)"', page)
if m:
    u = m.group(1); u = u if u.startswith("http") else "https://www.memurlar.net" + u
    show(u, r"Son başvuru|<h1", 2500, 3)
