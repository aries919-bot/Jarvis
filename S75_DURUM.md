# S75 durum (7 Aralık 2026)

- T-10 ölçüldü: S73 APK'sında ilan listesi açılışı 38-42 saniye. Önbellek (S73) yetmedi.
- Kod bulgusu (`CareerActivity.kt`, 428 KB): açılışta `restoreCachedListingsAsync` (~2020) kayıtlı ilanları yükleyip `computePreparedListingsSnapshotBg` ile hazırlıyor; bitene kadar iskelet görünüyor. `isInitialCacheLoading` bu sürede true. Sıcak önbellek (`warmOk`) süreç yeni açılınca yok, başlıklar yalnız `!warmOk && loaded.isNotEmpty()` dalında hemen çıkması gerekirken ekranda iskelet görüldü.
- S75 (`b41275f`, rebase sonrası; önceki yerel `47d21ea`): GEÇİCİ ölçüm. Liste hazırlama süresini ms olarak Toast ile gösterir (`tCalcStart`, ~2097 ve ~2120). İş bitince geri alınacak.
- Dala yabancı iş girdi: haber doğrulama PR #103 ve #104 (8 dosya, haber tarafı) bu dala birleşmişti, bir sonraki derlemeye onlar da girer.
- Sıradaki: derle, uygulamayı tamamen kapatıp aç, Toast'taki ms değerini yaz. Değer büyükse suçlu hesap, küçükse ağ/tarama.
