# S94 durum (12 Aralık 2026)

Eski açık PR incelemesi (diff okundu, hiçbiri merge edilmedi, hiçbiri kapatılmadı):
- #106: medya doğrulama (+127/-1, 1 dosya). Build yeşil. Telefonda denenmedi.
- #107: #106'nın tüm değişikliğini içeriyor (+185/-18, aynı dosya) + Bing ve Google HTML sonuçlarını WebView ile kazıma. #106'yı kapsar; merge edilirse #106 gereksiz. Google/Bing HTML yapısı kırılgan, engellenebilir. Telefonda denenmedi.
- #17: tam uygulama QA workflow'u; `kariyer-modulu` dalını tetikliyor, o dal yok, yani çalışmaz. Büyük dosya seti. Eski, mevcut düzenle uyumsuz.
- #31: haber arama (diff ~300 KB). Çok büyük, parçalara bölünmeden incelenemez.
- #4: #106 ve #107'nin aldığı parçaların kaynağı; bölünmüş olduğu için büyük olasılıkla gereksiz.

Oneri (Cem karar verecek): #4 ve #17 kapatılsın; #106 ve #107'den biri telefonda denendikten sonra alınsın (#107 seçilirse #106 kapatılır); #31 parçalara bölünür.

Cem'e soru: #4 ve #17'yi kapatayım mı?
