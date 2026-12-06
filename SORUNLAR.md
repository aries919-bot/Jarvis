# Aries Sorun Listesi

Bu dosya `sorunlar` dalında. `durum` dalı bu dosyadan etkilenmez.
Kural: çözülen madde `[x]` olur ve "Çözüm" kısmına commit yazılır. Silinmez, üstü çizilmez; böylece geçmiş görünür kalır.
Telefon testi sonucu "Telefon" satırına yazılır.

## Açık

- [ ] **S-01 İlan yükleme çok yavaş.** (kısmen düzeltildi, telefonda ölçülmeli)
  - Kanıt: DEVIR_NOTU_6 K5. Liste her açılışta yeniden hesaplanıyordu; panoda hesaplama iki kez yapılıyordu.
  - Çözüm 1: `acd2730` (S56), derleme 47591349632. Panoda hesaplama tek geçişe indi (yaklaşık yarı iş).
  - Açık: uygulama yeniden açılınca önbellek sıfırlanıyor; ilk açılış hâlâ yavaş olabilir. Yinelenen ilan karşılaştırması hâlâ ikinci dereceden. Kalıcı önbellek ayrı iş.
  - Kabul: ilk açılış süresi telefonda ölçülür (öncesi/sonrası saniye).

- [ ] **S-02 Ana ekranda "Araçlar" bölümü ilanlara göre görünür olsun.** Cem'in ifadesi kesin değil, netleştirilecek.
  - Referans: diğer uygulamada alt menü "İlanlar · Bana Uygun · KPSS · Sertifika · Profil" şeklinde. Bizde de benzer bir alt menü düşünülebilir.
  - 6 Aralık ekran görüntüsüyle netleşti: ana ekranda "Araçlar" ızgarası (Hangi belge işe yarar?, Sonuçlarım, İlindeki kurslar, CV oluştur, Tüm araçlar).
  - Kod: `0ef6405` (S63): Başvurularım, CV oluştur, Uygunluk profilim, Halk Eğitim kursları. Veri isteyen araçlar eklenmedi. Derlenmedi. Telefon: T-15.

- [ ] **S-03 Son gün ilanları öne çıksın.** (6 Aralık, kod incelendi)
  - Düzeltme: ilk yazdığım kanıt yanlıştı. "Son 3 gün · 1 ilan" ve "Uygun / Tek eksik" ekranları REFERANS uygulamaya ait, bizim değil.
  - Bizde: ana ekrandaki "Son Günler" kartı 7 günlük sayıyı gösterir; tıklanınca açılan sayfa (`showSonGunlerSheet`) 3 gün, yarın ve bugün sayaçlarını ve tüm ilanları listeler. Uygunluk filtresi yok, dolayısıyla "1 ilan" sorunu bizde görünmüyor.
  - Kalan iş: telefonda "Son Günler" kartının sayısı ile açılan listenin uyumunu doğrula. Sayılar tutmuyorsa madde yeniden açılacak.
  - Kabul: kart sayısı ile listedeki ilan sayısı aynı kuralla hesaplanıyor.

- [ ] **S-04 İlan kartında kurum amblemi.** Referans: İŞKUR ve diğer uygulamalarda kurum logosu var.
  - Öneri: kurumun resmî sitesinden logo çekme yerine, şimdilik kurum adının baş harfleri. Telif ve izin riski var.
  - Kod: `b3b5cad` (S62), henüz derlenmedi. Telefon: T-14.

- [x] **S-05 KPSS şartsız / düşük KPSS filtresi.** Kod yazıldı, kendi testleri geçti. Telefonda T-05 ile denenecek.
  - Çözüm: `c577360` (S52), derleme 47585674826. Yeni `CareerKpssFilter`; kural: "KPSS şartı aranmaz" veya taban puan ≤ 60. Filtre "öğrenim" satırına "KPSS şartsız / düşük" olarak eklendi.

