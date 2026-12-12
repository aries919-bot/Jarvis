# S86 durum (12 Aralık 2026)

Kod dalı: `is/pdf-sartlar` (S83, `0ec4fcd`). Açık PR'ların hepsi Cem'in merge onayını bekliyor.

- Derleme kanıtı (Actions): Jarvis #108 (`is/devir-duzeni`, düzen) build BAŞARILI; Jarvis #109 (`is/pdf-sartlar` → `is/nitelik-yas-iptal`, S83 kodu) build BAŞARILI (birim test + lint + APK). jarvis-cloud #18 sonucu görülemedi (token check-runs için 403).
- Sıradaki iş yapıldı: ölçüm kodu silme. Dal `is/olcum-kodu-sil` (`f546688`, tabanı `is/pdf-sartlar`), PR #110. `CareerPerf.kt` ve 13 çağrı satırı silindi (32 silme, 0 ekleme), grep boş. Derleme HENÜZ YOK: `is/pdf-sartlar`'daki eski `android.yml` yeni dalları derlemiyor; `is/**` kuralı #108'de.
- Dikkat 1: AGENTS.md'deki "Actions is/** dallarını derler" ve `is.sh durum`/`not` komutları #108 birleşene kadar yalnız `is/devir-duzeni` dalında var. O zamana kadar başka dalda: `git show origin/is/devir-duzeni:is.sh > /tmp/is.sh; bash /tmp/is.sh not`.
- Dikkat 2: Denetçi (Groq) bulut ortamında çalışmıyor; kapı olarak Actions (birim test + lint + APK) kullanılıyor.

Siradaki:
1. Cem: #108 için "Onay: PR #108'i merge et". Birleşince #110 için derleme tetikle (boş commit veya kapat/yeniden aç) ve sonucu PR'a yaz.
2. Cem telefonda `test-apk` APK'sını (S83, `0ec4fcd`) dener: Tarım ve Orman ve Munzur ilanında 9 kriter.
3. Sonra Takip "Şartlar", "Başvuru yeri" (S83 listesinden; ölçüm kodu silme tamam).
4. #110 yeşilse merge onayı, sonra #109.

Cem'e soru: Yok.
