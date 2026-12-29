package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.StationJsonParser
import com.example.data.local.CardAccountEntity
import com.example.data.local.GateTapEventEntity
import com.example.model.ApduLogEntry
import com.example.model.AppRole
import com.example.model.GateMode
import com.example.model.NfcAvailability
import com.example.model.Station
import com.example.model.TapResultPayload
import com.example.nfc.GateReadOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppDestination(val label: String) {
    CARD("Card"),
    GATE("Gate"),
    STATIONS("Stations"),
    APDU_LOG("APDU Log"),
}

enum class LogFilter(val label: String) {
    ALL("All"),
    CARD("Card"),
    GATE("Gate"),
}

class PyTapViewModel(private val container: AppContainer) : ViewModel() {

    val stations: List<Station> = container.stationRepository.stations

    private val _currentDestination = MutableStateFlow(AppDestination.CARD)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _selectedStation = MutableStateFlow(
        container.stationRepository.findByCode("PY23") ?: stations.first(),
    )
    val selectedStation: StateFlow<Station> = _selectedStation.asStateFlow()

    private val _gateMode = MutableStateFlow(GateMode.ENTRY)
    val gateMode: StateFlow<GateMode> = _gateMode.asStateFlow()

    private val _stationSearchQuery = MutableStateFlow("")
    val stationSearchQuery: StateFlow<String> = _stationSearchQuery.asStateFlow()

    private val _pickerSearchQuery = MutableStateFlow("")
    val pickerSearchQuery: StateFlow<String> = _pickerSearchQuery.asStateFlow()

    private val _showStationPicker = MutableStateFlow(false)
    val showStationPicker: StateFlow<Boolean> = _showStationPicker.asStateFlow()

    private val _logFilter = MutableStateFlow(LogFilter.ALL)
    val logFilter: StateFlow<LogFilter> = _logFilter.asStateFlow()

    private val _nfcAvailability = MutableStateFlow(
        NfcAvailability(hasNfcHardware = true, isNfcEnabled = false, hasHceSupport = true),
    )
    val nfcAvailability: StateFlow<NfcAvailability> = _nfcAvailability.asStateFlow()

    private val _lastGateOutcome = MutableStateFlow<GateReadOutcome?>(null)
    val lastGateOutcome: StateFlow<GateReadOutcome?> = _lastGateOutcome.asStateFlow()

    private val _isGateReaderActive = MutableStateFlow(false)
    val isGateReaderActive: StateFlow<Boolean> = _isGateReaderActive.asStateFlow()

    val cardTokenHex: StateFlow<String> = container.sessionBus.cardTokenHex
    val lastCardResult: StateFlow<TapResultPayload?> = container.sessionBus.lastCardResult
    val cardTapCount: StateFlow<Int> = container.sessionBus.cardTapCount
    val cardTransportMessage: StateFlow<String?> = container.sessionBus.cardTransportMessage

    val filteredStations: StateFlow<List<Station>> = _stationSearchQuery
        .combine(MutableStateFlow(stations)) { query, all ->
            StationJsonParser.filterStations(all, query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), stations)

    val filteredPickerStations: StateFlow<List<Station>> = _pickerSearchQuery
        .combine(MutableStateFlow(stations)) { query, all ->
            StationJsonParser.filterStations(all, query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), stations)

    val filteredApduLogs: StateFlow<List<ApduLogEntry>> = container.sessionBus.apduLogs
        .combine(_logFilter) { logs, filter ->
            when (filter) {
                LogFilter.ALL -> logs
                LogFilter.CARD -> logs.filter { it.role == AppRole.CARD }
                LogFilter.GATE -> logs.filter { it.role == AppRole.GATE }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cardAccounts: StateFlow<List<CardAccountEntity>> = container.gateRepository.allAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentGateEvents: StateFlow<List<GateTapEventEntity>> = container.gateRepository.recentEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun navigateTo(destination: AppDestination) {
        _currentDestination.value = destination
    }

    fun selectStation(station: Station) {
        _selectedStation.value = station
        _showStationPicker.value = false
        _pickerSearchQuery.value = ""
    }

    fun setGateMode(mode: GateMode) {
        _gateMode.value = mode
    }

    fun updateStationSearch(query: String) {
        _stationSearchQuery.value = query
    }

    fun openStationPicker() {
        _pickerSearchQuery.value = ""
        _showStationPicker.value = true
    }

    fun dismissStationPicker() {
        _showStationPicker.value = false
        _pickerSearchQuery.value = ""
    }

    fun updatePickerSearch(query: String) {
        _pickerSearchQuery.value = query
    }

    fun setLogFilter(filter: LogFilter) {
        _logFilter.value = filter
    }

    fun updateNfcAvailability(availability: NfcAvailability) {
        _nfcAvailability.value = availability
    }

    fun setGateReaderActive(active: Boolean) {
        _isGateReaderActive.value = active
    }

    fun onGateReadOutcome(outcome: GateReadOutcome) {
        _lastGateOutcome.value = outcome
    }

    fun rotateCardToken() {
        container.sessionBus.rotateCardToken()
    }

    fun clearApduLogs() {
        container.sessionBus.clearLogs()
    }

    fun setAccountBalance(tokenHex: String, balanceCents: Long) {
        viewModelScope.launch {
            container.gateRepository.setBalanceForDemo(tokenHex, balanceCents)
        }
    }

    fun resetGateDatabase() {
        viewModelScope.launch {
            container.gateRepository.resetDatabase()
            container.repeatReadGuard.clear()
            _lastGateOutcome.value = null
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PyTapViewModel(container) as T
                }
            }
    }
}
