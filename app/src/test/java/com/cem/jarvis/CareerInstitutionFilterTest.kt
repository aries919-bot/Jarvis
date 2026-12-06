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
}
