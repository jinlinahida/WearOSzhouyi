package com.boompala.pulse

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PulseWristGateTest {
    @Test
    fun `dedicated detector gates initial samples and samples from a previous contact segment`() {
        val gate = PulseWristGate(hasWearDetector = true)
        assertFalse(gate.accepts(10))

        gate.wearDetectorChanged(true, 20)
        assertFalse(gate.accepts(19))
        assertTrue(gate.accepts(21))

        gate.wearDetectorChanged(false, 30)
        gate.heartRateContactChanged(true, 31)
        assertFalse(gate.accepts(31))
        gate.wearDetectorChanged(true, 40)
        assertFalse(gate.accepts(39))
        assertTrue(gate.accepts(41))
        assertTrue(gate.consumeRestart())
        assertFalse(gate.consumeRestart())
    }

    @Test
    fun `heart rate contact fallback rejects samples after loss until fresh contact`() {
        val gate = PulseWristGate(hasWearDetector = false)
        assertFalse(gate.accepts(9))
        gate.heartRateContactChanged(true, 10)
        assertTrue(gate.accepts(10))
        gate.heartRateContactChanged(false, 20)
        assertFalse(gate.accepts(21))
        gate.heartRateContactChanged(true, 15)
        assertFalse(gate.accepts(25))
        gate.heartRateContactChanged(true, 30)
        assertTrue(gate.consumeRestart())
        assertFalse(gate.accepts(29))
        assertTrue(gate.accepts(30))
    }
}
