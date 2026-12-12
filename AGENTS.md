# BASLAMADAN ONCE (her bulut, her oturum)
1. `bash is.sh durum`: en son oturum notunu (durum dalindaki SNN_DURUM.md) yazdirir. Guncel durum yalniz oradadir.
2. Notun basindaki "Kod dali"nda calis. Varsayilan dala veya main'e guvenme, eski olabilir.
3. docs/HARITA.md 25 Kasim 2026'da kaldi. SNN_DURUM.md ile celisirse SNN_DURUM.md gecerlidir.

# Is akisi
- Her is ayri dalda: `bash is.sh baslat <ad>`. Dal adi kilittir: `is/<ad>` zaten varsa baska bir bulut calisiyordur, dokunma, baska is sec.
- main ve kod dalina dogrudan yazma yok. force push yok.
- Is bitince `bash is.sh bitir`: denetci (Groq) `git diff <kod dali>` inceler. ONAY yoksa duzelt.
- Denetci ONAY'i yalniz PR acma izni verir. Merge'i yalniz Cem yapar: "Onay: PR #N'yi merge et".
- Actions is/**, fix/**, feat/** dallarini otomatik derler ve test eder. Kirmizi ise kendi dalini duzelt, baska dala dokunma.
- Her oturum sonunda not yaz: `bash is.sh not` (icerigi stdin'den alir, numarayi kendisi verir). Sablon DURUM.md'de.

# Cem yokken (bensiz calisma)
- Sira: son SNN_DURUM.md'deki "Siradaki" listesi, yukaridan asagi.
- Bir seferde tek is: dal ac, yap, Actions'in derlemesini bekle, `bash is.sh bitir`, PR ac, `bash is.sh not`, DUR.
- Yasak: merge, canli deploy (jarvis-cloud main), dal silme, force push, gizli bilgi yazmak.
- Karar gerekiyorsa soruyu nota yaz ve siradaki baska ise gec. Tahminle buyuk degisiklik yapma.

# Roller
- guclu: orta/cok dosyali isler. kucuk: yalniz tek dosya, basit isler.
- denetci: yazmaz, sadece ONAY/RED.
- Zor is (mimari, tasarim): Claude'la planla, sonra uygulat.
- Tavily: gorev basina en fazla 20 arama, basic derinlik. Ayda 1000 kredi var.
- Anahtari/gizli bilgiyi dosyaya veya ciktiya yazma.

## Evren kurali
- Evren (kamu platformu) modellerine Ai.kt (Worker adresi var) ve docs/ klasorunu oldugu gibi verme; gerekirse adres satirlarini cikararak parca ver.
- Anahtar, token ve Worker adresi hicbir modele gitmez.

HARITA KURALI: docs/HARITA.md 1200+ satir. Bastan sona okuma; grep -n ile yeri dogrula, yalniz o araligi oku.
