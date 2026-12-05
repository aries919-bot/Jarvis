# Kayıt: S21-S22 (5 Aralık 2026)

Kod dalı: is/nitelik-yas-iptal, HEAD 5323953. Derleme yapılmadı (telefon APK dolu); Cem isteyince tek derleme.

- S21 098892d: "Sayfa N / M" yazısı dikey ortalı (CareerActivity.kt +1). Derlenmedi, denenmedi.
- S22 5323953: "Kadro Sayısı" satırı boşken ("--") kartın sağ üstündeki rozet değerine düşer (CareerActivity.kt, 2 yer; yama kendi güvenlik kontrolünden geçti). Derlenmedi, denenmedi. Rozetteki 18 ile başlıktaki 9'un uyuşup uyuşmadığı koddan çıkarılamadı (veri sorusu).
- Kontroller: klavye düzeltmesi S2 (a7e7df9) koddan doğrulandı; *.kt içinde fullScroll/FOCUS_DOWN kalmadı.
- Sohbette çift kullanıcı mesajı: kodda sebep bulunamadı (handle() balonu tek yerde ekliyor, sendComposer kutuyu önce boşaltıyor). Tekrar ederse yazarak mı sesle mi olduğu not edilsin.

Sıradaki işler (devir notu DEVIR_NOTU_6): madde 8 CV formu, madde 9-10 Kaynak Kontrolü ekranı ve girişli sitelere yönlendirme, sabit alt çubuk; açılış geçici ölçüm toast'ını kaldırma; derleme logundaki "exit code 1" satırına bakma; dün/önceki gün liste başlıklarını telefonda doğrulama.
Çalışma yöntemi: GitHub bağlantısı yalnız tam dosya okur/yazar; büyük dosyalar (CareerActivity.kt 393 KB) için yama yamalar/ altına .py olarak yazılır, Termux'ta tek komutla uygulanıp push edilir.
