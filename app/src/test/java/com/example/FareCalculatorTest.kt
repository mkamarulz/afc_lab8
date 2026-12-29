package com.example

import com.example.rules.FareCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class FareCalculatorTest {

    @Test
    fun `same station exit charges base fare RM1_20`() {
        assertEquals(120L, FareCalculator.calculateDemoFareCents(0, 0))
        assertEquals(120L, FareCalculator.calculateDemoFareCents(21, 21))
    }

    @Test
    fun `adjacent stations across code gap count as one stop`() {
        // PY01 (index 0) -> PY03 (index 1), PY02 intentionally absent
        assertEquals(1, FareCalculator.stopsBetween(0, 1))
        assertEquals(135L, FareCalculator.calculateDemoFareCents(0, 1))

        // PY24 (index 22) -> PY27 (index 23), PY25/PY26 intentionally absent
        assertEquals(1, FareCalculator.stopsBetween(22, 23))
        assertEquals(135L, FareCalculator.calculateDemoFareCents(22, 23))
    }

    @Test
    fun `mid line fare matches formula`() {
        // 21 stops: 120 + (21 * 15) = 435 sen (RM4.35)
        assertEquals(435L, FareCalculator.calculateDemoFareCents(0, 21))
        // Reverse direction yields identical fare
        assertEquals(435L, FareCalculator.calculateDemoFareCents(21, 0))
    }

    @Test
    fun `fare caps at RM6_00 after 32 stops`() {
        // Exact cap boundary: 120 + 32 * 15 = 600 sen
        assertEquals(600L, FareCalculator.calculateDemoFareCents(0, 32))
        // Full line: PY01 (0) -> PY41 (35) = 35 stops -> raw 645 -> capped at 600
        assertEquals(600L, FareCalculator.calculateDemoFareCents(0, 35))
        assertEquals(600L, FareCalculator.calculateDemoFareCents(35, 0))
    }

    @Test
    fun `formatRm formats sen values cleanly`() {
        assertEquals("RM0.00", FareCalculator.formatRm(0L))
        assertEquals("RM1.20", FareCalculator.formatRm(120L))
        assertEquals("RM5.00", FareCalculator.formatRm(500L))
        assertEquals("RM20.00", FareCalculator.formatRm(2000L))
        assertEquals("-RM1.35", FareCalculator.formatRm(-135L))
    }
}
