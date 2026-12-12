# S91 durum (12 Aralık 2026)

- Jarvis AGENTS.md / is.sh dal referansları kontrol edildi: eski `is/pdf-sartlar` referansı yok, `is.sh` tabanı `is/nitelik-yas-iptal`. Değişiklik gerekmedi.
- jarvis-cloud #18: dosyalar yalnız AGENTS.md (yeni) ve validate.yml (önce tek dosya, şimdi tüm src/*.js ve is/**, fix/**, feat/** dalları). deploy.yml'e dokunmuyor. Merge denemesi otomatik izin denetimi tarafından REDDEDİLDİ (main = canlı deploy). Cem'in o PR için kendi merge adımı gerekiyor; başka yolla denenmedi.
- Eski açık PR'lar #4, #17, #31, #106, #107: dokunulmadı. #106 ve #107 #4'ten bölünmüş parçalar. Özellik PR'ları olduğu için tek tek inceleme ve build gerekir; toplu merge yapılmadı.

Siradaki:
1. Cem: jarvis-cloud #18'i GitHub'dan kendisi birleştirir (ya da yeniden onay verip auto mod izni açar).
2. Yeni APK: Actions > android > Run workflow > `is/nitelik-yas-iptal`; test-apk ile Munzur ilanında 9 kriter.
3. Eski PR'lar: #106, #107, #4 önce değerlendirilecek (medya doğrulama), sonra #17, #31.
4. Takip "Şartlar", "Başvuru yeri".

Cem'e soru: jarvis-cloud #18'i sen mi birleştirirsin?
