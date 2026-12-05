# DEVIR_NOTU_6 madde taraması (5 Aralık 2026)

Her madde için bu oturumda görülen kanıt. "Bilinmiyor" = bu oturumda koddan veya kayıttan doğrulanmadı; kabuklu oturumda ilgili kayıt (gorevler/sNN_kayit.md) veya kod okunmalı.

- 1 Siyah açılış ekranı / 2 Kariyer yükleme: önceki oturum kaydına göre S16-S20 telefonda denendi, açılış ~0,5 sn. Bu oturumda doğrulanmadı.
- 3 Ayrıntı titremesi: uygunluk önbelleği CareerExpandedEligibility.kt içinde var (96 kayıt, ilan+profil+yıl anahtarı; okundu). Telefonda titreme testi: bilinmiyor.
- 4-5 Gün şeridi, sayfa uzunluğu: "Dün ve önceki gün başlıkları telefonda doğrulanacak" açık iş olarak kayıtlı. Bilinmiyor.
- 6 Çip tekrarları: bilinmiyor.
- 7 İptal ilanı: CareerCancelNotice.kt var (başlıkta "iptal" kanıtı; okundu). Ekran tarafı bilinmiyor.
- 8 CV formu: S26-S29 yapıldı, Cem telefonda beğendi (önceki oturum). Varsayılanlar sorunu (kpssYear 2024, ön lisans) AÇIK: ExtendedCandidateProfile varsayılanları hâlâ kodda (okundu).
- 9 Kaynaklar: Kaynak Kontrol listesi S35 (önceki oturum raporu). docs/KAYNAKLAR.md YOK (curl gerekir, kabuk yok). CareerSourceGaps.kt var (okundu).
- 10 Girişli siteler: S38 ile e-Devlet notu eklendi (ExternalLinks.kt). "Başvur" düğmesinin kaynağa göre adres seçmesi AÇIK (CareerActivity.kt). kariyerkapisi.gov.tr/isealim web aramasıyla doğrulandı; iskur.gov.tr doğrulanmadı.
- 11 SBB beyaz ekran: TAMAM (bu oturumda doğrulandı): app/src/main/java/com/cem/jarvis/ içinde SbbWebActivity.kt yok, AndroidManifest.xml'de SbbWebActivity kaydı yok, ExternalLinks.kt SBB ilanDetay adresini ana girişe (https://kamuilan.sbb.gov.tr/) çeviriyor.
- 12 PDF'e gitmek şart değil: bilinmiyor.
- 13 Klavye: AndroidManifest.xml'de yalnız MainActivity'de windowSoftInputMode=adjustResize var; CareerActivity için tanım yok (okundu). Önceki oturum "koddan doğrulandı" demişti, telefon testi kaydı yok. Kabuksuz körlemesine manifest değişikliği yapılmadı.
- 12 (eski plan, S12): kadro bazlı uygunluk ve 20.000 sınırı AÇIK.
- S11 taranmış PDF/OCR telefon testi AÇIK (Cem uygun PDF seçince).
