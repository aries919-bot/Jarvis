package com.cem.jarvis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalLinksTest {

    @Test
    fun loginHostsNeedEDevletNote() {
        listOf(
            "kariyerkapisi.gov.tr",
            "www.kariyerkapisi.gov.tr",
            "isealimkariyerkapisi.cbiko.gov.tr",
            "www.turkiye.gov.tr",
            "esube.iskur.gov.tr"
        ).forEach { assertTrue("Giriş notu beklenir: $it", ExternalLinks.needsEDevletLogin(it)) }
    }

    @Test
    fun openHostsGetNoNoteAndLookalikesAreRejected() {
        listOf(
            null,
            "",
            "kamuilan.sbb.gov.tr",
            "iskur.gov.tr",
            "ilan.gov.tr",
            "evilturkiye.gov.tr",
            "turkiye.gov.tr.example.com"
        ).forEach { assertFalse("Not beklenmez: $it", ExternalLinks.needsEDevletLogin(it)) }
    }
}