- [x] **S-06 İŞKUR & Sürekli İşçi kategorisi.** Kod yazıldı, testleri geçti. Telefonda T-06 ile denenecek.
  - Çözüm: `877d2be` (S53), derleme 47586610578. Yeni `CareerWorkerFilter`: metinde "İŞKUR" veya sürekli/geçici/sözleşmeli işçi ifadesi. Öğrenim satırına "İŞKUR & işçi" olarak eklendi.
  - Sınır: "İŞKUR" yalnız ilan metninde geçiyorsa yakalanır; kaynak adına bakılmıyor.

- [x] **S-07 Kurum kategorileri.** Kod yazıldı, testleri geçti. Telefonda T-07 ile denenecek.
  - Çözüm: `3c7b9a8` (S54), derleme 47587630647. Yeni `CareerInstitutionFilter`; öğrenim satırına Bakanlık, Üniversite, Belediye, Adalet & güvenlik, Sağlık eklendi.
  - Sınır: kategori yalnız ilan metnindeki kurum adına bakıyor. Kurum adı metinde geçmiyorsa ilan hiçbir kategoriye girmez.
  - Not: öğrenim satırı artık 12 seçenek. Yer yetersiz kalırsa ayrı bir "Kurum" satırı yapılmalı.

- [x] **S-08 Tarih başlıkları yanıltıcı.** Kod yazıldı, testleri geçti. Telefonda T-08 ile denenecek.
  - Çözüm: `16cea35` (S55), derleme 47590400554. Yayın tarihi yoksa başlık artık "Dün" veya "Bugün" demiyor; ilk görülme gününü "· ilk görüldü" ekiyle gösteriyor. Hiç tarih yoksa "Tarih yok".
  - Sınır: gerçek yayın tarihi okunamayan ilanların çoğu hâlâ ilk görüldüğü gün altında listelenir; yalnız etiket değişti.

- [ ] **S-09 Kaynak kapsamı dar.** Katalogda ~100 kaynak var, ama düzenli okunan sadece birkaçı.
  - Kanıt: S50, S51. İŞKUR açık iş ilanları çekilmiyor.

- [ ] **S-10 Kariyer Kapısı ilanları çekilmiyor.** Giriş gerektiği için kapalı. Yalnız yönlendirme var.

- [ ] **S-11 SGK günü ile ilan eşleştirme.** Referans uygulama "Toplam SGK günün (staj dahil)" soruyor, bu gün sayısına göre uygun ilanları gösteriyor. Ayrıca e-Devlet'te "SGK Tescil ve Hizmet Dökümü"nden gün sayısını nasıl bulacağını adım adım anlatıyor.
  - Risk: SGK günü kişisel veri. AGENTS.md'ye göre kişisel veri kodda, logda, yapay zekâ isteminde veya buluta gitmemeli. Yalnız cihazda saklanmalı.
  - Öneri: ilan metninde "X gün sigortalı çalışma" şartı varsa karşılaştır; sonuç yalnız cihazda kalsın.
  - Referans akışı: neden gerekli kartı; staj notu (deneyim sayılmasına ilanı veren kurum karar verir); e-Devlet'te 4 adım ve "e-Devlet'i aç"; toplam gün, staj günü (isteğe bağlı), "hiç çalışmadım" kutusu; Kaydet.

- [ ] **S-12 "Puanın yaklaştı" ekranı.** Kapanmış ilanlarda son giren kişinin puanını gösterir ve "Belgen olsaydı bu kadroya puanın yetiyordu" der.
  - Referans: 63 ilan, Gençlik ve Spor Bakanlığı örneği "son giren 58,3".
  - Gereken: geçmiş ilan ve son giren puanı verisi. Bizde bu veri yok; kaynağı bulunmalı. Veri yoksa bu özellik yapılamaz.
  - Referans ayrıntısı: son giren puanı, "belgen olsaydı puanın yetiyordu", o günkü şartlar (öğrenim, bölüm, puan türü, yaş, eksik belge), "Geçmiş ilanı gör", tekrar alım garantisi olmadığı notu.

