package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CareerCoursesTest {
    private val formHtml = """
        <form>
          <input type="hidden" name="__VIEWSTATE" value="abc" />
          <select name="il"><option value="0">-- Seçiniz --</option><option value="6">ANKARA</option><option value="44">MALATYA</option></select>
          <select name="ilce"><option value="0">-- Seçiniz --</option></select>
          <input type="text" name="kurs" />
          <input type="submit" name="btn" value="Kursları Listele" />
        </form>
    """

    private val tableHtml = """
        <table>
          <tr><th>Kurs No</th><th>Kurs Adı</th><th>İl</th><th>İlçe</th><th>Kontenjan</th></tr>
          <tr><td></td><td><input /></td><td></td><td></td><td></td></tr>
          <tr><td>123</td><td>Bilgisayar Kullanımı</td><td>MALATYA</td><td>YEŞİLYURT</td><td>20</td></tr>
        </table>
    """

    @Test
    fun formKeepsHiddenFieldsAndFindsProvinces() {
        val form = CareerCourses.parseForm(formHtml)!!
        assertEquals("il", form.provinceField)
        assertEquals(listOf("ANKARA", "MALATYA"), form.provinces.keys.toList())
        assertEquals("abc", form.fields["__VIEWSTATE"])
        assertEquals("Kursları Listele", form.fields["btn"])
        assertEquals("MALATYA", CareerCourses.findProvince(form.provinces.keys, "Malatya"))
    }

    @Test
    fun linkButtonPostsBack() {
        val html = formHtml.replace(
            """<input type="submit" name="btn" value="Kursları Listele" />""",
            """<a href="javascript:__doPostBack('lnk','')">Kursları Listele</a>"""
        )
        assertEquals("lnk", CareerCourses.parseForm(html)!!.fields["__EVENTTARGET"])
    }

    @Test
    fun coursesAreReadByHeaderName() {
        val courses = CareerCourses.parseCourses(tableHtml)!!
        assertEquals(1, courses.size)
        assertEquals("Bilgisayar Kullanımı", courses[0].name)
        assertEquals("YEŞİLYURT", courses[0].district)
        assertEquals("20", courses[0].quota)
        assertNull(CareerCourses.parseCourses("<p>yok</p>"))
    }

    @Test
    fun firstListHasNoNewCourses() {
        val courses = CareerCourses.parseCourses(tableHtml)!!
        assertEquals(emptyList<HalkCourse>(), CareerCourses.newOnes(null, courses))
        assertEquals(courses, CareerCourses.newOnes(emptySet(), courses))
    }
}
