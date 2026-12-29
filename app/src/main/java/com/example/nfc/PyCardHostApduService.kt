package com.example.nfc

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import com.example.PyTapApplication
import com.example.apdu.ApduProtocol
import com.example.model.ApduDirection
import com.example.model.AppRole
import com.example.rules.FareCalculator

class PyCardHostApduService : HostApduService() {

    private var receivedSelectInSession = false
    private var receivedResultInSession = false

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        val app = application as PyTapApplication
        val bus = app.container.sessionBus
        val stations = app.container.stationRepository

        if (commandApdu == null || commandApdu.isEmpty()) {
            bus.logApdu(
                role = AppRole.CARD,
                direction = ApduDirection.ERROR,
                commandName = "EMPTY APDU",
                bytes = null,
                summary = "Received empty command buffer",
                statusWord = ApduProtocol.bytesToHex(ApduProtocol.SW_WRONG_LENGTH, spaced = false),
            )
            return ApduProtocol.SW_WRONG_LENGTH
        }

        val parsed = ApduProtocol.parseCommand(
            apdu = commandApdu,
            stationNameLookup = { idx, code -> stations.resolveName(idx, code) },
        )

        return when (parsed) {
            is ApduProtocol.ParsedCommand.SelectAid -> {
                receivedSelectInSession = true
                receivedResultInSession = false
                bus.logApdu(
                    role = AppRole.CARD,
                    direction = ApduDirection.CMD_RX,
                    commandName = "SELECT AID",
                    bytes = commandApdu,
                    summary = "AID ${parsed.aidHex}",
                )
                val tokenHex = bus.cardTokenHex.value
                val response = ApduProtocol.buildSelectSuccessResponse(tokenHex)
                bus.logApdu(
                    role = AppRole.CARD,
                    direction = ApduDirection.RSP_TX,
                    commandName = "SELECT RSP",
                    bytes = response,
                    summary = "Mock token $tokenHex",
                    statusWord = "9000",
                )
                response
            }

            is ApduProtocol.ParsedCommand.SetGateResult -> {
                val payload = parsed.payload
                bus.logApdu(
                    role = AppRole.CARD,
                    direction = ApduDirection.CMD_RX,
                    commandName = "SET_GATE_RESULT",
                    bytes = commandApdu,
                    summary = "${payload.stationCode} ${payload.mode.label} • ${payload.status.label} • Fare ${FareCalculator.formatRm(payload.fareCents)} • Bal ${FareCalculator.formatRm(payload.balanceCents)}",
                )
                receivedResultInSession = true
                bus.recordCardResult(payload)

                bus.logApdu(
                    role = AppRole.CARD,
                    direction = ApduDirection.RSP_TX,
                    commandName = "RESULT RSP",
                    bytes = ApduProtocol.SW_OK,
                    summary = "Result displayed on Card screen",
                    statusWord = "9000",
                )
                ApduProtocol.SW_OK
            }

            is ApduProtocol.ParsedCommand.Invalid -> {
                val swHex = ApduProtocol.bytesToHex(parsed.statusWord, spaced = false)
                bus.logApdu(
                    role = AppRole.CARD,
                    direction = ApduDirection.CMD_RX,
                    commandName = "UNKNOWN CMD",
                    bytes = commandApdu,
                    summary = parsed.description,
                )
                bus.logApdu(
                    role = AppRole.CARD,
                    direction = ApduDirection.RSP_TX,
                    commandName = "ERROR RSP",
                    bytes = parsed.statusWord,
                    summary = ApduProtocol.describeStatusWord(swHex),
                    statusWord = swHex,
                )
                parsed.statusWord
            }
        }
    }

    override fun onDeactivated(reason: Int) {
        val app = application as PyTapApplication
        val bus = app.container.sessionBus
        val incomplete = receivedSelectInSession && !receivedResultInSession

        if (reason == DEACTIVATION_LINK_LOSS && incomplete) {
            val message = "Phone removed mid-exchange before gate result arrived. Hold phones steady and tap again."
            bus.recordCardDeactivated(message)
            bus.logApdu(
                role = AppRole.CARD,
                direction = ApduDirection.ERROR,
                commandName = "LINK LOST",
                bytes = null,
                summary = message,
            )
        } else if (reason == DEACTIVATION_DESELECTED) {
            bus.logApdu(
                role = AppRole.CARD,
                direction = ApduDirection.CMD_RX,
                commandName = "DESELECTED",
                bytes = null,
                summary = "Reader deselected HCE service",
            )
        }
        receivedSelectInSession = false
        receivedResultInSession = false
    }
}
