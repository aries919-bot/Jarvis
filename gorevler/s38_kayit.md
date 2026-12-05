# Kayıt: S38 (5 Aralık 2026)

- Kod dalı is/nitelik-yas-iptal, commit f534ac7 (ExternalLinks.kt) ve 88eafc4 (ExternalLinksTest.kt).
- Yapıldı (devir notu madde 10, kısmen): kariyerkapisi.gov.tr, kariyerkapisi.cbiko.gov.tr, isealimkariyerkapisi.cbiko.gov.tr, turkiye.gov.tr ve esube.iskur.gov.tr adresleri dış tarayıcıda açılırken "Başvuru için e-Devlet ile giriş gerekir." notu gösterilir. Giriş aşılmaz, uygulama içi tarayıcı yok. Alan adı benzeri adresler (evilturkiye.gov.tr gibi) not almaz; birim testi var.
- Adres doğrulaması (web araması, Kasım 2026 haberleri): https://kariyerkapisi.gov.tr/isealim güncel başvuru adresi olarak geçiyor; e-Devlet girişi gerekiyor. Eski adres isealimkariyerkapisi.cbiko.gov.tr eski haberlerde geçiyor. iskur.gov.tr bu oturumda ayrıca doğrulanmadı.
- YAPILMADI: "Başvur" düğmesini kaynağa göre farklı adrese yönlendirmek (düğme CareerActivity.kt içinde, 405 KB; API ile düzenlenmedi). Derlenmedi, telefonda denenmedi.
- CI'da birim testi çalışır; yeni test ExternalLinksTest ilk derlemede kontrol edilmeli.
