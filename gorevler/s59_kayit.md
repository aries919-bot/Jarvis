# S59 kaydi (6 Aralik 2026)
- Dal is/nitelik-yas-iptal, commit 4d657cb. CI 47595303995 YESIL (birim testleri, lint, APK).
- Cem: "sadece o degil hepsi oyle" (filtreler).
- Koddan gorulen nedenler: ogrenim satiri filtreleri baslik, ozet, ogrenim ve KPSS alanina bakiyordu; kurum adi ve adres alan adi kullanilmiyordu; bazi kaynaklarda ozet genel bir cumle. "guvenlik sorusturmasi", "saglik raporu" kurum sayiliyor, "Belediye Baskanligi" Bakanlik'a giriyordu. Bos liste mesaji hedef modunu sucluyordu.
- Duzeltme: kurum adi + .edu.tr/.bel.tr ve ilgili gov.tr alan adlari; sart ifadeleri elenir; KPSS filtresi okunmus belge metnine de bakar; bos listede dogru sebep ve "Tum ogrenime don".
- Yeni 3 test; CareerInstitutionFilterTest yerelde 8/8 (normalizeTurkish taklidiyle), CI yesil.
- Sinir: telefon verisiyle yeniden uretilmedi (T-11). Bilgisi yalniz okunmamis PDF'te olan ilanlar hala cikmaz.
- Siradaki (oneri): resmi belge/ayrinti metnini arka planda sirayla okuyup filtrelere vermek.
