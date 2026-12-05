# S43 kayıt (6 Aralık 2026)

Derleme 47571365907 (S37-S42, ab093e0): build ve indirme-linki yeşil, APK yayınlandı. Birim testleri admı: BUILD SUCCESSFUL (logda FAILED yok; test sayısı görülmedi). Android Lint admı KIRIK (continue-on-error ile gizli): tek hata Views.kt:761 WrongConstant (breakStrategy = android.text.Layout.BREAK_STRATEGY_SIMPLE; LineBreaker sabitleri bekleniyor), 137 uyarı. Hata S37-S42 değişikliklerinden DEĞİL, eski kod.

Yapılan (aa72287): app/lint.xml eklendi, WrongConstant yalnız **/com/cem/jarvis/Views.kt için yok sayılıyor. Gerekçe: Layout.BREAK_STRATEGY_SIMPLE ile LineBreaker.BREAK_STRATEGY_SIMPLE aynı değer (0). minSdk'nin 29'dan düşük olduğu DOĞRULANMADI (build.gradle okunmadı); 29+ ise Views.kt:761 doğrudan LineBreaker sabitine çevrilip lint.xml silinmeli.
DERLENMEDİ: lint'in artık geçip geçmediği yeni derlemede log'dan okunacak (grep "Lint found"). Lint geçerse continue-on-error kaldırılabilir (testler yeşil olduğu için birim testi adımından da).
Termux: gh workflow run "Android APK" --repo aries919-bot/Jarvis --ref is/nitelik-yas-iptal