- [ ] **S-13 "Hangi belge işe yarar?" ekranı.** Belge türüne göre kaç geçmiş ilana başvurulabileceğini gösterir: Kurs belgesi (4), Güvenlik kartı (11), Ehliyet (11), Ustalık (2), Puanın yaklaştı (63).
  - Öneri: ilan metnindeki belge şartlarını sayıp, profilde olmayan belgeyi öne çıkarmak. Bu bir öneri listesi; sayılar ancak elimizde geçmiş ilan verisi varsa doğru olur.
  - Referans alt listeler: Kurs belgesi (belge adı ve ilan sayısı, "kursu ilinde açık"); Güvenlik kartı (silahsız, silahlı); Ehliyet (D, C, E, genel); Ustalık (belge adı). Her birinde belgenin nereden alınacağı yazar.

- [ ] **S-14 İlindeki kurslar (Halk Eğitim).** Referans: kurs adı, başlangıç-bitiş, kontenjan, ücretsiz rozeti ve "Kurumun başvuru sayfasını aç" düğmesi. Kaynak: MEB e-Yaygın (e-yaygin.meb.gov.tr).
  - Kanıt: e-Yaygın sayfasında il/ilçe seçen bir form var; boş arama sonucu döndü. Otomatik çekim için robots.txt ve form yapısı kontrol edilmeli.
  - Öneri: önce yalnız "kursu aç" bağlantısı; çekim sonra.
  - Referans kurs ayrıntısı: il/ilçe, merkez, tür, yaş, öğrenim, başlangıç, bitiş, ders günleri, kontenjan/kayıtlı/boş, süre, diğer şartlar, son güncelleme, ücretsiz rozeti, "Kurumun başvuru sayfasını aç"; "Açık kurslar / Takip ettiklerim" ve bildirim ayarı.

- [ ] **S-15 Eksik bilgi kartı.** Ana sayfada "Tamamlaman iyi olur (2)" kartı: SGK günü eklemek, pil optimizasyonunu kapatmak gibi öneriler. Kapat / Ekle düğmeleriyle.

- [ ] **S-16 Merkezi atama geri sayımı.** Referans: "Tercihlere 11 gün kaldı", "Tercihler: 17–24 Aralık (beklenen tarih, kesin değil)" ve "Hazırlığın 1/5 tamam" çubuğu.
  - Risk: AGENTS.md'ye göre tarih tahmin edilmez. Tarih ancak resmî kaynaktan doğrulanırsa gösterilir.

- [ ] **S-17 Takip edilen kurum/kurs listesi.** Referans: "Takip ettiklerim" sekmesi ve "Kurs bildirimlerini aç" düğmesi. Bizde kurum takibi (Takip sekmesi) var ama kurs takibi yok.

- [ ] **S-18 İlan kartı bilgi düzeni.** Referans kart sırası: başlık, kurum, kadro sayısı, şehir, son gün, KPSS taban puanı, tek satırda özet. Bizdeki kart düzenini bu sıraya göre karşılaştır.

- [ ] **S-19 "Şansım" sıralama tahmini.** Referans: KPSS puanına göre "22.513. · 29.077 aday içinde" gösterir, önünde/arkasında kaç kişi olduğunu çizer, "Diğer gruplarda yerin" (ehliyet, cinsiyet) ve "Bu puanla geçmişte nereye girildi?" bölümleri var.
  - Risk: KPSS puanı kişisel veri. AGENTS.md'ye göre kodda, logda, yapay zekâ isteminde veya buluta gitmemeli; yalnız cihazda hesaplanmalı.
  - Gereken: sıralama için aday puanları verisi yok. Bu veri olmadan sayı üretmeyiz.
  - Zorunlu uyarı: "Yalnız uygulamadaki adaylar arasında; ÖSYM sırası değildir." notu aynen gösterilmeli.


## Telefonda denenecek (kod tamam, test bekliyor)

