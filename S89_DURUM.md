# S89 durum (12 Aralık 2026)

Telefon testi (Tarım ve Orman 128 personel, Çanakkale, yeni APK):
- DÜZELDİ: 9 kriter artık "Kısmen Uygun %89". "Şart Okunamadı" yok. Eğitim "Doğrulanmalı" (belgede ortaoğretim düzeyi geçiyor, bölüm/dal teyidi). #111 işe yaradı.
- KPSS tutarsız: durum "Karşılanıyor" ama açıklama "puan türü ve taban puanı resmî ilandan teyit edin". Neden: belgede "KPSSP94" bitişik yazılı (normál: `\bp\s*94\b` eşleşmez), tur özetteki "P94/P93/P3" listesinden geliyor, taban puan okunmuyor; profilde puan olduğu için MET. Zararlı değil ama yanıltıcı; ayrı küçük PR işi.
- İkamet "Doğrulanmalı" (Çanakkale görev yeri, ikamet zorunluluğu görülmedi): beklenen.
- Munzur ilanı bu testte denenmedi.

Siradaki:
1. Cem: "Onay: PR #110'u merge et", sonra #109 (derlemesi yenilenmeli).
2. KPSS tutarsızlığı: `kpssTypeTokenRegex`/`kpssReqType` "kpssp94" biçimini okusun, MET yalnız taban puan okununca; küçük PR + test.
3. Munzur ilanında 9 kriter denenecek.
4. Sonra Takip "Şartlar", "Başvuru yeri".

Cem'e soru: Yok.
