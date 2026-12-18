package com.boompala.engine.astrology

import java.time.LocalDate
import kotlin.math.*

/**
 * Pure Kotlin astronomical & astrological engine for computing Western Natal Charts.
 * Uses Paul Schlyter's low-precision orbital elements; it is not a precision ephemeris.
 */
object WesternAstrologyEngine {

    private const val RAD = PI / 180.0
    private const val DEG = 180.0 / PI
    private val ORBITAL_EPOCH = LocalDate.of(1999, 12, 31)

    /**
     * Calculates the complete Western Natal Chart.
     *
     * @param birthDate Gregorian birth date.
     * @param birthHour Birth hour (0..23) or null if unknown.
     * @param birthMinute Birth minute (0..59), default 0.
     * @param longitudeDeg Observer longitude in degrees East (default 120.0° for UTC+8).
     * @param latitudeDeg Observer latitude in degrees North (default 31.2°).
     * @param timeZoneOffsetHours Time zone offset from UTC in hours (default 8.0).
     */
    fun calculate(
        birthDate: LocalDate,
        birthHour: Int?,
        birthMinute: Int = 0,
        longitudeDeg: Double = 120.0,
        latitudeDeg: Double = 31.2,
        timeZoneOffsetHours: Double = 8.0,
    ): WesternChartReading {
        val sampleHour = birthHour ?: 12
        val localDecimalHour = sampleHour + (birthMinute / 60.0)
        val utcDecimalHour = localDecimalHour - timeZoneOffsetHours

        // Schlyter's epoch is 1999-12-31 00:00 UTC (2000 Jan 0.0).
        // Fractional UTC hours may be negative or >= 24; the epoch-day sum handles rollover.
        val d = (birthDate.toEpochDay() - ORBITAL_EPOCH.toEpochDay()) + utcDecimalHour / 24.0

        // 1. Sun
        val sunLon = calculateSunLongitude(d)
        val (sunSign, sunDeg) = ZodiacSign.fromEclipticLongitude(sunLon)

        // 2. Moon
        val moonLon = calculateMoonLongitude(d, sunLon)
        val (moonSign, moonDeg) = ZodiacSign.fromEclipticLongitude(moonLon)

        // 3. Ascendant
        val ascendantPlacement = if (birthHour != null) {
            val ascLon = calculateAscendant(d, longitudeDeg, latitudeDeg)
            val (ascSign, ascDeg) = ZodiacSign.fromEclipticLongitude(ascLon)
            PlanetPlacement(CelestialBody.ASCENDANT, ascSign, ascDeg, 1)
        } else {
            null
        }

        val ascSignOrdinal = ascendantPlacement?.sign?.ordinal ?: sunSign.ordinal

        fun wholeSignHouse(sign: ZodiacSign): Int =
            ((sign.ordinal - ascSignOrdinal + 12) % 12) + 1

        val sunPlacement = PlanetPlacement(CelestialBody.SUN, sunSign, sunDeg, wholeSignHouse(sunSign))
        val moonPlacement = PlanetPlacement(CelestialBody.MOON, moonSign, moonDeg, wholeSignHouse(moonSign))

        // 4. Planets
        val sunGeocentric = geocentricSun(d)
        val planets = listOf(
            calculateMercury(d, sunGeocentric, ::wholeSignHouse),
            calculateVenus(d, sunGeocentric, ::wholeSignHouse),
            calculateMars(d, sunGeocentric, ::wholeSignHouse),
            calculateJupiter(d, sunGeocentric, ::wholeSignHouse),
            calculateSaturn(d, sunGeocentric, ::wholeSignHouse),
        )

        // 5. Element balance (Sun, Moon, Ascendant + 5 planets = 7 or 8 points)
        val allPlacements = listOfNotNull(sunPlacement, moonPlacement, ascendantPlacement) + planets
        val fireBodies = allPlacements.filter { it.sign.element == ZodiacElement.FIRE }.map { it.body }
        val earthBodies = allPlacements.filter { it.sign.element == ZodiacElement.EARTH }.map { it.body }
        val airBodies = allPlacements.filter { it.sign.element == ZodiacElement.AIR }.map { it.body }
        val waterBodies = allPlacements.filter { it.sign.element == ZodiacElement.WATER }.map { it.body }

        val elementBalance = ElementBalance(
            fireCount = fireBodies.size,
            earthCount = earthBodies.size,
            airCount = airBodies.size,
            waterCount = waterBodies.size,
            fireBodies = fireBodies,
            earthBodies = earthBodies,
            airBodies = airBodies,
            waterBodies = waterBodies,
        )

        return WesternChartReading(
            birthDate = birthDate,
            birthHour = birthHour,
            sun = sunPlacement,
            moon = moonPlacement,
            ascendant = ascendantPlacement,
            planets = allPlacements,
            elementBalance = elementBalance,
        )
    }

    private fun rev(x: Double): Double {
        var rv = x % 360.0
        if (rv < 0) rv += 360.0
        return rv
    }

