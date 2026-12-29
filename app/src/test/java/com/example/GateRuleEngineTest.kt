package com.example

import com.example.model.GateMode
import com.example.model.GateReason
import com.example.model.GateStatus
import com.example.model.Station
import com.example.rules.FareCalculator
import com.example.rules.GateRuleEngine
import com.example.rules.RepeatReadGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GateRuleEngineTest {

    private val py01 = Station(0, "PY01", "Kwasa Damansara")
    private val py03 = Station(1, "PY03", "Kampung Selamat")
    private val py41 = Station(35, "PY41", "Putrajaya Sentral")

    @Test
    fun `new token starts with RM20_00 and not in journey`() {
        val snapshot = GateRuleEngine.newCardSnapshot("a1b2c3d4")
        assertEquals("A1B2C3D4", snapshot.tokenHex)
        assertEquals(FareCalculator.INITIAL_BALANCE_CENTS, snapshot.balanceCents)
        assertFalse(snapshot.isInJourney)
        assertNull(snapshot.entryStationIndex)
    }

    @Test
    fun `valid entry opens gate and sets journey state`() {
        val initial = GateRuleEngine.newCardSnapshot("AABBCCDD")
        val decision = GateRuleEngine.evaluateTap(initial, py01, GateMode.ENTRY)

        assertEquals(GateStatus.OPEN, decision.status)
        assertEquals(GateReason.ENTRY_OK, decision.reason)
        assertEquals(0L, decision.fareCents)
        assertEquals(2000L, decision.balanceAfterCents)
        assertTrue(decision.updatedSnapshot.isInJourney)
        assertEquals(0, decision.updatedSnapshot.entryStationIndex)
        assertEquals("PY01", decision.updatedSnapshot.entryStationCode)
    }

    @Test
    fun `double entry is rejected without changing balance`() {
        val initial = GateRuleEngine.newCardSnapshot("AABBCCDD")
        val afterEntry = GateRuleEngine.evaluateTap(initial, py01, GateMode.ENTRY).updatedSnapshot
        val secondEntry = GateRuleEngine.evaluateTap(afterEntry, py03, GateMode.ENTRY)

        assertEquals(GateStatus.CLOSED, secondEntry.status)
        assertEquals(GateReason.DOUBLE_ENTRY, secondEntry.reason)
        assertEquals(2000L, secondEntry.balanceAfterCents)
        assertEquals("PY01", secondEntry.updatedSnapshot.entryStationCode)
    }

    @Test
    fun `exit without entry is rejected`() {
        val initial = GateRuleEngine.newCardSnapshot("11223344")
        val decision = GateRuleEngine.evaluateTap(initial, py03, GateMode.EXIT)

        assertEquals(GateStatus.CLOSED, decision.status)
        assertEquals(GateReason.EXIT_WITHOUT_ENTRY, decision.reason)
        assertEquals(2000L, decision.balanceAfterCents)
        assertFalse(decision.updatedSnapshot.isInJourney)
    }

    @Test
    fun `entry requires minimum RM5_00 balance`() {
        val belowMin = GateRuleEngine.newCardSnapshot("DEADBEEF").copy(balanceCents = 499L)
        val rejected = GateRuleEngine.evaluateTap(belowMin, py01, GateMode.ENTRY)
        assertEquals(GateStatus.CLOSED, rejected.status)
        assertEquals(GateReason.INSUFFICIENT_ENTRY_BALANCE, rejected.reason)
        assertFalse(rejected.updatedSnapshot.isInJourney)

        val exactMin = belowMin.copy(balanceCents = 500L)
        val accepted = GateRuleEngine.evaluateTap(exactMin, py01, GateMode.ENTRY)
        assertEquals(GateStatus.OPEN, accepted.status)
        assertEquals(GateReason.ENTRY_OK, accepted.reason)
        assertTrue(accepted.updatedSnapshot.isInJourney)
    }

    @Test
    fun `valid entry and exit deducts capped demo fare and clears journey`() {
        val initial = GateRuleEngine.newCardSnapshot("CAFEBABE")
        val entered = GateRuleEngine.evaluateTap(initial, py01, GateMode.ENTRY).updatedSnapshot
        val exited = GateRuleEngine.evaluateTap(entered, py41, GateMode.EXIT)

        assertEquals(GateStatus.OPEN, exited.status)
        assertEquals(GateReason.EXIT_OK, exited.reason)
        assertEquals(35, exited.stopsTravelled)
        assertEquals(600L, exited.fareCents)
        assertEquals(1400L, exited.balanceAfterCents)
        assertFalse(exited.updatedSnapshot.isInJourney)
        assertNull(exited.updatedSnapshot.entryStationIndex)
    }

    @Test
    fun `exit with insufficient balance rejects and keeps journey open`() {
        val lowAfterEntry = GateRuleEngine.newCardSnapshot("01020304").copy(
            balanceCents = 500L,
            isInJourney = true,
            entryStationIndex = 0,
            entryStationCode = "PY01",
        )
        // Exit fare PY01 -> PY41 is RM6.00 (600 sen), balance is RM5.00 (500 sen)
        val exited = GateRuleEngine.evaluateTap(lowAfterEntry, py41, GateMode.EXIT)
        assertEquals(GateStatus.CLOSED, exited.status)
        assertEquals(GateReason.INSUFFICIENT_EXIT_BALANCE, exited.reason)
        assertEquals(600L, exited.fareCents)
        assertEquals(500L, exited.balanceAfterCents)
        assertTrue(exited.updatedSnapshot.isInJourney)
    }

    @Test
    fun `repeat read guard ignores same token within 3 seconds`() {
        val guard = RepeatReadGuard(windowMillis = 3_000L)
        assertFalse(guard.shouldIgnore("AABBCCDD", nowMillis = 1_000L))
        assertTrue(guard.shouldIgnore("AABBCCDD", nowMillis = 2_500L))
        assertTrue(guard.shouldIgnore("AABBCCDD", nowMillis = 3_999L))
        // Different token is NOT ignored
        assertFalse(guard.shouldIgnore("11223344", nowMillis = 2_000L))
        // Same token allowed at exactly +3000ms
        assertFalse(guard.shouldIgnore("AABBCCDD", nowMillis = 4_000L))
    }
}
