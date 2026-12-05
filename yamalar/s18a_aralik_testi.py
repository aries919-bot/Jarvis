import os, sys
# S18a: CareerListingParser.extractDateRange dogrulamasi. KOD DEGISMEZ (yanlis bulunmadi), yalniz regresyon testi eklenir.
# Elle izleme (now = 5 Aralik 2026): "( 5 Aralik - 22 Aralik)" -> turkishFullRangePattern eslesir,
#   parseDayMonthWithInferredYear(5, Aralik, null) -> curMonth=12 -> yil 2026 -> 05.12.2026; bitis ayni ay -> 22.12.2026.
#   "( 25 Aralik - 11 Ocak)" -> baslangic 25.12.2026; bitis ayi (1) < baslangic ayi (12) -> 2027 -> 11.01.2027.
# Test CALISTIRILMADI (Kotlin burada yok). Kullanim: python3 s18a_aralik_testi.py app/src/main/java/com/cem/jarvis/CareerMonitor.kt
p = sys.argv[1]
d = os.path.dirname(os.path.abspath(p))
test_dir = os.path.normpath(os.path.join(d, "../../../../../test/java/com/cem/jarvis"))
test_path = os.path.join(test_dir, "CareerDateRangeTest.kt")
if os.path.exists(test_path):
    sys.exit("DURDU: CareerDateRangeTest.kt zaten var.")
TEST = '''package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerDateRangeTest {
    private val now = 1_796_450_400_000L // 5 Aralik 2026 09:00 (Istanbul)

    @Test
    fun yearlessSameMonthRange() {
        val r = CareerListingParser.extractDateRange("ISTANBUL UNIVERSITESI 59 ADET SOZLESMELI PERSONEL ALACAK ( 5 Aralık - 22 Aralık)", now)
        assertEquals("05.12.2026" to "22.12.2026", r)
    }

    @Test
    fun yearlessRangeCrossingYear() {
        val r = CareerListingParser.extractDateRange("ANKARA KALKINMA AJANSI 2 SUREKLI ISCI ALACAK ( 25 Aralık - 11 Ocak)", now)
        assertEquals("25.12.2026" to "11.01.2027", r)
    }
}
'''
os.makedirs(test_dir, exist_ok=True)
open(test_path, "w", encoding="utf-8").write(TEST)
print("TAMAM: S18a yalniz test dosyasi (kod degismedi)")
