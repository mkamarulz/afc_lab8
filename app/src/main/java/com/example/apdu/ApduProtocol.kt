package com.example.apdu

import com.example.model.GateMode
import com.example.model.GateReason
import com.example.model.GateStatus
import com.example.model.TapResultPayload
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.SecureRandom

/**
 * Pure-JVM ISO 7816-4 APDU codec for the PY Tap Phone teaching demo.
 *
 * Supported commands:
 * 1) SELECT AID:
 *    CLA=0x00, INS=0xA4, P1=0x04, P2=0x00, Lc=0x07, Data=F0010203040506 [, Le=0x00]
 *    Response: <4-byte random mock token> || 90 00
 *
 * 2) SET_GATE_RESULT (proprietary demo instruction):
 *    CLA=0x80, INS=0x10, P1=mode (00=Entry, 01=Exit), P2=status (00=CLOSED, 01=OPEN), Lc=len, Data:
 *      Byte 0       : stationIndex (0..255)
 *      Bytes 1..4   : fareCents (big-endian int32)
 *      Bytes 5..8   : balanceCents (big-endian int32)
 *      Byte 9       : reasonCode (GateReason.codeByte)
 *      Bytes 10..N  : ASCII/UTF-8 stationCode (e.g. "PY23")
 *    Response: 90 00
 */
object ApduProtocol {

    const val AID_HEX = "F0010203040506"
    val AID_BYTES: ByteArray = hexToBytes(AID_HEX)

    const val CLA_ISO: Byte = 0x00
    const val INS_SELECT: Byte = 0xA4.toByte()
    const val P1_SELECT_BY_NAME: Byte = 0x04
    const val P2_FIRST_OR_ONLY: Byte = 0x00

    const val CLA_DEMO: Byte = 0x80.toByte()
    const val INS_SET_RESULT: Byte = 0x10

    const val TOKEN_BYTE_LENGTH = 4

    // ISO 7816-4 status words (SW1 SW2)
    val SW_OK: ByteArray = byteArrayOf(0x90.toByte(), 0x00)
    val SW_WRONG_LENGTH: ByteArray = byteArrayOf(0x67, 0x00)
    val SW_DATA_INVALID: ByteArray = byteArrayOf(0x6A, 0x80.toByte())
    val SW_FILE_NOT_FOUND: ByteArray = byteArrayOf(0x6A, 0x82.toByte())
    val SW_INS_NOT_SUPPORTED: ByteArray = byteArrayOf(0x6D, 0x00)
    val SW_CLA_NOT_SUPPORTED: ByteArray = byteArrayOf(0x6E, 0x00)

    private val secureRandom = SecureRandom()

    sealed interface ParsedCommand {
        data class SelectAid(val aidHex: String) : ParsedCommand
        data class SetGateResult(val payload: TapResultPayload) : ParsedCommand
        data class Invalid(val statusWord: ByteArray, val description: String) : ParsedCommand
    }

    sealed interface ParsedSelectResponse {
        data class Success(val tokenHex: String) : ParsedSelectResponse
        data class Failure(val statusWordHex: String, val description: String) : ParsedSelectResponse
    }

    fun generateRandomTokenHex(): String {
        val bytes = ByteArray(TOKEN_BYTE_LENGTH)
        secureRandom.nextBytes(bytes)
        return bytesToHex(bytes, spaced = false)
    }

    fun buildSelectAidCommand(aidBytes: ByteArray = AID_BYTES, includeLe: Boolean = true): ByteArray {
        require(aidBytes.size in 5..16) { "AID must be between 5 and 16 bytes" }
        val extra = if (includeLe) 1 else 0
        return ByteBuffer.allocate(5 + aidBytes.size + extra).apply {
            put(CLA_ISO)
            put(INS_SELECT)
            put(P1_SELECT_BY_NAME)
            put(P2_FIRST_OR_ONLY)
            put(aidBytes.size.toByte())
            put(aidBytes)
            if (includeLe) put(0x00)
        }.array()
    }

