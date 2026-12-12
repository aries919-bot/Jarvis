# S102 durum (12 Aralık 2026)

Kod dalı: varsayılan `is/nitelik-yas-iptal`.

Birleşen: PR #118 (a5ec54b), derleme yeşil (birim test, lint, APK), Cem merge'i devretti (21:09).
- Kök neden: Munzur kadro satırları "MÜ-1- MÜHENDİS (...) (1 Kişi)" biçiminde; `CareerKadroParser.codeLine` koddan sonra tire gelmesini reddediyordu -> kadro bulunamadı, KADROLAR kartı boş. (19:24 ekran görüntülerinde kart görünmüyordu, bununla uyumlu; telefonda doğrulanmadı.)
- Kod kalıbı artık "MÜ-1- ..." ve OCR'da tiresi düşmüş "MÜ5- ..." (-> MÜ-5) biçimlerini tanır. "MÜ-1-2" aralığı reddedilir.
- Kişi sayısı "Kiş/Kis" yazımları okunur; unvandan boş parantez temizlenir.
- Numaralı büyük harfli bölüm başlığında kadro metni biter (belge sonu son kadroya karışmaz; 9 kriter de etkilenir).
- KADROLAR kartında kadro başına "Şartlar:" maddeleri (`conditionLines`).
- +1 test (`CareerKadroParserTest`).

Telefonda denenecek (Cem): Actions > android > `is/nitelik-yas-iptal` elle çalıştır, `test-apk` kur, Munzur'da KADROLAR kartı: kadro sayısı, her kadrodaki Şartlar, son kadroda başvuru şekli metni olmamalı. PDF Oku ile metin okunmuş olmalı (kayıtlı belge metni gerekir).

Bilinen sınır: OCR farklı geçişlerde kodu bozabilir ("MÜE-" gibi, rakamsız); o kadro bir önceki kadroya katılır. "Genel ve özel başvuru şartları" kartındaki düz liste değişmedi; kadro şartları artık KADROLAR kartında.

Açık: ilan sınıflandırma kartı (tür, düzey, kurum grubu); eski PR'lar #106, #107, #31; jarvis-cloud #18 (Cem GitHub'da elle birleştirecek).

Sıradaki: Cem'in KADROLAR ekran görüntüsüne göre ince ayar; ilan sınıflandırma kartı.
