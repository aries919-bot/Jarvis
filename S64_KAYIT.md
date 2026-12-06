# S64 kaydı (6 Aralık 2026)

- S-11 SGK günü, adım 1. Kod: `f020462` (yeni `CareerSgkDays.kt` + test), `b490021` ("Detaylı Aday Profili" ekranına "SGK günümü gir" düğmesi). Dal: `is/nitelik-yas-iptal`. Derlenmedi.
- Ne var: toplam gün, staj günü, "hiç çalışmadım", e-Devlet'i aç. Veri yalnız cihazda (SharedPreferences), buluta/loga/yapay zekâya gitmez.
- Kural hazır: ilan metnindeki "X gün sigortalı/prim/hizmet" şartı okunur, yeter/yetmez/bilinmiyor döner. Henüz ilan kartına bağlanmadı (adım 2).
- Sınır: büyük harfli "SİGORTALI" yazımı yakalanmaz.
- Telefon: T-16. Giriş: İlan ekranı > Araçlar > Uygunluk profilim > "SGK günümü gir".
- SORUNLAR.md'ye işlenmedi (dosya büyük, API ile tam yeniden yazım pahalı). Termux'ta S-11 satırına "adım 1: S64" notu eklenecek.
