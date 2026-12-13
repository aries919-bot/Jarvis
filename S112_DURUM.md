# S112: PR #124-#128 birleşti, S111 listesi bitti

Kod dalı: is/nitelik-yas-iptal (son birleşme 33901fa)

- #124 (81c607d): "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz.
- #125 (4e4c4f6): "Genel ve özel başvuru şartları" kartı Öğrenim / KPSS-Puan / Belge / Diğer başlıklarıyla gruplu. CareerCondGroups.kt + 2 test. Yanlış başlığa düşen madde olursa CareerCondGroups.category düzeltilir.
- #126 (ea46007): özet KPSS "✓" yerine "(AI de aynı okudu)".
- #127 (72d1e24): S104 ilan sınıflandırma özette "Sınıf" satırı (tür · düzey · kurum grubu).
- #128 (33901fa): "1lisans" gibi bitişik yazılan Lisans artık tanınır, önlisans Lisans sayılmaz (2 test).
Hepsinde derleme 2 kez yeşil. Denetçi (is.sh bitir) çalıştırılmadı, anahtar yok.

Telefon denemesi (Cem, 13 Aralık 03:45, APK 72d1e24, Munzur ilanı): şartlar kartı gruplu, Sınıf satırı, KPSS "(AI de aynı okudu)", çok kadrolu ilanda kontenjan uyarısı yok, MÜ-2/5/6 belge uyarısı çıktı, MÜ-3/4 temizlik kadrolarında uyarı yok. Hepsi doğru. "Sınıf"ta Lisans eksikti, #128 ile düzeltildi (yeni APK'da doğrulanmadı).

## Sıradaki (Cem'in 13 Aralık 03:53 notları, GitHub issue olarak açık)
1. #133 İş & Kariyer düzeni: ÖNCE plan (hangi çip/sekme kalacak), Cem'le karar, sonra uygula. Diğerlerinin çerçevesi bu.
2. #131 Karşılaştırma: özel şartlar satırı (Munzur: örgün öğrenci olmama + puan). Ayrıca başlık durum çubuğuyla üst üste biniyor (küçük hata, ayrı PR).
3. #130 Takipteki ilanın şartları/ayrıntıları tekrar açılmıyor.
4. #129 İlan kartında başvuru yeri/bağlantısı net olsun; özel sektör ayrı yerde.
5. #130'dan sonra #130 değil: #130 = haber kaynaklı alım (Sağlık Bakanlığı KPSS'siz) numarası şudur: #130 haber, #131 karşılaştırma, #132 takip. (Yukarıdaki sıra için aşağıdaki doğru eşleşmeye bak.)

Doğru issue eşleşmesi: #129 başvuru yeri/özel sektör, #130 haber kaynaklı alımlar (Sağlık Bakanlığı KPSS'siz), #131 takipteki ilan ayrıntısı, #132 karşılaştırma özel şartlar + başlık üst üste binmesi, #133 İş & Kariyer düzen planı.
Önerilen sıra: #133 plan -> #132 -> #131 -> #129 -> #130 (en büyük, kaynak planı gerekir).

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.

Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
Not: CareerActivity.kt büyük; depo klonlanıp sed/grep ile yalnız ilgili aralık okunuyor.
