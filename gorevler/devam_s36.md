# Devam notu (5 Aralık 2026, S38 sonrası)

Kod: is/nitelik-yas-iptal (S29-S38 push edildi; son: 88eafc4). main ile birleştirme yok. Ayrıntı: s36_kayit.md, s37_kayit.md, s38_kayit.md.

## Durum
- S29-S36: APK derlendi (47563669479) ve Cem telefonda denedi, beğendi.
- S37 (CV PDF başlık) ve S38 (e-Devlet notu + test): push edildi, DERLENMEDİ, telefonda denenmedi. O oturumda yalnız GitHub API vardı.

## Sıradaki iş
1. Tek derleme: gh workflow run "Android APK" --repo aries919-bot/Jarvis --ref is/nitelik-yas-iptal ; yeni ExternalLinksTest geçti mi bak.
2. Telefonda: uzun CV PDF'inde başlık sayfa sonunda tek kalmıyor mu; Kariyer Kapısı/e-Devlet bağlantısında not çıkıyor mu.
3. Açık işler (CareerActivity.kt gerektirenler kabuklu oturumda): "Başvur" düğmesini kaynağa göre yönlendirmek (kariyerkapisi.gov.tr/isealim, iskur.gov.tr); yarım CV.pdf (geçici dosya + yeniden adlandırma); kadro bazında uygunluk ve 20.000 karşlık sınırı (MAX_SCAN_CHARS, MAX_EXTRACT_CHARS; yalnız sayıyı büyütme, kadro karmaşası riski); ExtendedCandidateProfile varsayılanları (kpssYear 2024, ortaokul/ön lisans; testler etkilenir, kabuklu oturumda test çalıştırarak); docs/KAYNAKLAR.md; taratılmış PDF/OCR testi; derleme logundaki exit code 1.
