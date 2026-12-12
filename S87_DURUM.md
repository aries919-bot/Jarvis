# S87 durum (12 Aralık 2026)

Kod dalı: `is/pdf-sartlar` (S83, `0ec4fcd`). Açık PR'lar Cem'in merge onayını bekliyor: #108, #109, #110, #111. Hiçbiri merge edilmedi.

- Telefon testi (S83 APK): 9 kriter hâlâ "Şart Okunamadı", Eğitim "Belirsiz"; özet bölümü dolu. S83 düzeltmesi etkisizdi.
- Neden (kodda doğrulandı): `CareerSummaryTerms.merge` özeti `Öğrenim: Ortaöğretim / Lise.` diye ekliyordu. `CareerExpandedEligibility.secondaryLevelRegex` yalnız `egitim duzeyi - ortaogretim` ve `ortaogretim duzeyinde` kalıplarını tanıyor. Eğitim UNKNOWN kalınca karar UNREADABLE oluyor. `CareerEligibility.evaluateDetailed` gövdeyi hiç görmüyor (title/snippet/url).
- Düzeltme: PR #111, dal `is/ozet-egitim-okunur` (`7a61459`), tabanı `is/devir-duzeni` (#108). merge artık `Eğitim düzeyi - X` yazıyor. 2 dosya, 1 yeni test. Değerlendirici koduna dokunulmadı.
- Derleme kanıtı (Actions): #111 build BAŞARILI (iki çalışma: runs 48911616471 ve 48912006483; birim test + lint + APK). #110 için derleme yok (taban `is/pdf-sartlar` eski workflow), #108 birleşince tetiklenecek.
- Bilinen küçük risk (düzeltilmedi): özet "P94/P93/P3" listesi verince `kpssReqType` ilk eşleşen P94'ü seçiyor; profil türü P93/P3 ise yanlış tür karşılaştırılabilir.
- Bilinen sınır: özet öğrenimi "Ortaöğretim ..." ile başlamıyorsa (Ön lisans, Lisans) eğitim yine UNKNOWN kalır.

Siradaki:
1. Cem: "Onay: PR #108'i merge et". Sonra #111 (ayrı onay), #110, #109.
2. #108 birleşince #110 için derleme tetikle, sonucu PR'a yaz.
3. Cem telefonda yeni APK'yı dener: Tarım ve Orman ve Munzur, 9 kriter. APK için #111 build artifact'ı ya da birleşme sonrası `test-apk`.
4. Sonra Takip "Şartlar", "Başvuru yeri".

Cem'e soru: Yok.
