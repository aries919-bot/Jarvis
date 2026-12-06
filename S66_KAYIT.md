# S66 kaydı (6 Aralık 2026)

- S-15 "Tamamlaman iyi olur" kartı. Kod: `ed82601` (`CareerMissingInfo.kt` + test), ana ekrana bağlama: `0efe8f4` (`CareerActivity.kt`, 1 satır, `addToolsGrid(slot)` altında). Dal: `is/nitelik-yas-iptal`. Derlenmedi.
- Kart; doğum yılı, KPSS puanı ve SGK günü eksikse listeler. Her satırda "Ekle ›" ilgili ekranı açar. "Kapat" kartı gizler; eksik listesi değişirse kart yeniden çıkar. Eksik yoksa kart yok.
- Yapılmadı: pil optimizasyonu önerisi (referansta var). Bunun için cihaz ayarı kontrolü gerekir; ayrı iş.
- Sınır: SGK ekranı kaydedilince kart kendini anında yenilemez, ana ekran bir sonraki çizimde günceller.
- Telefon: T-18. Ana ekranda Araçlar'ın altında kart görünmeli; Ekle düğmeleri doğru ekranı açmalı; Kapat sonrası kart kaybolmalı.
