package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.StationPickerDialog
import com.example.ui.screens.ApduLogScreen
import com.example.ui.screens.CardRoleScreen
import com.example.ui.screens.GateRoleScreen
import com.example.ui.screens.StationsScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PyTapApp(
    viewModel: PyTapViewModel,
    onOpenNfcSettings: () -> Unit,
) {
    val destination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val selectedStation by viewModel.selectedStation.collectAsStateWithLifecycle()
    val gateMode by viewModel.gateMode.collectAsStateWithLifecycle()
    val stationSearch by viewModel.stationSearchQuery.collectAsStateWithLifecycle()
    val pickerSearch by viewModel.pickerSearchQuery.collectAsStateWithLifecycle()
    val showPicker by viewModel.showStationPicker.collectAsStateWithLifecycle()
    val filteredStations by viewModel.filteredStations.collectAsStateWithLifecycle()
    val filteredPickerStations by viewModel.filteredPickerStations.collectAsStateWithLifecycle()
    val logFilter by viewModel.logFilter.collectAsStateWithLifecycle()
    val apduLogs by viewModel.filteredApduLogs.collectAsStateWithLifecycle()
    val nfcAvailability by viewModel.nfcAvailability.collectAsStateWithLifecycle()
    val isReaderActive by viewModel.isGateReaderActive.collectAsStateWithLifecycle()
    val lastGateOutcome by viewModel.lastGateOutcome.collectAsStateWithLifecycle()
    val cardTokenHex by viewModel.cardTokenHex.collectAsStateWithLifecycle()
    val lastCardResult by viewModel.lastCardResult.collectAsStateWithLifecycle()
    val cardTapCount by viewModel.cardTapCount.collectAsStateWithLifecycle()
    val cardTransportMsg by viewModel.cardTransportMessage.collectAsStateWithLifecycle()
    val cardAccounts by viewModel.cardAccounts.collectAsStateWithLifecycle()
    val recentEvents by viewModel.recentGateEvents.collectAsStateWithLifecycle()

    if (destination != AppDestination.CARD) {
        BackHandler { viewModel.navigateTo(AppDestination.CARD) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Surface(tonalElevation = 2.dp) {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = "PY Tap Phone",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = "Teaching demo • Mock data only • Not a payment card",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppDestination.entries.forEach { dest ->
                            val selected = dest == destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(dest) },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}"),
                                icon = { DestinationIcon(dest, selected) },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        AppDestination.entries.forEach { dest ->
                            val selected = dest == destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(dest) },
                                modifier = Modifier.testTag("nav_rail_${dest.name.lowercase()}"),
                                icon = { DestinationIcon(dest, selected) },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 700.dp),
                    ) {
                        when (destination) {
                            AppDestination.CARD -> CardRoleScreen(
                                tokenHex = cardTokenHex,
                                lastResult = lastCardResult,
                                tapCount = cardTapCount,
                                transportMessage = cardTransportMsg,
                                nfcAvailability = nfcAvailability,
                                onRotateToken = viewModel::rotateCardToken,
                                onOpenNfcSettings = onOpenNfcSettings,
                            )

                            AppDestination.GATE -> GateRoleScreen(
                                selectedStation = selectedStation,
                                gateMode = gateMode,
                                isReaderActive = isReaderActive,
                                nfcAvailability = nfcAvailability,
                                lastOutcome = lastGateOutcome,
                                accounts = cardAccounts,
                                recentEvents = recentEvents,
                                onOpenStationPicker = viewModel::openStationPicker,
                                onModeChange = viewModel::setGateMode,
                                onSetAccountBalance = viewModel::setAccountBalance,
                                onResetDatabase = viewModel::resetGateDatabase,
                                onOpenNfcSettings = onOpenNfcSettings,
                            )

                            AppDestination.STATIONS -> StationsScreen(
                                stations = filteredStations,
                                totalCount = viewModel.stations.size,
                                selectedGateStation = selectedStation,
                                searchQuery = stationSearch,
                                onSearchQueryChange = viewModel::updateStationSearch,
                                onSelectAsGateStation = { station ->
                                    viewModel.selectStation(station)
                                    viewModel.navigateTo(AppDestination.GATE)
                                },
                            )

                            AppDestination.APDU_LOG -> ApduLogScreen(
                                logs = apduLogs,
                                filter = logFilter,
                                onFilterChange = viewModel::setLogFilter,
                                onClearLogs = viewModel::clearApduLogs,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        StationPickerDialog(
            stations = filteredPickerStations,
            selectedStation = selectedStation,
            query = pickerSearch,
            onQueryChange = viewModel::updatePickerSearch,
            onSelect = viewModel::selectStation,
            onDismiss = viewModel::dismissStationPicker,
        )
    }
}

@Composable
private fun DestinationIcon(destination: AppDestination, selected: Boolean) {
    val icon = when (destination) {
        AppDestination.CARD -> if (selected) Icons.Filled.CreditCard else Icons.Outlined.CreditCard
        AppDestination.GATE -> if (selected) Icons.Filled.Sensors else Icons.Outlined.Sensors
        AppDestination.STATIONS -> if (selected) Icons.Filled.Train else Icons.Outlined.Train
        AppDestination.APDU_LOG -> if (selected) Icons.Filled.Terminal else Icons.Outlined.Terminal
    }
    Icon(imageVector = icon, contentDescription = destination.label)
}
