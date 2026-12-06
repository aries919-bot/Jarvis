package com.cem.jarvis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerInstitutionFilterTest {

    @Test
    fun universityListing() {
        assertTrue(CareerInstitutionFilter.matchesUniversite("Malatya Turgut Özal Üniversitesi personel alımı"))
        assertFalse(CareerInstitutionFilter.matchesBelediye("Malatya Turgut Özal Üniversitesi personel alımı"))
    }

    @Test
    fun municipalityListing() {
        assertTrue(CareerInstitutionFilter.matchesBelediye("Çivril Belediye Başkanlığı zabıta memuru"))
    }

    @Test
    fun healthListing() {
        assertTrue(CareerInstitutionFilter.matchesSaglik("Sağlık Bakanlığı hastane hizmetli alımı"))
    }

    @Test
    fun ministryListing() {
        assertTrue(CareerInstitutionFilter.matchesBakanlik("İçişleri Bakanlığı destek personeli"))
    }

    @Test
    fun justiceListing() {
        assertTrue(CareerInstitutionFilter.matchesAdalet("Adalet Bakanlığı mahkeme katibi"))
    }

    @Test
    fun addressRevealsInstitutionWhenTextDoesNot() {
        val text = "Sozlesmeli personel alimi"
        assertTrue(CareerInstitutionFilter.matchesUniversite(text, "https://www.ankara.edu.tr/duyuru/1"))
        assertTrue(CareerInstitutionFilter.matchesBelediye(text, "https://civril.bel.tr/ilan"))
        assertTrue(CareerInstitutionFilter.matchesSaglik(text, "https://yhgm.saglik.gov.tr/ilan"))
        assertTrue(CareerInstitutionFilter.matchesAdalet(text, "https://www.adalet.gov.tr/ilan"))
        assertFalse(CareerInstitutionFilter.matchesUniversite(text, "https://ornek.com/edu.tr"))
    }

    @Test
    fun commonRequirementPhrasesAreNotInstitutions() {
        val text = "Güvenlik soruşturması ve sağlık raporu istenir. Sosyal güvenlik kaydı."
        assertFalse(CareerInstitutionFilter.matchesAdalet(text))
        assertFalse(CareerInstitutionFilter.matchesSaglik(text))
    }

    @Test
    fun municipalPresidencyIsNotMinistry() {
        assertFalse(CareerInstitutionFilter.matchesBakanlik("Çivril Belediye Başkanlığı zabıta memuru"))
    }
}
