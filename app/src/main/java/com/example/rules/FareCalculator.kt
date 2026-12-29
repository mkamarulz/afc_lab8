package com.example.rules

import java.util.Locale
import kotlin.math.abs

/**
 * Demo fare rules for the MRT Putrajaya Line teaching simulator.
 * All money math uses integer sen (1 RM = 100 sen) to avoid floating-point errors.
 *
 * NOTE: demo fare, not official.
 */
object FareCalculator {
    const val INITIAL_BALANCE_CENTS: Long = 2000L // RM20.00
    const val MIN_ENTRY_BALANCE_CENTS: Long = 500L // RM5.00
    const val BASE_FARE_CENTS: Long = 120L // RM1.20
    const val PER_STATION_CENTS: Long = 15L // RM0.15 per station travelled by list position
    const val MAX_FARE_CENTS: Long = 600L // RM6.00 cap
    const val DEBOUNCE_WINDOW_MS: Long = 3_000L // Ignore repeat reads within 3 seconds

    const val FARE_DISCLAIMER = "demo fare, not official"

    fun stopsBetween(entryIndex: Int, exitIndex: Int): Int = abs(exitIndex - entryIndex)

    fun calculateDemoFareCents(entryIndex: Int, exitIndex: Int): Long {
        val stops = stopsBetween(entryIndex, exitIndex)
        val raw = BASE_FARE_CENTS + (stops * PER_STATION_CENTS)
        return raw.coerceAtMost(MAX_FARE_CENTS)
    }

    fun formatRm(cents: Long): String {
        val negative = cents < 0
        val absCents = abs(cents)
        val ringgit = absCents / 100
        val sen = absCents % 100
        val prefix = if (negative) "-RM" else "RM"
        return String.format(Locale.US, "%s%d.%02d", prefix, ringgit, sen)
    }
}
