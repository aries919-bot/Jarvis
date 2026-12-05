# S40 kayıt (6 Aralık 2026)

Kod: is/nitelik-yas-iptal, commit e01d7be.
Yapılan: CareerEmployerResearcher.kt readPage içindeki Chrome taklidi User-Agent kaldırıldı, yerine "AriesJarvis/1.0 (Android; kisisel ilan takibi)" (AGENTS.md: tarayıcı taklidi yok). Başka satır değişmedi (dosya boyutu 17549 -> 17511 bayt, fark yalnız UA metni).
DERLENMEDİ, telefonda denenmedi.
Yapılmayan: robots.txt kontrolü (Net.openSafeHttpsConnection içeriği okunmadı; ÖS-1 taramasından önce eklenmeli). Bazı siteler bu UA'yı engelleyebilir; "takip edilemiyor" olarak gösterilmeli.
Sıradaki: Net.kt/robots.txt kontrolü, ÖS-5 düğme bağlama (kabuklu oturum), derleme.
