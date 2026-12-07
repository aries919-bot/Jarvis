# S78 durum (7 Aralık 2026)

- S77 sonucu (run 47730663497 APK'sı): liste hazırlama 34590 ms -> 6456 ms (dash 31071 -> 2564, filt 1702 -> 1761). Kök neden `collectRichListings` içindeki n*n `areDuplicates` taramasıydı; `CareerDuplicateIndex` ile çözüldü.
- Sayılar eskisiyle aynı göründü: Son Günler 24, Kaydedilenler 8. "7 Aralık 22 hareket" Toast'ın altında kaldığı için doğrulanmadı.
- S78 (`c8a59fa`): geçici ölçüm kodu kaldırıldı (6 satır silindi: `dbgStages`, `tCalcStart`, Toast, `tS0/1/2`). Derlenmedi.
- Kalan süre ~6.5 sn: dash 2.6 + filt 1.8 + kart hazırlama ~2.1. İstenirse sıradaki iyileştirme: S-01 kalıcı kart önbelleği (soğuk açılışta `preparedCardMemo` boş) ve `matchesTargetMode` çift çalışması.
- Sıradaki: derle, T-10 (açılış süresi saniye cinsinden) ve "7 Aralık altında 22 hareket" kontrolü; sonra S-18, S-01, tema kontrolü, toplu APK.
