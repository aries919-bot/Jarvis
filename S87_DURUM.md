# S87 durum (12 Aralık 2026)

Kod dalı: `is/pdf-sartlar` (S83, `0ec4fcd`). Açık PR'lar Cem'in merge onayını bekliyor: #108, #109, #110, #111.

- Telefon testi (S83 APK): 9 kriter hâlâ "Şart Okunamadı", Eğitim "Belirsiz"; özet bölümü dolu. S83 düzeltmesi etkisizdi.
- Neden (kodda doğrulandı): `CareerSummaryTerms.merge` özeti `Öğrenim: Ortaöğretim / Lise.` diye ekliyordu. `CareerExpandedEligibility.secondaryLevelRegex` yalnız `egitim duzeyi - ortaogretim` ve `ortaogretim duzeyinde` kalıplarını tanıyor. Eğitim UNKNOWN kalınca karar UNREADABLE oluyor. `CareerEligibility.evaluateDetailed` gövdeyi hiç görmüyor (title/snippet/url).
- Düzeltme: PR #111, dal `is/ozet-egitim-okunur` (`7a61459`), tabanı `is/devir-duzeni` (#108). merge artık `Eğitim düzeyi - X` yazıyor. 2 dosya, 1 yeni test. Değerlendirici koduna dokunulmadı.
- Derleme: #111 build sürüyordu, sonucu bu nota işlenmedi. Bakılacak: PR #111 Checks.
- Bilinen küçük risk (düzeltilmedi): özet "P94/P93/P3" listesi verince `kpssReqType` ilk eşleşen P94'ü seçiyor; profil türü P93/P3 ise yanlış tür karşılaştırılabilir.
- Bilinen sınır: özet öğrenimi "Ortaöğretim ..." ile başlamıyorsa (Ön lisans, Lisans) eğitim yine UNKNOWN kalır.

Siradaki:
1. #111 derlemesi yeşilse Cem'den "Onay: PR #108'i merge et", sonra #111, #110, #109 (her biri ayrı onay).
2. Cem telefonda yeni APK'yı dener (build sonrası test-apk ya da Actions artifact): Tarım ve Orman ve Munzur, 9 kriter.
3. Sonra Takip "Şartlar", "Başvuru yeri".

Cem'e soru: Yok.
