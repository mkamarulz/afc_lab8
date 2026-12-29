package com.example.model

data class Station(
    val index: Int,
    val code: String,
    val name: String,
) {
    val displayLabel: String get() = "$code  $name"
}

enum class AppRole {
    CARD,
    GATE,
}

enum class GateMode(val p1Byte: Byte, val label: String) {
    ENTRY(0x00, "Entry"),
    EXIT(0x01, "Exit");

    companion object {
        fun fromP1(p1: Byte): GateMode? = entries.firstOrNull { it.p1Byte == p1 }
    }
}

enum class GateStatus(val p2Byte: Byte, val label: String) {
    CLOSED(0x00, "CLOSED"),
    OPEN(0x01, "OPEN");

    companion object {
        fun fromP2(p2: Byte): GateStatus? = entries.firstOrNull { it.p2Byte == p2 }
    }
}

enum class GateReason(val codeByte: Byte, val title: String, val detail: String) {
    ENTRY_OK(
        0x00,
        "Entry approved",
        "Journey started. Tap at Exit station when leaving.",
    ),
    EXIT_OK(
        0x01,
        "Exit approved",
        "Demo fare deducted (demo fare, not official).",
    ),
    DOUBLE_ENTRY(
        0x10,
        "Double entry rejected",
        "Card is already inside the paid area. Tap at Exit first.",
    ),
    EXIT_WITHOUT_ENTRY(
        0x11,
        "Exit without entry rejected",
        "No active entry record for this card token.",
    ),
    INSUFFICIENT_ENTRY_BALANCE(
        0x12,
        "Insufficient balance",
        "Entry requires at least RM5.00 mock balance.",
    ),
    INSUFFICIENT_EXIT_BALANCE(
        0x13,
        "Insufficient balance",
        "Mock balance is below the calculated demo exit fare.",
    ),
    DEBOUNCED(
        0x14,
        "Ignored repeat read",
        "Same card token tapped again within 3 seconds.",
    ),
    ERROR(
        0xFF.toByte(),
        "Exchange error",
        "Could not complete gate evaluation.",
    );

    companion object {
        fun fromCode(byte: Byte): GateReason =
            entries.firstOrNull { it.codeByte == byte } ?: ERROR
    }
}

data class CardSnapshot(
    val tokenHex: String,
    val balanceCents: Long,
    val isInJourney: Boolean,
    val entryStationIndex: Int?,
    val entryStationCode: String?,
)

data class GateDecision(
    val tokenHex: String,
    val mode: GateMode,
    val status: GateStatus,
    val reason: GateReason,
    val stationIndex: Int,
    val stationCode: String,
    val stationName: String,
    val entryStationCode: String?,
    val stopsTravelled: Int,
    val fareCents: Long,
    val balanceAfterCents: Long,
    val updatedSnapshot: CardSnapshot,
    val isDebounced: Boolean = false,
)

data class TapResultPayload(
    val mode: GateMode,
    val status: GateStatus,
    val stationIndex: Int,
    val stationCode: String,
    val stationName: String,
    val fareCents: Long,
    val balanceCents: Long,
    val reason: GateReason,
    val timestampMillis: Long = System.currentTimeMillis(),
)

enum class ApduDirection {
    CMD_TX, // Gate sent command
    CMD_RX, // Card received command
    RSP_TX, // Card sent response
    RSP_RX, // Gate received response
    ERROR,  // NFC / IO / transport error
}

data class ApduLogEntry(
    val id: Long,
    val timestampMillis: Long,
    val role: AppRole,
    val direction: ApduDirection,
    val commandName: String,
    val hexBytes: String,
    val summary: String,
    val statusWord: String? = null,
)

data class NfcAvailability(
    val hasNfcHardware: Boolean,
    val isNfcEnabled: Boolean,
    val hasHceSupport: Boolean,
)