    private fun calculateSunLongitude(d: Double): Double {
        val w = 282.9404 + 4.70935E-5 * d
        val a = 1.000000
        val e = 0.016709 - 1.151E-9 * d
        val m = rev(356.0470 + 0.9856002585 * d)
        val mRad = m * RAD
        val ecc = m + DEG * e * sin(mRad) * (1.0 + e * cos(mRad))
        val eccRad = ecc * RAD
        val x = a * (cos(eccRad) - e)
        val y = a * sqrt(1.0 - e * e) * sin(eccRad)
        val v = atan2(y, x) * DEG
        return rev(v + w)
    }

    // These orbital elements describe the Sun as seen from Earth, not Earth from the Sun.
    private fun geocentricSun(d: Double): DoubleArray {
        val w = 282.9404 + 4.70935E-5 * d
        val a = 1.000000
        val e = 0.016709 - 1.151E-9 * d
        val m = rev(356.0470 + 0.9856002585 * d)
        val mRad = m * RAD
        val ecc = m + DEG * e * sin(mRad) * (1.0 + e * cos(mRad))
        val eccRad = ecc * RAD
        val x = a * (cos(eccRad) - e)
        val y = a * sqrt(1.0 - e * e) * sin(eccRad)
        val r = sqrt(x * x + y * y)
        val v = atan2(y, x) * DEG
        val lonRad = rev(v + w) * RAD
        return doubleArrayOf(r * cos(lonRad), r * sin(lonRad), 0.0)
    }

    private fun calculateMoonLongitude(d: Double, sunLon: Double): Double {
        val n = rev(125.1228 - 0.0529538083 * d)
        val i = 5.1454
        val w = rev(318.0634 + 0.1643573223 * d)
        val a = 60.2666
        val e = 0.054900
        val m = rev(115.3654 + 13.0649929509 * d)
        val mRad = m * RAD
        val ecc = m + DEG * e * sin(mRad) * (1.0 + e * cos(mRad))
        val eccRad = ecc * RAD
        val x = a * (cos(eccRad) - e)
        val y = a * sqrt(1.0 - e * e) * sin(eccRad)
        val r = sqrt(x * x + y * y)
        val v = atan2(y, x) * DEG

        val vwRad = rev(v + w) * RAD
        val nRad = n * RAD
        val iRad = i * RAD
        val xecl = r * (cos(nRad) * cos(vwRad) - sin(nRad) * sin(vwRad) * cos(iRad))
        val yecl = r * (sin(nRad) * cos(vwRad) + cos(nRad) * sin(vwRad) * cos(iRad))
        val baseLon = rev(atan2(yecl, xecl) * DEG)

        // Major perturbations
        val ms = rev(356.0470 + 0.9856002585 * d)
        val lm = rev(m + w + n)
        val bigD = rev(lm - sunLon)

        val dLon = -1.274 * sin((m - 2.0 * bigD) * RAD) +
                0.658 * sin((2.0 * bigD) * RAD) -
                0.186 * sin(ms * RAD) -
                0.059 * sin((2.0 * m - 2.0 * bigD) * RAD) -
                0.057 * sin((m - 2.0 * bigD + ms) * RAD) +
                0.053 * sin((m + 2.0 * bigD) * RAD) +
                0.046 * sin((2.0 * bigD - ms) * RAD) +
                0.041 * sin((m - ms) * RAD) -
                0.035 * sin(bigD * RAD)

        return rev(baseLon + dLon)
    }

    private fun calculateAscendant(
        d: Double,
        longitudeDeg: Double,
        latitudeDeg: Double,
    ): Double {
        // GMST uses J2000.0 (2000-01-01 12:00 UTC), 1.5 days after the orbital epoch.
        val j2000Days = d - 1.5
        val t = j2000Days / 36525.0
        val gmst = rev(280.46061837 + 360.98564736629 * j2000Days +
            0.000387933 * t * t - t * t * t / 38710000.0)
        val lst = rev(gmst + longitudeDeg)
        val ramc = lst * RAD
        val eps = (23.4393 - 3.563E-7 * d) * RAD
        val latRad = latitudeDeg * RAD

        // The eastern intersection is the ascendant; the opposite point is the descendant.
        val y = cos(ramc)
        val x = -(sin(ramc) * cos(eps) + tan(latRad) * sin(eps))
        return rev(atan2(y, x) * DEG)
    }

    private fun calculateMercury(d: Double, sunGeocentric: DoubleArray, houseFunc: (ZodiacSign) -> Int): PlanetPlacement {
        val lon = computePlanetGeocentricLon(
            d = d,
            n0 = 48.3313, nDot = 3.24587E-5,
            i0 = 7.0047, iDot = 5.00E-8,
            w0 = 29.1241, wDot = 1.01444E-5,
            a0 = 0.387098, aDot = 0.0,
            e0 = 0.205635, eDot = 5.59E-10,
            m0 = 168.6562, mDot = 4.0923344368,
            sunGeocentric = sunGeocentric,
        )
        val (sign, deg) = ZodiacSign.fromEclipticLongitude(lon)
        return PlanetPlacement(CelestialBody.MERCURY, sign, deg, houseFunc(sign))
    }

