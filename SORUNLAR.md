# Aries Sorun Listesi

Bu dosya `sorunlar` dalında. `durum` dalı bu dosyadan etkilenmez.
Kural: çözülen madde `[x]` olur ve "Çözüm" kısmına commit yazılır. Silinmez, üstü çizilmez; böylece geçmiş görünür kalır.
Telefon testi sonucu "Telefon" satırına yazılır.

## Açık

- [ ] **S-01 İlan yükleme çok yavaş.** Ekran her açılışta tüm ilanları yeniden hesaplıyor (önbellek yok).
  - Kanıt: DEVIR_NOTU_6 K5, `CareerDashboardComponents.collectRichListings`.
  - Öneri: sonuç önbelleği, açılışta son listeyi hemen göster, hesabı arka planda yap.
  - Kabul: ikinci açılışta liste 1 sn altında görünür.

- [ ] **S-02 Ana ekranda "Araçlar" bölümü ilanlara göre görünür olsun.** Cem'in ifadesi kesin değil, netleştirilecek.

- [ ] **S-03 Son gün ilanları öne çıksın.** Ana ekranda "Son 3 gün" kartı var ama tıklayınca sadece 1 ilan görünüyor. Son gün ilanları ayrı ve belirgin bir bölüm olmalı.

- [ ] **S-04 İlan kartında kurum amblemi.** Referans: İŞKUR uygulamasında kurum logosu görünüyor.
  - Öneri: kurumun resmî sitesinden logo çekme yerine, şimdilik kurum adının baş harfleri. Telif ve izin riski var.

- [ ] **S-05 KPSS şartsız / düşük KPSS filtresi yok.** İŞKUR uygulamasında "KPSS Şartsız / Düşük KPSS" kategorisi var (19 ilan).
  - Kanıt: Cem'in ekran görüntüsü. Uygulamada KPSS şartsız modu bulunamadı (DEVIR_NOTU_6 K7).
  - Öneri: ilan metninde "KPSS şartı aranmaz" veya taban puan (50/55/60) bilgisine göre kategori.

- [ ] **S-06 İŞKUR & Sürekli İşçi kategorisi yok.** İŞKUR uygulamasında ayrı kategori var (7 ilan).

- [ ] **S-07 Kurum kategorileri yok.** İŞKUR uygulamasında: Bakanlıklar & Merkezî Atama, Üniversite Personel Alımı, Belediyeler, Adalet & Güvenlik, Sağlık & Hastaneler.

- [ ] **S-08 Tarih başlıkları yanıltıcı.** "Dün · 2 ilan" gibi başlıklar yayın tarihi yerine ilk görülme tarihine göre.
  - Kanıt: S45 bulgu. Öneri: "İlk görüldü" etiketi.

- [ ] **S-09 Kaynak kapsamı dar.** Katalogda ~100 kaynak var, ancak düzenli okunan 3-5 kaynak.
  - Kanıt: S50, S51. İŞKUR açık iş ilanları çekilmiyor (esube girişi/yapısı).

- [ ] **S-10 Kariyer Kapısı ilanları çekilmiyor.** Giriş gerektiği için kapalı. Yalnız yönlendirme var.

## Telefonda denenecek (kod tamam, test bekliyor)

- [ ] **T-01 e-Devlet / İŞKUR "Başvur" düğmesi.** S49, derleme 47577465090. SGK ilanında kariyerkapisi.gov.tr açmalı.
- [ ] **T-02 "Başvuru açıldı" aşaması.** S48, derleme 47576984222. Başlangıç tarihi gelecekse yanlış aşama gösterilmemeli.
- [ ] **T-03 TPAO ve TTK taraması.** S51, derleme 47582046586. Kaynak Kontrol Paneli'nde ilan sayısı.
- [ ] **T-04 CV PDF bölüm başlığı.** S37. Uzun CV'de başlık sayfa sonunda tek kalmamalı.

## Çözüldü

(henüz yok)
