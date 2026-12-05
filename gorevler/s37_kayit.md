# Kayıt: S37 (5 Aralık 2026)

- Kod dalı is/nitelik-yas-iptal, commit 00ad42f.
- Yapıldı: CareerCvPdf.kt, bölüm başlığı sayfa sonunda yalnız kalmasın diye başlık için en az 60 pt yer şartı eklendi (S36 ertelenen bulgusu). Derlenmedi, telefonda denenmedi.
- Bu oturumda yalnız GitHub API vardı: kabuk ağsız, Actions tetiklenemez, derleme/test yok. CareerActivity.kt 405 KB olduğu için API ile düzenlenmedi.
- Bilerek DOKUNULMADI: CareerExpandedEligibility.kt MAX_SCAN_CHARS = 20_000. Yalnız sayıyı büyütmek çok kadrolu belgede başka kadronun şartlarını (yaş, cinsiyet, ikamet) karıştırıp yanlış "Engel Şart Var" üretebilir. Doğrusu kadro bazlı bölme (S12 eski plan); CI ve test olan oturumda yapılmalı.
- Kalan küçük bulgular: PDF yazımı hata verirse yarım CV.pdf kalabilir (çağıran kod CareerActivity.kt içinde; önce geçici dosyaya yazıp yeniden adlandırmak gerekir). pinFooter sonrası kısa ayrıntı %82 sınırını aşabilir.
