package com.example.nfc

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.IsoDep
import com.example.apdu.ApduProtocol
import com.example.data.GateRepository
import com.example.data.TapSessionBus
import com.example.model.ApduDirection
import com.example.model.AppRole
import com.example.model.GateDecision
import com.example.model.GateMode
import com.example.model.NfcAvailability
import com.example.model.Station
import com.example.rules.FareCalculator
import com.example.rules.RepeatReadGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.IOException

object NfcStatusHelper {
    fun checkAvailability(context: Context): NfcAvailability {
        val adapter = NfcAdapter.getDefaultAdapter(context)
        val hasHce = context.packageManager.hasSystemFeature(
            PackageManager.FEATURE_NFC_HOST_CARD_EMULATION,
        )
        return NfcAvailability(
            hasNfcHardware = adapter != null,
            isNfcEnabled = adapter?.isEnabled == true,
            hasHceSupport = hasHce,
        )
    }
}

sealed interface GateReadOutcome {
    data class Decision(val decision: GateDecision, val deliveredToCard: Boolean) : GateReadOutcome
    data class IgnoredRepeat(val tokenHex: String, val remainingMs: Long) : GateReadOutcome
    data class Error(val message: String, val isTagLost: Boolean = false) : GateReadOutcome
}

class GateIsoDepReader(
    private val gateRepository: GateRepository,
    private val sessionBus: TapSessionBus,
    private val repeatReadGuard: RepeatReadGuard,
    private val scope: CoroutineScope,
) {
    private var readerActive = false

    fun enable(
        activity: Activity,
        stationProvider: () -> Station,
        modeProvider: () -> GateMode,
        onOutcome: (GateReadOutcome) -> Unit,
    ): Boolean {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return false
        if (!adapter.isEnabled) return false

        val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
        adapter.enableReaderMode(
            activity,
            { tag: Tag ->
                handleTag(
                    tag = tag,
                    station = stationProvider(),
                    mode = modeProvider(),
                    onOutcome = onOutcome,
                )
            },
            flags,
            null,
        )
        readerActive = true
        return true
    }

    fun disable(activity: Activity) {
        if (!readerActive) return
        NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity)
        readerActive = false
    }

    private fun handleTag(
        tag: Tag,
        station: Station,
        mode: GateMode,
        onOutcome: (GateReadOutcome) -> Unit,
    ) {
        scope.launch(Dispatchers.IO) {
            val isoDep = IsoDep.get(tag)
            if (isoDep == null) {
                val msg = "Tapped NFC tag does not support IsoDep (ISO-DEP / Type A)."
                sessionBus.logApdu(
                    role = AppRole.GATE,
                    direction = ApduDirection.ERROR,
                    commandName = "UNSUPPORTED TAG",
                    bytes = null,
                    summary = msg,
                )
                onOutcome(GateReadOutcome.Error(msg))
                return@launch
            }

            try {
                isoDep.connect()
                isoDep.timeout = TRANSCEIVE_TIMEOUT_MS

                // Step 1: SELECT AID
                val selectCmd = ApduProtocol.buildSelectAidCommand()
                sessionBus.logApdu(
                    role = AppRole.GATE,
                    direction = ApduDirection.CMD_TX,
                    commandName = "SELECT AID",
                    bytes = selectCmd,
                    summary = "Select ${ApduProtocol.AID_HEX}",
                )
                val selectRsp = isoDep.transceive(selectCmd)
                val selectSw = ApduProtocol.extractStatusWordHex(selectRsp)
                when (val parsedSelect = ApduProtocol.parseSelectResponse(selectRsp)) {
                    is ApduProtocol.ParsedSelectResponse.Failure -> {
                        sessionBus.logApdu(
                            role = AppRole.GATE,
                            direction = ApduDirection.RSP_RX,
                            commandName = "SELECT RSP",
                            bytes = selectRsp,
                            summary = "Failed: ${parsedSelect.description}",
                            statusWord = parsedSelect.statusWordHex,
                        )
                        onOutcome(
                            GateReadOutcome.Error(
                                "Card rejected SELECT (${parsedSelect.statusWordHex}: ${parsedSelect.description}).",
                            ),
                        )
                        return@launch
                    }

                    is ApduProtocol.ParsedSelectResponse.Success -> {
                        val tokenHex = parsedSelect.tokenHex
                        sessionBus.logApdu(
                            role = AppRole.GATE,
                            direction = ApduDirection.RSP_RX,
                            commandName = "SELECT RSP",
                            bytes = selectRsp,
                            summary = "Token $tokenHex",
                            statusWord = selectSw,
                        )

                        // Step 2: 3-second repeat read suppression
                        val now = System.currentTimeMillis()
                        val remaining = repeatReadGuard.remainingCooldownMillis(tokenHex, now)
                        if (repeatReadGuard.shouldIgnore(tokenHex, now)) {
                            sessionBus.logApdu(
                                role = AppRole.GATE,
                                direction = ApduDirection.ERROR,
                                commandName = "DEBOUNCED",
                                bytes = null,
                                summary = "Ignored repeat read for $tokenHex (${(remaining + 999) / 1000}s left)",
                            )
                            onOutcome(GateReadOutcome.IgnoredRepeat(tokenHex, remaining))
                            return@launch
                        }

                        // Step 3: Evaluate rules & persist in Room
                        val decision = gateRepository.processGateTap(
                            tokenHex = tokenHex,
                            station = station,
                            mode = mode,
                            nowMillis = now,
                        )

                        // Step 4: Send SET_GATE_RESULT back to Card phone
                        val resultCmd = ApduProtocol.buildSetResultCommand(
                            mode = decision.mode,
                            status = decision.status,
                            stationIndex = decision.stationIndex,
                            fareCents = decision.fareCents,
                            balanceCents = decision.balanceAfterCents,
                            reason = decision.reason,
                            stationCode = decision.stationCode,
                        )
                        sessionBus.logApdu(
                            role = AppRole.GATE,
                            direction = ApduDirection.CMD_TX,
                            commandName = "SET_GATE_RESULT",
                            bytes = resultCmd,
                            summary = "${decision.stationCode} ${decision.mode.label} • ${decision.status.label} • ${FareCalculator.formatRm(decision.fareCents)} / Bal ${FareCalculator.formatRm(decision.balanceAfterCents)}",
                        )

                        var delivered = false
                        try {
                            val resultRsp = isoDep.transceive(resultCmd)
                            val resultSw = ApduProtocol.extractStatusWordHex(resultRsp)
                            delivered = ApduProtocol.isSuccessStatusWord(resultRsp)
                            sessionBus.logApdu(
                                role = AppRole.GATE,
                                direction = ApduDirection.RSP_RX,
                                commandName = "RESULT RSP",
                                bytes = resultRsp,
                                summary = if (delivered) "Card acknowledged result" else "Card returned $resultSw",
                                statusWord = resultSw,
                            )
                        } catch (lost: TagLostException) {
                            val msg = "Phone removed mid-exchange before result was delivered. Gate saved decision in Room."
                            sessionBus.logApdu(
                                role = AppRole.GATE,
                                direction = ApduDirection.ERROR,
                                commandName = "TAG LOST",
                                bytes = null,
                                summary = msg,
                            )
                            onOutcome(GateReadOutcome.Decision(decision, deliveredToCard = false))
                            return@launch
                        }

                        onOutcome(GateReadOutcome.Decision(decision, deliveredToCard = delivered))
                    }
                }
            } catch (_: TagLostException) {
                val msg = "Phone removed mid-exchange. Hold phones steady and tap again."
                sessionBus.logApdu(
                    role = AppRole.GATE,
                    direction = ApduDirection.ERROR,
                    commandName = "TAG LOST",
                    bytes = null,
                    summary = msg,
                )
                onOutcome(GateReadOutcome.Error(msg, isTagLost = true))
            } catch (e: IOException) {
                val msg = "NFC link interrupted: ${e.message ?: "I/O error"}. Hold phones steady and tap again."
                sessionBus.logApdu(
                    role = AppRole.GATE,
                    direction = ApduDirection.ERROR,
                    commandName = "IO ERROR",
                    bytes = null,
                    summary = msg,
                )
                onOutcome(GateReadOutcome.Error(msg, isTagLost = true))
            } finally {
                try {
                    isoDep.close()
                } catch (_: IOException) {
                    // Ignore close error after tag loss
                }
            }
        }
    }

    companion object {
        private const val TRANSCEIVE_TIMEOUT_MS = 3_000
    }
}
