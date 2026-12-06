# S65 kaydı (6 Aralık 2026)

- S-11 SGK günü, adım 2. Kural: `e30ffaf` (`CareerSgkNote.kt` + test). Karta bağlama: `e073dd4` (`CareerActivity.kt`, 3 satır, `showHitPrepared` içinde). Dal: `is/nitelik-yas-iptal`. Derlenmedi.
- Kartta, ilan başlığı/özetinde "X gün sigortalı/prim/hizmet" şartı varsa tek satır not çıkar: yeterli, N gün eksik ya da "günün girilmedi". Şart yoksa satır yok.
- Sınır: yalnız başlık ve özete bakıyor; okunmuş PDF metni henüz kullanılmıyor (adım 3).
- Telefon: T-16 (SGK günü girişi), T-17 (kartta SGK notu: "720 gün sigortalı" geçen ilanda satır görünmeli).
