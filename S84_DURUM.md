# S84 durum (12 Aralık 2026)

Kod dalı: `is/pdf-sartlar` (S83, `0ec4fcd`). Varsayılan dal `is/nitelik-yas-iptal` 6 commit geride, `main` 25 Kasım'da kalmış.

- Yapıldı (düzen; uygulama kodu değişmedi):
  - Jarvis dalı `is/devir-duzeni` (`3a5cd0d`, tabanı `is/pdf-sartlar`): `is.sh durum` / `not` / `baslat` dal kilidi / `bitir` merge yerine PR bağlantısı; AGENTS.md ve DURUM.md sadeleşti; `android.yml` artık `is/**`, `fix/**`, `feat/**` dallarını derler. `is/pdf-sartlar` eski elle listede olmadığı için S82/S83 push'ları derlenmemişti.
  - jarvis-cloud dalı `is/devir-duzeni`: AGENTS.md (main = canlı deploy uyarısı), `validate.yml` tüm dallarda ve tüm `src/*.js` için çalışır.
- PR'lar henüz AÇILMADI: GitHub aracının PR yazma izni yok (403). Dallar push edildi, Cem açacak.
- `is.sh not` / `durum` geçici yerel repoda denendi; gerçek repoda ilk kullanım bu not.

Siradaki:
1. Jarvis PR'ı `is/devir-duzeni` → `is/pdf-sartlar`; sonra `is/pdf-sartlar` → `is/nitelik-yas-iptal` (bu PR'da S83 kodu Actions'ta ilk kez derlenir). jarvis-cloud PR'ı `is/devir-duzeni` → `main`. Merge yalnız Cem: "Onay: PR #N'yi merge et".
2. S83: derle, Tarım ve Orman ve Munzur ilanında 9 kriteri telefonda kontrol et; sonra ölçüm kodu silme, Takip "Şartlar", "Başvuru yeri".

Cem'e soru: PR'ları açar mısın, yoksa GitHub token'ına "Pull requests: write" izni mi verelim?
