# Kayıt: derleme bulgusu (5 Aralık 2026)

- .github/workflows/android.yml (is/nitelik-yas-iptal): "Birim testleri" ve "Android Lint kontrolu" adımlarında continue-on-error: true var. Test veya lint kırılsa bile koşu yeşil görünür; derleme logundaki "exit code 1" satırı büyük olasılıkla bu. Hangisinin kırdığı bu oturumda görülemedi (Actions logu okunamıyor).
- Tetikleyiciler: workflow_dispatch; pull_request yalnız kariyer-modulu tabanlı; push yalnız listedeki dallar (is/nitelik-yas-iptal yok). Bu dala push derleme başlatmaz.
- Derleme sonucunu kabuksuz görmek için taslak PR (taban kariyer-modulu, birleştirme yok) denendi: create_pull_request aracı onay formu açtı, Cem göndermedi, PR açılmadı. Başka dallara (main dahil) push yapılmadı.
- Sonraki oturum: kabuk varsa gh run view <id> --log | grep -E "FAILED|tests completed|What went wrong" ile kırık testi/lint'i bul; düzelince continue-on-error kaldırılmalı.