    fun buildSelectSuccessResponse(tokenHex: String): ByteArray {
        val tokenBytes = hexToBytes(tokenHex)
        return tokenBytes + SW_OK
    }

    fun parseSelectResponse(response: ByteArray): ParsedSelectResponse {
        if (response.size < 2) {
            return ParsedSelectResponse.Failure("----", "Response too short (${response.size} bytes)")
        }
        val sw = response.copyOfRange(response.size - 2, response.size)
        val swHex = bytesToHex(sw, spaced = false)
        if (!sw.contentEquals(SW_OK)) {
            return ParsedSelectResponse.Failure(swHex, describeStatusWord(swHex))
        }
        val data = response.copyOfRange(0, response.size - 2)
        if (data.isEmpty()) {
            return ParsedSelectResponse.Failure(swHex, "Empty mock token returned")
        }
        return ParsedSelectResponse.Success(bytesToHex(data, spaced = false))
    }

    fun buildSetResultCommand(
        mode: GateMode,
        status: GateStatus,
        stationIndex: Int,
        fareCents: Long,
        balanceCents: Long,
        reason: GateReason,
        stationCode: String,
    ): ByteArray {
        require(stationIndex in 0..255) { "Station index out of byte range: $stationIndex" }
        val codeBytes = stationCode.toByteArray(StandardCharsets.UTF_8)
        val payloadLength = 1 + 4 + 4 + 1 + codeBytes.size
        require(payloadLength <= 255) { "Payload exceeds short APDU limit" }

        return ByteBuffer.allocate(5 + payloadLength).apply {
            put(CLA_DEMO)
            put(INS_SET_RESULT)
            put(mode.p1Byte)
            put(status.p2Byte)
            put(payloadLength.toByte())
            put(stationIndex.toByte())
            putInt(fareCents.coerceIn(0, Int.MAX_VALUE.toLong()).toInt())
            putInt(balanceCents.coerceIn(0, Int.MAX_VALUE.toLong()).toInt())
            put(reason.codeByte)
            put(codeBytes)
        }.array()
    }

    fun parseCommand(
        apdu: ByteArray,
        stationNameLookup: (index: Int, code: String) -> String = { _, code -> code },
    ): ParsedCommand {
        if (apdu.size < 4) {
            return ParsedCommand.Invalid(SW_WRONG_LENGTH, "APDU shorter than 4-byte header")
        }

        val cla = apdu[0]
        val ins = apdu[1]
        val p1 = apdu[2]
        val p2 = apdu[3]

        return when {
            cla == CLA_ISO && ins == INS_SELECT -> parseSelectCommand(apdu, p1, p2)
            cla == CLA_DEMO && ins == INS_SET_RESULT ->
                parseSetResultCommand(apdu, p1, p2, stationNameLookup)
            cla != CLA_ISO && cla != CLA_DEMO ->
                ParsedCommand.Invalid(
                    SW_CLA_NOT_SUPPORTED,
                    "Unsupported CLA 0x${byteToHex(cla)}",
                )
            else ->
                ParsedCommand.Invalid(
                    SW_INS_NOT_SUPPORTED,
                    "Unknown instruction CLA=0x${byteToHex(cla)} INS=0x${byteToHex(ins)}",
                )
        }
    }

    private fun parseSelectCommand(apdu: ByteArray, p1: Byte, p2: Byte): ParsedCommand {
        if (p1 != P1_SELECT_BY_NAME || p2 != P2_FIRST_OR_ONLY) {
            return ParsedCommand.Invalid(SW_DATA_INVALID, "SELECT must use P1=04 P2=00")
        }
        if (apdu.size < 5) {
            return ParsedCommand.Invalid(SW_WRONG_LENGTH, "SELECT missing Lc byte")
        }
        val lc = apdu[4].toInt() and 0xFF
        // Allow optional 1-byte Le trailer
        val expectedMin = 5 + lc
        val expectedMax = expectedMin + 1
        if (apdu.size !in expectedMin..expectedMax) {
            return ParsedCommand.Invalid(
                SW_WRONG_LENGTH,
                "SELECT length mismatch (Lc=$lc, total=${apdu.size})",
            )
        }
        val aid = apdu.copyOfRange(5, 5 + lc)
        val aidHex = bytesToHex(aid, spaced = false)
        return if (aid.contentEquals(AID_BYTES)) {
            ParsedCommand.SelectAid(aidHex)
        } else {
            ParsedCommand.Invalid(SW_FILE_NOT_FOUND, "Unknown AID $aidHex")
        }
    }

