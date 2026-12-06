package com.cem.jarvis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerCancelNoticeTest {
    @Test
    fun detectsCancelInTitle() {
        assertTrue(CareerCancelNotice.isCancelled("14 Kadro Alim Ilani IPTAL EDILMISTIR"))
        assertTrue(CareerCancelNotice.isCancelled("Personel ilanı İPTAL edilmiştir"))
    }

    @Test
    fun ignoresNormalTitles() {
        assertFalse(CareerCancelNotice.isCancelled("Sözleşmeli personel alım ilanı"))
        assertFalse(CareerCancelNotice.isCancelled(null))
        assertFalse(CareerCancelNotice.isCancelled(""))
    }
}
