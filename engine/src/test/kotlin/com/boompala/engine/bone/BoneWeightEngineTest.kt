package com.boompala.engine.bone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BoneWeightEngineTest {

    @Test
    fun `calculates bone weight and returns matching poem`() {
        val reading = BoneWeightEngine.calculate(
            birthDate = LocalDate.of(1990, 5, 15),
            birthHour = 14,
        )

        assertTrue(reading.totalWeightQian in 21..72)
        assertEquals(reading.totalWeightQian / 10, reading.totalLiang)
        assertEquals(reading.totalWeightQian % 10, reading.remainderQian)
        assertTrue(reading.formattedWeightZh.contains("两"))
        assertTrue(reading.formattedWeightZh.contains("钱"))
        assertEquals(4, reading.poemLines.size)
        assertTrue(reading.explanationZh.isNotBlank())
        assertTrue(reading.lunarDateText.contains("农历"))
    }

    @Test
    fun `leap second lunar month uses second month weight and preserves leap label`() {
        val regular = BoneWeightEngine.calculate(LocalDate.of(2023, 2, 20), 12)
        val leap = BoneWeightEngine.calculate(LocalDate.of(2023, 3, 22), 12)
        assertEquals(7, regular.monthWeightQian)
        assertEquals(regular.monthWeightQian, leap.monthWeightQian)
        assertEquals(regular.dayWeightQian, leap.dayWeightQian)
        assertTrue(leap.lunarDateText.contains("闰"))
    }
}
