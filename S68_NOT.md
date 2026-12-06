# S68 notu: S-20 / S-21 kod incelemesi (6 Aralık 2026, kod değişmedi)

Dosya: `CareerActivity.kt`, `computePreparedListingsSnapshotBg` (satır ~1666) ve `requestListingsSnapshotRefresh` (~1895). Kod incelendi, değişiklik yapılmadı.

- Her çip/sekme değişiminde bu fonksiyon baştan çalışıyor (imza filtreleri içeriyor). Pano kısmı `dashboardSignature` ile önbellekli; asıl iş ilan başına süzme.
- Şüpheli maliyet 1: "KPSS şartsız / düşük" seçiliyken her ilan için `CareerLocalStore.getListingBodyText` (yerel veri tabanı okuması) çağrılıyor. S60 sonrası belge sayısı arttıkça yavaşlar.
- Şüpheli maliyet 2: her görünür ilan için kart anahtarında `CareerListingDetailStore.get(...).hashCode()` ve `bodyTextRevision` hesaplanıyor.
- Şüpheli maliyet 3: `matchesTargetMode` aynı ilanlar için iki kez çalışıyor (pano süzgeci ve liste süzgeci).
- Öneri (henüz yapılmadı): kesin ölçüm için APK sonrası T-10 süresi; sonra belge okumasını ilan başına bir kez önbelleğe alma ve hedef modu sonucunu tek geçişte paylaşma.
- Bu düzeltmeler `CareerActivity.kt` içinde. API ile dosya yeniden yazımı pahalı; Termux'ta `sed` ya da Claude Code ile yapılmalı.
