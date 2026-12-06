# S71 durum (6 Aralık 2026)

- S71 (`2200b52`, dal `is/nitelik-yas-iptal`): ilan kartındaki SGK notu artık yalnız başlık ve özete değil, yerel veri tabanındaki PDF/belge metnine de bakıyor (S-11 adım 3). Tek satır, `CareerActivity.kt` ~4741 (`CareerSgkNote.text`, `CareerLocalStore.getListingBodyText`).
- Derlenmedi. Run 47666245750 (S70, dişli geri geldi) bu commit'ten önceki sürümü derliyor.
- Dikkat: kart başına yerel veri tabanı okuması eklendi. Liste yavaşlarsa S-20 ile birlikte önbelleğe alınacak (T-10 süresi ölçülecek).
- Telefon: T-20 = belge okunmuş bir ilanda SGK notu çıkıyor mu (şart yalnız PDF içinde yazıyorsa).
- Kalan: S-18 kart düzeni, S-20 hızlandırma, S-01 kalıcı önbellek (üçü de CareerActivity.kt, Termux sed), en sonda tema kontrolü ve toplu APK.
