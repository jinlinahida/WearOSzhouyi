package com.boompala.engine.astrology

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WesternAstrologyEngineTest {

    @Test
    fun `calculates sun sign and element correctly for known dates`() {
        // May 15, 1990 is Taurus (金牛座, Earth)
        val reading1 = WesternAstrologyEngine.calculate(
            birthDate = LocalDate.of(1990, 5, 15),
            birthHour = 14,
        )
        assertEquals(ZodiacSign.TAURUS, reading1.sun.sign)
        assertEquals(ZodiacElement.EARTH, reading1.sun.sign.element)
        assertEquals(CelestialBody.SUN, reading1.sun.body)

        // July 28, 1995 is Leo (狮子座, Fire)
        val reading2 = WesternAstrologyEngine.calculate(
            birthDate = LocalDate.of(1995, 7, 28),
            birthHour = 10,
        )
        assertEquals(ZodiacSign.LEO, reading2.sun.sign)
        assertEquals(ZodiacElement.FIRE, reading2.sun.sign.element)

        // October 28, 2000 is Scorpio (天蝎座, Water)
        val reading3 = WesternAstrologyEngine.calculate(
            birthDate = LocalDate.of(2000, 10, 28),
            birthHour = 18,
        )
        assertEquals(ZodiacSign.SCORPIO, reading3.sun.sign)
        assertEquals(ZodiacElement.WATER, reading3.sun.sign.element)

        // February 5, 1992 is Aquarius (水瓶座, Air)
        val reading4 = WesternAstrologyEngine.calculate(
            birthDate = LocalDate.of(1992, 2, 5),
            birthHour = 8,
        )
        assertEquals(ZodiacSign.AQUARIUS, reading4.sun.sign)
        assertEquals(ZodiacElement.AIR, reading4.sun.sign.element)
    }

    @Test
    fun `evaluates four elements balance and big three summary`() {
        val reading = WesternAstrologyEngine.calculate(
            birthDate = LocalDate.of(1990, 5, 15),
            birthHour = 14,
        )

        val balance = reading.elementBalance
        assertEquals(8, balance.totalCount)
        assertEquals(8, balance.fireCount + balance.earthCount + balance.airCount + balance.waterCount)
        assertTrue(balance.balanceSummaryZh.isNotBlank())

        assertNotNull(reading.ascendant)
        assertTrue(reading.bigThreeSummary.contains("日"))
        assertTrue(reading.bigThreeSummary.contains("月"))
        assertTrue(reading.bigThreeSummary.contains("升"))
        assertTrue(reading.planets.size >= 8)
    }

    @Test
    fun `supports unknown hour leaving ascendant null`() {
        val reading = WesternAstrologyEngine.calculate(
            birthDate = LocalDate.of(1990, 5, 15),
            birthHour = null,
        )
        assertEquals(ZodiacSign.TAURUS, reading.sun.sign)
        assertNull(reading.ascendant)
        assertEquals(7, reading.elementBalance.totalCount)
        assertTrue(!reading.bigThreeSummary.contains("升"))
    }

    @Test
    fun `Mercury geocentric longitude matches Schlyters 1990 worked example`() {
        // https://stjarnhimlen.se/comp/tutorial.html section 14:
        // atan2(0.543182, 0.513227) in degrees at 1990-04-19 00:00 UTC.
        val chart = WesternAstrologyEngine.calculate(LocalDate.of(1990, 4, 19), 0, timeZoneOffsetHours = 0.0)
        val mercury = chart.planets.single { it.body == CelestialBody.MERCURY }
        val expected = Math.toDegrees(kotlin.math.atan2(0.543182, 0.513227))
        assertEquals(expected, mercury.sign.ordinal * 30.0 + mercury.degreeInSign, 0.25)
    }

    @Test
    fun `sun advances by one day across month and year boundaries`() {
        val monthEnds = listOf("2024-01-31", "2024-02-29", "2023-02-28", "2024-12-31")
        monthEnds.map(LocalDate::parse).forEach { date ->
            fun longitude(day: LocalDate): Double {
                val sun = WesternAstrologyEngine.calculate(day, 12, timeZoneOffsetHours = 0.0).sun
                return sun.sign.ordinal * 30.0 + sun.degreeInSign
            }
            val advance = (longitude(date.plusDays(1)) - longitude(date) + 360) % 360
            assertTrue("$date advance: $advance", advance in 0.9..1.1)
        }
    }

    @Test
    fun `equivalent UTC instants yield identical placements across midnight`() {
        val boundary = LocalDate.of(2024, 3, 1)
        val local = WesternAstrologyEngine.calculate(boundary, 1, 30, timeZoneOffsetHours = 5.5)
        val utc = WesternAstrologyEngine.calculate(boundary.minusDays(1), 20, timeZoneOffsetHours = 0.0)
        local.planets.zip(utc.planets).forEach { (a, b) ->
            assertEquals(a.sign, b.sign)
            assertEquals(a.houseNumber, b.houseNumber)
            assertEquals(a.degreeInSign, b.degreeInSign, 1e-8)
        }
    }

    @Test
    fun `at equator and zero local sidereal angle the eastern horizon is ninety degrees`() {
        val chart = WesternAstrologyEngine.calculate(
            LocalDate.of(2000, 1, 1), 12, longitudeDeg = 79.53938163,
            latitudeDeg = 0.0, timeZoneOffsetHours = 0.0,
        )
        val rising = requireNotNull(chart.ascendant)
        assertEquals(90.0, rising.sign.ordinal * 30.0 + rising.degreeInSign, 1e-6)
    }
}
