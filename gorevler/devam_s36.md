# Devam notu (6 Aralık 2026, S39 sonrası)

Kod: is/nitelik-yas-iptal (S29-S39 push edildi; son: 689d5d2). main ile birleştirme yok. Ayrıntı: s36_kayit.md, s37_kayit.md, s38_kayit.md, s39_kayit.md, derleme_bulgusu.md, devir6_tarama.md.

## YENİ İSTEKLER (6 Aralık): gorevler/yeni_istekler_6_aralik.md
ÖS-1 özel sektör/şirket takibi, ÖS-2 tuşların doğru çalışması, ÖS-3 "Sana uygun ilanlar", ÖS-4 İŞKUR ve kamu alt siteleri, ÖS-5 başvuru yönlendirmesi.
- ÖS-5: fonksiyon + test YAZILDI (S39, CareerApplyRoute.kt), düğmeye BAĞLANMADI (s39_kayit.md'de adımlar).
- ÖS-1..4: yalnız not. Kural çatışması: CareerEmployerResearcher.readPage tarayıcı taklidi User-Agent gönderiyor (AGENTS.md yasak).

## Durum
- S29-S36: APK derlendi (47563669479) ve Cem telefonda denedi, beğendi.
- S37 (CV PDF başlık), S38 (e-Devlet notu + test), S39 (CareerApplyRoute + test): push edildi, DERLENMEDİ, telefonda denenmedi. O oturumda yalnız GitHub API vardı.

## Sıradaki iş
1. Tek derleme: gh workflow run "Android APK" --repo aries919-bot/Jarvis --ref is/nitelik-yas-iptal ; yeni ExternalLinksTest ve CareerApplyRouteTest geçti mi bak (testler ve lint continue-on-error: log okunmalı).
2. Telefonda: uzun CV PDF'inde başlık sayfa sonunda tek kalmıyor mu; Kariyer Kapısı/e-Devlet bağlantısında not çıkıyor mu.
3. Sıra önerisi: yeni_istekler_6_aralik.md sonundaki liste; ÖS-5'i düğmeye bağla. Diğer açık işler (kabuklu oturum): yarım CV.pdf (geçici dosya + yeniden adlandırma); kadro bazında uygunluk ve 20.000 karakter sınırı; ExtendedCandidateProfile varsayılanları; docs/KAYNAKLAR.md; taranmış PDF/OCR testi.