    private fun calculateVenus(d: Double, sunGeocentric: DoubleArray, houseFunc: (ZodiacSign) -> Int): PlanetPlacement {
        val lon = computePlanetGeocentricLon(
            d = d,
            n0 = 76.6799, nDot = 2.46590E-5,
            i0 = 3.3946, iDot = 2.75E-8,
            w0 = 54.8910, wDot = 1.38374E-5,
            a0 = 0.723330, aDot = 0.0,
            e0 = 0.006773, eDot = -1.302E-9,
            m0 = 48.0052, mDot = 1.6021302244,
            sunGeocentric = sunGeocentric,
        )
        val (sign, deg) = ZodiacSign.fromEclipticLongitude(lon)
        return PlanetPlacement(CelestialBody.VENUS, sign, deg, houseFunc(sign))
    }

    private fun calculateMars(d: Double, sunGeocentric: DoubleArray, houseFunc: (ZodiacSign) -> Int): PlanetPlacement {
        val lon = computePlanetGeocentricLon(
            d = d,
            n0 = 49.5574, nDot = 2.11081E-5,
            i0 = 1.8497, iDot = -1.78E-8,
            w0 = 286.5016, wDot = 2.92961E-5,
            a0 = 1.523688, aDot = 0.0,
            e0 = 0.093405, eDot = 2.516E-9,
            m0 = 18.6021, mDot = 0.5240207766,
            sunGeocentric = sunGeocentric,
        )
        val (sign, deg) = ZodiacSign.fromEclipticLongitude(lon)
        return PlanetPlacement(CelestialBody.MARS, sign, deg, houseFunc(sign))
    }

    private fun calculateJupiter(d: Double, sunGeocentric: DoubleArray, houseFunc: (ZodiacSign) -> Int): PlanetPlacement {
        val lon = computePlanetGeocentricLon(
            d = d,
            n0 = 100.4542, nDot = 2.76854E-5,
            i0 = 1.3030, iDot = -1.557E-7,
            w0 = 273.8777, wDot = 1.64505E-5,
            a0 = 5.20256, aDot = 0.0,
            e0 = 0.048498, eDot = 4.469E-9,
            m0 = 19.8950, mDot = 0.0830853001,
            sunGeocentric = sunGeocentric,
        )
        val (sign, deg) = ZodiacSign.fromEclipticLongitude(lon)
        return PlanetPlacement(CelestialBody.JUPITER, sign, deg, houseFunc(sign))
    }

    private fun calculateSaturn(d: Double, sunGeocentric: DoubleArray, houseFunc: (ZodiacSign) -> Int): PlanetPlacement {
        val lon = computePlanetGeocentricLon(
            d = d,
            n0 = 113.6634, nDot = 2.38980E-5,
            i0 = 2.4886, iDot = -1.081E-7,
            w0 = 339.3939, wDot = 2.97661E-5,
            a0 = 9.55475, aDot = 0.0,
            e0 = 0.055549, eDot = -9.499E-9,
            m0 = 316.9670, mDot = 0.0334442282,
            sunGeocentric = sunGeocentric,
        )
        val (sign, deg) = ZodiacSign.fromEclipticLongitude(lon)
        return PlanetPlacement(CelestialBody.SATURN, sign, deg, houseFunc(sign))
    }

    private fun computePlanetGeocentricLon(
        d: Double,
        n0: Double, nDot: Double,
        i0: Double, iDot: Double,
        w0: Double, wDot: Double,
        a0: Double, aDot: Double,
        e0: Double, eDot: Double,
        m0: Double, mDot: Double,
        sunGeocentric: DoubleArray,
    ): Double {
        val n = rev(n0 + nDot * d)
        val i = i0 + iDot * d
        val w = rev(w0 + wDot * d)
        val a = a0 + aDot * d
        val e = e0 + eDot * d
        val m = rev(m0 + mDot * d)

        val mRad = m * RAD
        val ecc = m + DEG * e * sin(mRad) * (1.0 + e * cos(mRad))
        val eccRad = ecc * RAD
        val x = a * (cos(eccRad) - e)
        val y = a * sqrt(1.0 - e * e) * sin(eccRad)
        val r = sqrt(x * x + y * y)
        val v = atan2(y, x) * DEG

        val vwRad = rev(v + w) * RAD
        val nRad = n * RAD
        val iRad = i * RAD

        val xh = r * (cos(nRad) * cos(vwRad) - sin(nRad) * sin(vwRad) * cos(iRad))
        val yh = r * (sin(nRad) * cos(vwRad) + cos(nRad) * sin(vwRad) * cos(iRad))

        val xgeo = xh + sunGeocentric[0]
        val ygeo = yh + sunGeocentric[1]
        return rev(atan2(ygeo, xgeo) * DEG)
    }
}