- [ ] **T-01 e-Devlet / İŞKUR "Başvur" düğmesi.** S49, derleme 47577465090. SGK ilanında kariyerkapisi.gov.tr açmalı.
- [ ] **T-02 "Başvuru açıldı" aşaması.** S48, derleme 47576984222. Başlangıç tarihi gelecekse yanlış aşama gösterilmemeli. Referans: "Başvuru 7 Aralık'ta açılıyor" ilanı.
- [ ] **T-03 TPAO ve TTK taraması.** S51, derleme 47582046586. Kaynak Kontrol Paneli'nde ilan sayısı.
- [ ] **T-05 KPSS şartsız / düşük filtresi.** S52, derleme 47585674826. Öğrenim satırındaki "KPSS şartsız / düşük" seçilince ilan sayısı ve listelenen ilanların taban puanı kontrol edilecek.
- [ ] **T-06 İŞKUR & işçi filtresi.** S53, derleme 47586610578. Öğrenim satırında "İŞKUR & işçi" seçilince işçi ilanları gelmeli, memur ilanları gelmemeli.
- [ ] **T-07 Kurum kategorileri.** S54, derleme 47587630647. Öğrenim satırı kaydırılınca beş yeni seçenek görünmeli; her biri kendi kurumunun ilanlarını göstermeli.
- [ ] **T-08 Tarih başlığı.** S55, derleme 47590400554. Yayın tarihi yazmayan bir ilanda başlık "… · ilk görüldü" olmalı, "Dün" yazmamalı.
- [ ] **T-09 Yavaşlık ölçümü.** S56, derleme 47591349632. Kariyer ekranını kapatıp aç, kaç saniyede liste geldiğini not et. Önceki süreyle karşılaştıralım.
- [ ] **T-04 CV PDF bölüm başlığı.** S37. Uzun CV'de başlık sayfa sonunda tek kalmamalı.

- [ ] **T-10 Çip değişiminde bekleme.** S58, derleme 47594521745. Liste geldikten sonra çip değiştir, saniyeyi not et. Hedef modu değişince ve PDF okuduktan sonra kartın güncellendiğine bak.

- [ ] **T-11 Filtreler.** S59, derleme 47595303995. Öğrenim satırında her seçeneği dene; sayı ve yanlış ilan not edilsin. Boş listede sebep ve "Tüm öğrenime dön" görünmeli.

- [ ] **T-12 Arka planda belge okuma.** S60, derleme 47595985800. Kariyer listesini aç, 2-3 dakika bekle, "KPSS şartsız / düşük" ve "Lisans" seç. Donma, aşırı ısınma ya da listenin kendiliğinden zıplaması var mı bak.

- [ ] **T-13 İlanı aç ve başvuru yönlendirmesi.** S61, APK henüz yok. Her kartta düğme görünmeli; e-Devlet, İŞKUR ve MEBAKBİS ilanlarında doğru yer açılmalı; PDF okuma ekranında da düğme olmalı.

- [ ] **T-14 S62.** APK henüz yok. Kartta baş harfler; "Doğrulanamadı" altında sebep ve "Profili düzenle"; kaynak uyarısında "Kaynak Kontrol Paneli" düğmesi.

- [ ] **T-15 Araçlar bölümü.** S63, APK henüz yok. İlan ekranında dört düğme de doğru yeri açmalı.

## Çözüldü

(henüz yok)

## Telefon testi 6 Aralık 2026 (Cem, APK acd2730 sonrası)

- [ ] **S-20 Her filtre değişikliğinde ~25 sn bekleme.** İlk girişte liste ~25 sn sonra geliyor. Sonra sekme ya da çip değişince liste yine bekletiyor, oysa ilanlar değişmiyor.
  - Neden (tahmin, kod okunmalı): filtre değişince panonun hesaplama imzası değişiyor ve tüm liste yeniden hesaplanıyor.
  - Çözüm önerisi: çip ve sekme yalnız bellekteki listeyi süzsün; ağ ya da yeniden hesaplama yapmasın. İlk açılış yavaşlığı S-01'de.
  - Kabul: çip değişimi 1 sn altında.
  - Kısmi çözüm: `a12a370` (S57, kart bellek önbelleği; derlemesi kırıktı) + `b4be981` (S58 düzeltmesi), derleme 47594521745 yeşil. Süre telefonda ölçülmedi (T-10).

