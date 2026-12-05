# S44 kayıt (6 Aralık 2026)

Derleme 47572381542 (S37-S43, aa72287): build ve indirme-linki yeşil. Birim testleri BUILD SUCCESSFUL, Android Lint BUILD SUCCESSFUL ("Lint found" yok, WrongConstant gitti), APK derlendi ve yayınlandı. Eski "exit code 1" ek açıklaması bu koşuda yok. Test sayısı görülmedi.
DENENDİ ama olmadı: android.yml'den continue-on-error kaldırmak -> 403 "Resource not accessible by personal access token" (API token'ında workflow yetkisi yok). Elle yapılacak (Termux/web): .github/workflows/android.yml içinde "Birim testleri" ve "Android Lint kontrolu" adımlarından "continue-on-error: true" satırlarını sil. Not: kaldırılınca test/lint kırılırsa APK da yayınlanmaz (indirme-linki build'e bağlı).
Lint.xml (app/lint.xml) yerinde; minSdk hala doğrulanmadı.
