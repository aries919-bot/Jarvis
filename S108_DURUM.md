# S108: Telefon testi (APK 670d590, Munzur) + düzeltme dalı

Düzelenler (telefonda doğrulandı):
- Görev yeri: ilan özetinde Tunceli.
- MÜ-1/MÜ-7 Eğitim "Karşılanmıyor", Engel Şart Var. KPSS türleri doğru.
- Tüm kadroda örgün öğrencilik uyarısı çıkıyor.

Dal `is/gorev-yeri-9kriter` (PR bekliyor, derleme görülmedi):
- 9 kriter kartı Görev yeri: üniversite rektörlüğü ilini kullanır (Ankara -> Tunceli).
- 9 kriter Eğitim satırına örgün öğrencilik uyarısı; kadro kartında tekrar yazılmaz.
- Test: CareerGorevYeriTest.kt.

DÜZELTME: Özet KPSS satırındaki "✓" profil uygunluğu DEĞİL. Kural motoru ile AI aynı taban puanı okudu demek (CareerAiDocumentCheck.mergeKpss). Hata değil, ama yanıltıcı; ayrı iş: işareti "okuma teyitli" gibi anlaşılır yazmak.

Kalan:
1. "Genel ve özel başvuru şartları" kartı düz liste.
2. Kadro şart maddeleri ~160 karakterde kesiliyor.
3. MÜ-2/5/6 sertifika şartı kadro kartında işaretlenmiyor.
4. "AI kontenjanı farklı okudu: 1." satırı (toplam 10 doğru).
5. S104 sınıflandırma ekrana bağlanmadı.
