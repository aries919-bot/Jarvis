# S76 durum (7 Aralık 2026)

- S75 ölçümü (run 47726848201 APK'sı): liste hazırlama 33641 ms ve 36122 ms. Açılış yavaşlığının neredeyse tamamı `computePreparedListingsSnapshotBg` (CareerActivity.kt ~1712), ağ taraması değil. S73 önbelleği bellekte olduğu için soğuk açılışta etkisiz.
- S76 (`4ae7108`): GEÇİCİ ölçüm, hesap aşamalarını da Toast'a ekler: `dash` (pano hesabı, `collectRichListings` + süzgeç), `filt` (sınıflandırma ve süzgeçler). Toplamdan ikisi çıkarsa kalan süre kart hazırlama (`prepareCardItemBg`, `preparedCardMemo` yalnız bellekte).
- Şüpheliler: kart hazırlama (önbellek soğukta boş), `matchesTargetMode` iki kez çalışması, KPSS seçiliyken ilan başına veri tabanı okuması.
- Sıradaki: derle, uygulamayı kapatıp aç, Toast'taki `ms | dash=… filt=…` değerlerini yaz. En büyük payı alan aşamaya göre düzeltme. İş bitince ölçüm kodu (`tCalcStart`, `tS0/1/2`, `dbgStages`, Toast) geri alınacak.
