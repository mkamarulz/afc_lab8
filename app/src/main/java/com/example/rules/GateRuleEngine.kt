package com.example.rules

import com.example.model.CardSnapshot
import com.example.model.GateDecision
import com.example.model.GateMode
import com.example.model.GateReason
import com.example.model.GateStatus
import com.example.model.Station

/**
 * Pure-JVM gate rule engine handling entry/exit state transitions, balance checks,
 * and 3-second repeat-read suppression.
 */
object GateRuleEngine {

    fun newCardSnapshot(tokenHex: String): CardSnapshot = CardSnapshot(
        tokenHex = tokenHex.uppercase(),
        balanceCents = FareCalculator.INITIAL_BALANCE_CENTS,
        isInJourney = false,
        entryStationIndex = null,
        entryStationCode = null,
    )

    fun evaluateTap(
        snapshot: CardSnapshot,
        station: Station,
        mode: GateMode,
    ): GateDecision {
        return when (mode) {
            GateMode.ENTRY -> evaluateEntry(snapshot, station)
            GateMode.EXIT -> evaluateExit(snapshot, station)
        }
    }

    private fun evaluateEntry(snapshot: CardSnapshot, station: Station): GateDecision {
        if (snapshot.isInJourney) {
            return GateDecision(
                tokenHex = snapshot.tokenHex,
                mode = GateMode.ENTRY,
                status = GateStatus.CLOSED,
                reason = GateReason.DOUBLE_ENTRY,
                stationIndex = station.index,
                stationCode = station.code,
                stationName = station.name,
                entryStationCode = snapshot.entryStationCode,
                stopsTravelled = 0,
                fareCents = 0L,
                balanceAfterCents = snapshot.balanceCents,
                updatedSnapshot = snapshot,
            )
        }

        if (snapshot.balanceCents < FareCalculator.MIN_ENTRY_BALANCE_CENTS) {
            return GateDecision(
                tokenHex = snapshot.tokenHex,
                mode = GateMode.ENTRY,
                status = GateStatus.CLOSED,
                reason = GateReason.INSUFFICIENT_ENTRY_BALANCE,
                stationIndex = station.index,
                stationCode = station.code,
                stationName = station.name,
                entryStationCode = null,
                stopsTravelled = 0,
                fareCents = 0L,
                balanceAfterCents = snapshot.balanceCents,
                updatedSnapshot = snapshot,
            )
        }

        val updated = snapshot.copy(
            isInJourney = true,
            entryStationIndex = station.index,
            entryStationCode = station.code,
        )
        return GateDecision(
            tokenHex = snapshot.tokenHex,
            mode = GateMode.ENTRY,
            status = GateStatus.OPEN,
            reason = GateReason.ENTRY_OK,
            stationIndex = station.index,
            stationCode = station.code,
            stationName = station.name,
            entryStationCode = station.code,
            stopsTravelled = 0,
            fareCents = 0L,
            balanceAfterCents = updated.balanceCents,
            updatedSnapshot = updated,
        )
    }

    private fun evaluateExit(snapshot: CardSnapshot, station: Station): GateDecision {
        val entryIndex = snapshot.entryStationIndex
        if (!snapshot.isInJourney || entryIndex == null) {
            return GateDecision(
                tokenHex = snapshot.tokenHex,
                mode = GateMode.EXIT,
                status = GateStatus.CLOSED,
                reason = GateReason.EXIT_WITHOUT_ENTRY,
                stationIndex = station.index,
                stationCode = station.code,
                stationName = station.name,
                entryStationCode = null,
                stopsTravelled = 0,
                fareCents = 0L,
                balanceAfterCents = snapshot.balanceCents,
                updatedSnapshot = snapshot,
            )
        }

        val stops = FareCalculator.stopsBetween(entryIndex, station.index)
        val fareCents = FareCalculator.calculateDemoFareCents(entryIndex, station.index)

        if (snapshot.balanceCents < fareCents) {
            return GateDecision(
                tokenHex = snapshot.tokenHex,
                mode = GateMode.EXIT,
                status = GateStatus.CLOSED,
                reason = GateReason.INSUFFICIENT_EXIT_BALANCE,
                stationIndex = station.index,
                stationCode = station.code,
                stationName = station.name,
                entryStationCode = snapshot.entryStationCode,
                stopsTravelled = stops,
                fareCents = fareCents,
                balanceAfterCents = snapshot.balanceCents,
                updatedSnapshot = snapshot,
            )
        }

        val updated = snapshot.copy(
            balanceCents = snapshot.balanceCents - fareCents,
            isInJourney = false,
            entryStationIndex = null,
            entryStationCode = null,
        )
        return GateDecision(
            tokenHex = snapshot.tokenHex,
            mode = GateMode.EXIT,
            status = GateStatus.OPEN,
            reason = GateReason.EXIT_OK,
            stationIndex = station.index,
            stationCode = station.code,
            stationName = station.name,
            entryStationCode = snapshot.entryStationCode,
            stopsTravelled = stops,
            fareCents = fareCents,
            balanceAfterCents = updated.balanceCents,
            updatedSnapshot = updated,
        )
    }
}

/**
 * Tracks last accepted read timestamp per token to ignore repeat reads within 3 seconds.
 */
class RepeatReadGuard(
    private val windowMillis: Long = FareCalculator.DEBOUNCE_WINDOW_MS,
) {
    private val lastReadByToken = mutableMapOf<String, Long>()

    @Synchronized
    fun shouldIgnore(tokenHex: String, nowMillis: Long): Boolean {
        val key = tokenHex.uppercase()
        val last = lastReadByToken[key]
        if (last != null && nowMillis - last in 0 until windowMillis) {
            return true
        }
        lastReadByToken[key] = nowMillis
        return false
    }

    @Synchronized
    fun remainingCooldownMillis(tokenHex: String, nowMillis: Long): Long {
        val key = tokenHex.uppercase()
        val last = lastReadByToken[key] ?: return 0L
        val elapsed = nowMillis - last
        return if (elapsed in 0 until windowMillis) windowMillis - elapsed else 0L
    }

    @Synchronized
    fun clear() {
        lastReadByToken.clear()
    }
}
