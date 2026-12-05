# S41 kayıt (6 Aralık 2026)

Kod: is/nitelik-yas-iptal, commitler 2a1ab55 (RobotsTxt.kt + RobotsTxtTest.kt) ve 48d0d1c (CareerEmployerResearcher.kt).
Yapılan: RobotsTxt.isAllowed(body, path, agent) (en uzun eşleşme kazanır, eşitlikte Allow, * ve $ desteği, ajan "ariesjarvis" özel grup önce, yoksa *). CareerEmployerResearcher.readPage öncesi robotsAllows(uri): robots.txt 2xx ise kurala bakılır, 4xx/ağ hatası izinli, 5xx yasak (RFC 9309). Yasaksa sayfa okunmaz, "okunamadı" sınır metni robots.txt'yi de anar. UA sabiti USER_AGENT.
DERLENMEDİ, telefonda denenmedi. Net.openSafeHttpsConnection/readLimitedBytes imzaları mevcut kullanımdan alındı (Net kaynak dosyası okunmadı); derleme hatası çıkarsa önce burada ara.
Kalan ÖS-1: kurum listesi + düz GET ile "ilan var/yok/takip edilemiyor" (Katalog CareerMonitor.kt'de, okunmadı).