- [ ] **S-21 Çoğu çip boş ya da yanlış sonuç veriyor.** "KPSS şartsız / düşük" seçildiğinde "Bu filtrede kayıt yok". Hedef modu "Memur adayı (KPSS)" iken süzgeç çakışıyor olabilir (KPSS şartsız ilanlar bu modda elenmiş olabilir); doğrulanmalı.
  - "İŞKUR & işçi" ise 5 kayıt verdi, çalışıyor. Ekran: 4:20.
  - Kabul: her çip, kendi tanımına uyan ilanları gösteriyor ya da boş olduğunu doğru sebebiyle söylüyor.
  - 6 Aralık Cem: yalnız KPSS değil, filtrelerin hepsi böyle.
  - Kısmi çözüm: `4d657cb` (S59), derleme 47595303995 yeşil. Okunmamış PDF'teki bilgi hâlâ filtrelere girmiyor. Telefon: T-11.
  - Ek: `7b17d18` (S60) resmî belgeler arka planda okunup filtrelere veriliyor, derleme 47595985800 yeşil. Telefon: T-12.

- [ ] **S-22 Bazı düğmeler çalışmıyor.** Cem'in ifadesi: "çoğu seçenek böyle". Hangi düğmelerin çalışmadığı netleştirilmeli (ekran görüntüsü ya da liste).

- [ ] **S-23 İlan kartında "İlanı aç" düğmesi tutarlı değil.** Yalnız bazı kartlarda var (Türkiye İş Kurumu kartında var, Ankara Kalkınma Ajansı kartında görünmüyor).
  - İstek: her ilanda "İlanı aç" düğmesi olsun.
  - Ayrıca başvuru yönlendirmesi (S-24) bu düğmeye bağlanacak.
  - Kod: `6adb75c` (S61), henüz derlenmedi. Telefon: T-13.

- [ ] **S-24 Başvuru / PDF yönlendirmesi.** Cem: "PDF okuyucu nereden başvurulacaksa öğrenip oraya yönlendirsin."
  - Mevcut: S49 ile "e-Devlet ile başvur / İŞKUR'a git / İlanı aç" kuralı İlan Ayrıntısı'nda var. Kart üzerinde ve PDF okuyucu ekranında henüz yok.
  - Kabul: PDF okuyucu ve kart, başvuru adresini ilan metninden bulup aynı yere gitsin.
  - Kod: `6adb75c` (S61), henüz derlenmedi. Telefon: T-13.

- [ ] **S-25 "Uygunluk: Doğrulanamadı" her kartta.** Profil eksik olduğu için (doğum yılı, KPSS bilgisi vb.) hepsi aynı. Profil eksikliği kartta açıkça söylenmeli ya da profil kısayolu olmalı.
  - Kod: `b3b5cad` (S62), henüz derlenmedi. Telefon: T-14.

- [ ] **S-26 "Son güncelleme" ve kaynak uyarısı.** Ekranda "Bazı arama servislerinde geçici sorun: bazı arama servisleri yanıt vermedi" uyarısı çıkıyor. Kaynak hatası ayrıntısı Kaynak Kontrol Paneli'ne bağlanmalı.
  - Kod: `b3b5cad` (S62), henüz derlenmedi. Telefon: T-14.

## Telefonda doğrulanan (kullanıcı görüntüsü)
- T-06 "İŞKUR & işçi": çalışıyor (5 kayıt, işçi ilanları geldi).
- T-07 kurum kategorileri (üniversite, sağlık, bakanlık, belediye, adalet): görünüyor. İçerik testi ayrıca gerekli.
- T-08 tarih başlığı: "BUGÜN · İLK GÖRÜLDÜ" görünüyor. Çalışıyor.
- T-05 "KPSS şartsız / düşük": 0 kayıt (bkz. S-21).
- T-09 yavaşlık: ~25 sn (bkz. S-20).
