# S110: PR #122 birleşti (ac9834e)

Derleme yeşil (build success, 2 kez). Testler geçti. Telefonda denenmedi.
- Kadro şart maddeleri artık kelime ortasında kesilmiyor (CareerKadroParser.clipItem, sınır 170 -> 400, sığmazsa "…").
- Test: CareerKadroClipTest.kt (3 test).

Telefonda bak: Munzur KADROLAR kartında MÜ-1 şart maddeleri tam görünüyor mu, uzun madde "…" ile mi bitiyor.

Kalan (S109'dan):
1. "Genel ve özel başvuru şartları" kartı düz liste. Kod depoda bu yazımlarla aranınca bulunamadı; CareerFeatureSheets.kt içinde olabilir. Büyük dosya, Claude Code'da yapılmalı.
2. MÜ-2/5/6 sertifika şartı (ehliyet, kepçe, ateşçi, aşçılık belgesi) kadro kartında işaretlenmiyor.
3. "AI kontenjanı farklı okudu: 1." satırı gereksiz.
4. Özet KPSS "✓" anlamı (kural+AI aynı okudu) yanıltıcı.
5. S104 ilan sınıflandırma (is/ilan-siniflandirma) ekrana bağlanmadı.
