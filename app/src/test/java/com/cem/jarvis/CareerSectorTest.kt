package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerSectorTest {
    private fun of(title: String, url: String, category: String = "Sınıflandırılamadı", group: String = "Diğer / doğrulanmalı") =
        CareerSector.of(title, "", url, category, group)

    @Test fun groupDecidesFirst() {
        assertEquals(CareerSector.KAMU, of("Personel alımı", "https://x.com/1", group = "KPSS ile kamu alımı"))
        assertEquals(
            CareerSector.KAMU,
            of("İşçi alımı", "https://x.com/2", group = "KİT / kamu şirketi alımı · usul doğrulanmalı")
        )
        assertEquals(CareerSector.OZEL, of("Teknisyen", "https://x.com/3", group = "Savunma sanayii / şirket alımı"))
        assertEquals(CareerSector.OZEL, of("Operatör", "https://x.com/4", group = "Özel sektör"))
    }

    @Test fun municipalCompanyIsPublic() {
        assertEquals(CareerSector.KAMU, of("Malatya Büyükşehir Belediyesi MOTAŞ A.Ş. şoför alımı", "https://x.com/1"))
    }

    @Test fun companyIsPrivate() {
        assertEquals(CareerSector.OZEL, of("Örnek Gıda A.Ş. bakım teknisyeni", "https://x.com/1"))
        assertEquals(CareerSector.OZEL, of("Tekstil fabrikasına eleman", "https://www.iskur.gov.tr/1"))
    }

    @Test fun newsSiteAloneIsNotPrivate() {
        assertEquals(CareerSector.BELIRSIZ, of("Personel alacak", "https://www.memurlar.net/haber/1", "Özel Sektör"))
        assertEquals(CareerSector.KAMU, of("Sağlık Bakanlığı personel alacak", "https://www.memurlar.net/haber/2", "Özel Sektör"))
    }

    @Test fun unknownStaysUnknown() {
        assertEquals(CareerSector.BELIRSIZ, of("Eleman aranıyor", "https://www.iskur.gov.tr/1", "Kurum"))
        assertEquals(CareerSector.BELIRSIZ, of("Eleman aranıyor", "https://ornek.com/1"))
    }

    @Test fun officialHostIsPublic() {
        assertEquals(CareerSector.KAMU, of("Duyuru", "https://ornek.gov.tr/1"))
    }
}