    private fun parseSetResultCommand(
        apdu: ByteArray,
        p1: Byte,
        p2: Byte,
        stationNameLookup: (index: Int, code: String) -> String,
    ): ParsedCommand {
        if (apdu.size < 5) {
            return ParsedCommand.Invalid(SW_WRONG_LENGTH, "SET_GATE_RESULT missing Lc byte")
        }
        val mode = GateMode.fromP1(p1)
            ?: return ParsedCommand.Invalid(SW_DATA_INVALID, "Invalid mode P1=0x${byteToHex(p1)}")
        val status = GateStatus.fromP2(p2)
            ?: return ParsedCommand.Invalid(SW_DATA_INVALID, "Invalid status P2=0x${byteToHex(p2)}")

        val lc = apdu[4].toInt() and 0xFF
        if (apdu.size != 5 + lc || lc < 10) {
            return ParsedCommand.Invalid(
                SW_WRONG_LENGTH,
                "SET_GATE_RESULT bad payload length (Lc=$lc, total=${apdu.size})",
            )
        }

        val buffer = ByteBuffer.wrap(apdu, 5, lc)
        val stationIndex = buffer.get().toInt() and 0xFF
        val fareCents = buffer.getInt().toLong() and 0xFFFFFFFFL
        val balanceCents = buffer.getInt().toLong() and 0xFFFFFFFFL
        val reasonByte = buffer.get()
        val codeLen = lc - 10
        val codeBytes = ByteArray(codeLen)
        if (codeLen > 0) buffer.get(codeBytes)
        val stationCode = String(codeBytes, StandardCharsets.UTF_8)
        val reason = GateReason.fromCode(reasonByte)

        return ParsedCommand.SetGateResult(
            TapResultPayload(
                mode = mode,
                status = status,
                stationIndex = stationIndex,
                stationCode = stationCode,
                stationName = stationNameLookup(stationIndex, stationCode),
                fareCents = fareCents,
                balanceCents = balanceCents,
                reason = reason,
            ),
        )
    }

    fun isSuccessStatusWord(response: ByteArray): Boolean =
        response.size >= 2 &&
            response[response.size - 2] == SW_OK[0] &&
            response[response.size - 1] == SW_OK[1]

    fun extractStatusWordHex(response: ByteArray): String =
        if (response.size >= 2) {
            bytesToHex(response.copyOfRange(response.size - 2, response.size), spaced = false)
        } else {
            "----"
        }

    fun describeStatusWord(swHex: String): String = when (swHex.uppercase()) {
        "9000" -> "OK"
        "6700" -> "Wrong length"
        "6A80" -> "Incorrect data parameters"
        "6A82" -> "AID not found"
        "6D00" -> "Instruction not supported"
        "6E00" -> "Class not supported"
        else -> "Status $swHex"
    }

    fun byteToHex(value: Byte): String = "%02X".format(value.toInt() and 0xFF)

    fun bytesToHex(bytes: ByteArray, spaced: Boolean = true): String {
        if (bytes.isEmpty()) return ""
        val separator = if (spaced) " " else ""
        return bytes.joinToString(separator) { byteToHex(it) }
    }

    fun hexToBytes(hex: String): ByteArray {
        val clean = hex.replace("\\s+".toRegex(), "").uppercase()
        require(clean.length % 2 == 0) { "Hex string must have even length: $hex" }
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
