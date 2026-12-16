package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerExpectedHiresTest {
    @Test
    fun sureDoluncaKalkar() {
        val until = CareerExpectedHires.all.first().showUntilMs
        assertEquals(1, CareerExpectedHires.active(until - 1).size)
        assertTrue(CareerExpectedHires.active(until).isEmpty())
    }

    @Test
    fun kartlarHttpsBaglantiliVeIlanDegilUyarisiVar() {
        CareerExpectedHires.all.forEach {
            assertTrue(it.newsUrl.startsWith("https://"))
            assertTrue(it.officialUrl.startsWith("https://"))
            assertTrue(it.note.contains("ilan değildir"))
        }
    }

    @Test
    fun resmiIlanCikincaKartKalkar() {
        val now = CareerExpectedHires.all.first().showUntilMs - 1
        assertEquals(1, CareerExpectedHires.active(now, listOf("Ankara Üniversitesi personel alımı")).size)
        assertTrue(CareerExpectedHires.active(now, listOf("SAĞLIK BAKANLIĞI 38.000 PERSONEL ALACAK")).isEmpty())
    }

    @Test
    fun publishedGivesMatchingOfficialTitle() {
        val now = 1_700_000_000_000L
        assertEquals(0, CareerExpectedHires.published(now, listOf("Ankara Valiliği alım ilanı")).size)
        val r = CareerExpectedHires.published(now, listOf("T.C. Sağlık Bakanlığı personel alım ilanı"))
        assertEquals(1, r.size)
        assertEquals("T.C. Sağlık Bakanlığı personel alım ilanı", r[0].second)
    }

    private fun news(title: String, at: Long) = NewsItem(title, "https://haber.example/x", "Test", at)

    @Test
    fun haberdenBeklenenAlimCikar() {
        val now = 1_800_000_000_000L
        val r = CareerExpectedHires.fromNews(
            listOf(
                news("Tarım ve Orman Bakanlığı 5 bin işçi alımı yapacak", now - 86_400_000L),
                news("Adalet Bakanlığı 2 bin personel alacak", now - 2 * 86_400_000L),
                news("Sağlık Bakanlığı 38 bin personel alımı başvuruları başladı", now - 86_400_000L),
                news("Bakanlık personel alacak mı?", now - 86_400_000L),
                news("Eski haber: Maliye 100 personel alacak", now - 40L * 86_400_000L)
            ),
            now
        )
        assertEquals(2, r.size)
        assertTrue(r.all { it.note.contains("ilan değildir") && it.newsUrl.startsWith("https://") })
    }

    @Test
    fun haberKartiResmiIlanCikincaKalkar() {
        val now = 1_900_000_000_000L
        val extra = CareerExpectedHires.fromNews(listOf(news("Adalet Bakanlığı 2 bin personel alacak", now - 86_400_000L)), now)
        assertEquals(1, CareerExpectedHires.active(now, emptyList(), extra).size)
        assertTrue(CareerExpectedHires.active(now, listOf("Adalet Bakanlığı sürekli işçi alım ilanı"), extra).isEmpty())
    }
}

