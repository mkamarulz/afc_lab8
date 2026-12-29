package com.example.apdu

import com.example.model.GateMode
import com.example.model.GateReason
import com.example.model.GateStatus
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApduProtocolTest {

    @Test
    fun `parse SELECT AID with and without Le succeeds`() {
        val withLe = ApduProtocol.buildSelectAidCommand(includeLe = true)
        val withoutLe = ApduProtocol.buildSelectAidCommand(includeLe = false)

        val parsedWithLe = ApduProtocol.parseCommand(withLe)
        val parsedWithoutLe = ApduProtocol.parseCommand(withoutLe)

        assertTrue(parsedWithLe is ApduProtocol.ParsedCommand.SelectAid)
        assertTrue(parsedWithoutLe is ApduProtocol.ParsedCommand.SelectAid)
        assertEquals(
            ApduProtocol.AID_HEX,
            (parsedWithLe as ApduProtocol.ParsedCommand.SelectAid).aidHex,
        )
        assertEquals(
            ApduProtocol.AID_HEX,
            (parsedWithoutLe as ApduProtocol.ParsedCommand.SelectAid).aidHex,
        )
    }

    @Test
    fun `SELECT with wrong AID returns 6A82`() {
        val wrongAid = ApduProtocol.hexToBytes("A0000000031010")
        val cmd = ApduProtocol.buildSelectAidCommand(aidBytes = wrongAid)
        val parsed = ApduProtocol.parseCommand(cmd)

        assertTrue(parsed is ApduProtocol.ParsedCommand.Invalid)
        assertArrayEquals(
            ApduProtocol.SW_FILE_NOT_FOUND,
            (parsed as ApduProtocol.ParsedCommand.Invalid).statusWord,
        )
    }

    @Test
    fun `unknown instruction returns 6D00 and unknown class returns 6E00`() {
        val unknownIns = ApduProtocol.hexToBytes("80FF000000")
        val parsedIns = ApduProtocol.parseCommand(unknownIns)
        assertTrue(parsedIns is ApduProtocol.ParsedCommand.Invalid)
        assertArrayEquals(
            ApduProtocol.SW_INS_NOT_SUPPORTED,
            (parsedIns as ApduProtocol.ParsedCommand.Invalid).statusWord,
        )

        val unknownCla = ApduProtocol.hexToBytes("9010000000")
        val parsedCla = ApduProtocol.parseCommand(unknownCla)
        assertTrue(parsedCla is ApduProtocol.ParsedCommand.Invalid)
        assertArrayEquals(
            ApduProtocol.SW_CLA_NOT_SUPPORTED,
            (parsedCla as ApduProtocol.ParsedCommand.Invalid).statusWord,
        )
    }

    @Test
    fun `short or truncated APDU returns 6700`() {
        val shortApdu = byteArrayOf(0x00, 0xA4.toByte())
        val parsed = ApduProtocol.parseCommand(shortApdu)

        assertTrue(parsed is ApduProtocol.ParsedCommand.Invalid)
        assertArrayEquals(
            ApduProtocol.SW_WRONG_LENGTH,
            (parsed as ApduProtocol.ParsedCommand.Invalid).statusWord,
        )
    }

    @Test
    fun `SET_GATE_RESULT encodes and decodes all fields accurately`() {
        val cmd = ApduProtocol.buildSetResultCommand(
            mode = GateMode.EXIT,
            status = GateStatus.OPEN,
            stationIndex = 21,
            fareCents = 435L,
            balanceCents = 1565L,
            reason = GateReason.EXIT_OK,
            stationCode = "PY23",
        )

        val parsed = ApduProtocol.parseCommand(cmd) { idx, code ->
            if (idx == 21 && code == "PY23") "Tun Razak Exchange" else code
        }

        assertTrue(parsed is ApduProtocol.ParsedCommand.SetGateResult)
        val payload = (parsed as ApduProtocol.ParsedCommand.SetGateResult).payload
        assertEquals(GateMode.EXIT, payload.mode)
        assertEquals(GateStatus.OPEN, payload.status)
        assertEquals(21, payload.stationIndex)
        assertEquals("PY23", payload.stationCode)
        assertEquals("Tun Razak Exchange", payload.stationName)
        assertEquals(435L, payload.fareCents)
        assertEquals(1565L, payload.balanceCents)
        assertEquals(GateReason.EXIT_OK, payload.reason)
    }

    @Test
    fun `SELECT success response returns token and 9000`() {
        val token = ApduProtocol.generateRandomTokenHex()
        assertEquals(8, token.length)
        val response = ApduProtocol.buildSelectSuccessResponse(token)
        assertTrue(ApduProtocol.isSuccessStatusWord(response))

        val parsed = ApduProtocol.parseSelectResponse(response)
        assertTrue(parsed is ApduProtocol.ParsedSelectResponse.Success)
        assertEquals(token, (parsed as ApduProtocol.ParsedSelectResponse.Success).tokenHex)
    }

    @Test
    fun `SELECT error response returns Failure`() {
        val parsed = ApduProtocol.parseSelectResponse(ApduProtocol.SW_FILE_NOT_FOUND)
        assertTrue(parsed is ApduProtocol.ParsedSelectResponse.Failure)
        assertEquals("6A82", (parsed as ApduProtocol.ParsedSelectResponse.Failure).statusWordHex)
    }

    @Test
    fun `SET_GATE_RESULT invalid P1 returns 6A80`() {
        val bad = ApduProtocol.hexToBytes("801009010E0000000000000007D00050593031")
        val parsed = ApduProtocol.parseCommand(bad)
        assertTrue(parsed is ApduProtocol.ParsedCommand.Invalid)
        assertArrayEquals(
            ApduProtocol.SW_DATA_INVALID,
            (parsed as ApduProtocol.ParsedCommand.Invalid).statusWord,
        )
    }
}
