package com.example.data

import android.content.Context
import com.example.apdu.ApduProtocol
import com.example.data.local.CardAccountDao
import com.example.data.local.CardAccountEntity
import com.example.data.local.GateTapEventDao
import com.example.data.local.GateTapEventEntity
import com.example.model.ApduDirection
import com.example.model.ApduLogEntry
import com.example.model.AppRole
import com.example.model.CardSnapshot
import com.example.model.GateDecision
import com.example.model.GateMode
import com.example.model.Station
import com.example.model.TapResultPayload
import com.example.rules.FareCalculator
import com.example.rules.GateRuleEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

class StationRepository(context: Context) {
    val stations: List<Station> = context.assets.open("stations.json")
        .bufferedReader()
        .use { it.readText() }
        .let(StationJsonParser::parse)

    private val byIndex = stations.associateBy { it.index }
    private val byCode = stations.associateBy { it.code }

    fun findByIndex(index: Int): Station? = byIndex[index]

    fun findByCode(code: String): Station? = byCode[code]

    fun resolveName(index: Int, code: String): String =
        byCode[code]?.name ?: byIndex[index]?.name ?: code
}

class GateRepository(
    private val cardAccountDao: CardAccountDao,
    private val gateTapEventDao: GateTapEventDao,
) {
    val allAccounts: Flow<List<CardAccountEntity>> = cardAccountDao.observeAllAccounts()
    val recentEvents: Flow<List<GateTapEventEntity>> = gateTapEventDao.observeRecentEvents()

    suspend fun getOrCreateSnapshot(tokenHex: String): CardSnapshot {
        val normalized = tokenHex.uppercase()
        val existing = cardAccountDao.getAccount(normalized)
        return if (existing != null) {
            CardSnapshot(
                tokenHex = existing.tokenHex,
                balanceCents = existing.balanceCents,
                isInJourney = existing.isInJourney,
                entryStationIndex = existing.entryStationIndex,
                entryStationCode = existing.entryStationCode,
            )
        } else {
            val fresh = GateRuleEngine.newCardSnapshot(normalized)
            cardAccountDao.upsertAccount(
                CardAccountEntity(
                    tokenHex = fresh.tokenHex,
                    balanceCents = fresh.balanceCents,
                    isInJourney = fresh.isInJourney,
                    entryStationIndex = fresh.entryStationIndex,
                    entryStationCode = fresh.entryStationCode,
                    updatedAtMillis = System.currentTimeMillis(),
                ),
            )
            fresh
        }
    }

    suspend fun processGateTap(
        tokenHex: String,
        station: Station,
        mode: GateMode,
        nowMillis: Long = System.currentTimeMillis(),
    ): GateDecision {
        val current = getOrCreateSnapshot(tokenHex)
        val decision = GateRuleEngine.evaluateTap(current, station, mode)

        cardAccountDao.upsertAccount(
            CardAccountEntity(
                tokenHex = decision.updatedSnapshot.tokenHex,
                balanceCents = decision.updatedSnapshot.balanceCents,
                isInJourney = decision.updatedSnapshot.isInJourney,
                entryStationIndex = decision.updatedSnapshot.entryStationIndex,
                entryStationCode = decision.updatedSnapshot.entryStationCode,
                updatedAtMillis = nowMillis,
            ),
        )
        gateTapEventDao.insertEvent(
            GateTapEventEntity(
                tokenHex = decision.tokenHex,
                modeName = decision.mode.name,
                statusName = decision.status.name,
                reasonName = decision.reason.name,
                stationIndex = decision.stationIndex,
                stationCode = decision.stationCode,
                stationName = decision.stationName,
                fareCents = decision.fareCents,
                balanceAfterCents = decision.balanceAfterCents,
                timestampMillis = nowMillis,
            ),
        )
        return decision
    }

    /** Teaching helper to let instructors top up or drain a card to test RM5.00 rule. */
    suspend fun setBalanceForDemo(tokenHex: String, balanceCents: Long) {
        val current = getOrCreateSnapshot(tokenHex)
        cardAccountDao.upsertAccount(
            CardAccountEntity(
                tokenHex = current.tokenHex,
                balanceCents = balanceCents.coerceAtLeast(0L),
                isInJourney = current.isInJourney,
                entryStationIndex = current.entryStationIndex,
                entryStationCode = current.entryStationCode,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun ensureLowBalanceDemo(tokenHex: String = "DEMO0001") {
        setBalanceForDemo(tokenHex, FareCalculator.MIN_ENTRY_BALANCE_CENTS - 150L) // RM3.50
    }

    suspend fun resetDatabase() {
        cardAccountDao.clearAllAccounts()
        gateTapEventDao.clearAllEvents()
    }
}

/**
 * Shared process-level state hub bridging HostApduService, IsoDep reader callback, and Compose UI.
 */
class TapSessionBus(context: Context) {
    private val prefs = context.getSharedPreferences("py_tap_prefs", Context.MODE_PRIVATE)
    private val logIdCounter = AtomicLong(1L)

    private val _cardTokenHex = MutableStateFlow(loadOrCreateToken())
    val cardTokenHex: StateFlow<String> = _cardTokenHex.asStateFlow()

    private val _lastCardResult = MutableStateFlow<TapResultPayload?>(null)
    val lastCardResult: StateFlow<TapResultPayload?> = _lastCardResult.asStateFlow()

    private val _cardTapCount = MutableStateFlow(0)
    val cardTapCount: StateFlow<Int> = _cardTapCount.asStateFlow()

    private val _cardTransportMessage = MutableStateFlow<String?>(null)
    val cardTransportMessage: StateFlow<String?> = _cardTransportMessage.asStateFlow()

    private val _apduLogs = MutableStateFlow<List<ApduLogEntry>>(emptyList())
    val apduLogs: StateFlow<List<ApduLogEntry>> = _apduLogs.asStateFlow()

    private fun loadOrCreateToken(): String {
        val existing = prefs.getString(KEY_MOCK_TOKEN, null)
        if (!existing.isNullOrBlank() && existing.length == ApduProtocol.TOKEN_BYTE_LENGTH * 2) {
            return existing.uppercase()
        }
        return ApduProtocol.generateRandomTokenHex().also { generated ->
            prefs.edit().putString(KEY_MOCK_TOKEN, generated).apply()
        }
    }

    fun rotateCardToken(): String {
        val next = ApduProtocol.generateRandomTokenHex()
        prefs.edit().putString(KEY_MOCK_TOKEN, next).apply()
        _cardTokenHex.value = next
        _lastCardResult.value = null
        _cardTransportMessage.value = null
        return next
    }

    fun recordCardResult(payload: TapResultPayload) {
        _lastCardResult.value = payload
        _cardTapCount.update { it + 1 }
        _cardTransportMessage.value = null
    }

    fun recordCardDeactivated(reason: String) {
        _cardTransportMessage.value = reason
    }

    fun logApdu(
        role: AppRole,
        direction: ApduDirection,
        commandName: String,
        bytes: ByteArray?,
        summary: String,
        statusWord: String? = null,
    ) {
        val entry = ApduLogEntry(
            id = logIdCounter.getAndIncrement(),
            timestampMillis = System.currentTimeMillis(),
            role = role,
            direction = direction,
            commandName = commandName,
            hexBytes = if (bytes != null) ApduProtocol.bytesToHex(bytes, spaced = true) else "",
            summary = summary,
            statusWord = statusWord,
        )
        _apduLogs.update { current -> (listOf(entry) + current).take(MAX_LOG_ENTRIES) }
    }

    fun clearLogs() {
        _apduLogs.value = emptyList()
    }

    companion object {
        private const val KEY_MOCK_TOKEN = "mock_card_token_hex"
        private const val MAX_LOG_ENTRIES = 200
    }
}
