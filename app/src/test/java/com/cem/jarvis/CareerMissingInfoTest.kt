package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerMissingInfoTest {
    private val none = CareerSgkDays.Saved(null, null, false)

    @Test
    fun hepsiEksik() = assertEquals(
        listOf(CareerMissingInfo.Key.BIRTH, CareerMissingInfo.Key.KPSS, CareerMissingInfo.Key.SGK),
        CareerMissingInfo.missing(null, false, none)
    )

    @Test
    fun tamsaBos() = assertEquals(
        emptyList<CareerMissingInfo.Key>(),
        CareerMissingInfo.missing(1998, true, CareerSgkDays.Saved(0, null, true))
    )

    @Test
    fun kismenEksik() = assertEquals(
        listOf(CareerMissingInfo.Key.KPSS),
        CareerMissingInfo.missing(1998, false, CareerSgkDays.Saved(300, null, false))
    )

    @Test
    fun imzaDegisinceKartYenidenCikar() = assertEquals(
        "BIRTH,SGK",
        CareerMissingInfo.signature(listOf(CareerMissingInfo.Key.BIRTH, CareerMissingInfo.Key.SGK))
    )
}
