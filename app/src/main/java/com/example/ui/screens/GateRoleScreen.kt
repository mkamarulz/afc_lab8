package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CardAccountEntity
import com.example.data.local.GateTapEventEntity
import com.example.model.GateMode
import com.example.model.GateStatus
import com.example.model.NfcAvailability
import com.example.model.Station
import com.example.nfc.GateReadOutcome
import com.example.rules.FareCalculator
import com.example.ui.components.GateSignalPill
import com.example.ui.components.NfcStatusBanner
import com.example.ui.components.StationCodeChip
import com.example.ui.components.signalColorsFor
import com.example.ui.components.warningPalette
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GateRoleScreen(
    selectedStation: Station,
    gateMode: GateMode,
    isReaderActive: Boolean,
    nfcAvailability: NfcAvailability,
    lastOutcome: GateReadOutcome?,
    accounts: List<CardAccountEntity>,
    recentEvents: List<GateTapEventEntity>,
    onOpenStationPicker: () -> Unit,
    onModeChange: (GateMode) -> Unit,
    onSetAccountBalance: (tokenHex: String, balanceCents: Long) -> Unit,
    onResetDatabase: () -> Unit,
    onOpenNfcSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        NfcStatusBanner(
            availability = nfcAvailability,
            isCardRole = false,
            onOpenNfcSettings = onOpenNfcSettings,
        )

        // Station Selector Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gate_station_picker_card")
                .clickable(onClick = onOpenStationPicker),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StationCodeChip(code = selectedStation.code, highlighted = true)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GATE STATION (LIST #${selectedStation.index + 1} OF 36)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = selectedStation.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Change station",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Entry / Exit Mode Toggle
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gate_mode_selector"),
        ) {
            GateMode.entries.forEachIndexed { index, mode ->
                val selected = mode == gateMode
                SegmentedButton(
                    selected = selected,
                    onClick = { onModeChange(mode) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = GateMode.entries.size,
                    ),
                    icon = {
                        Icon(
                            imageVector = if (mode == GateMode.ENTRY) {
                                Icons.AutoMirrored.Outlined.Login
                            } else {
                                Icons.AutoMirrored.Outlined.Logout
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag("gate_mode_${mode.name.lowercase()}"),
                ) {
                    Text(
                        text = if (mode == GateMode.ENTRY) "Entry Gate" else "Exit Gate",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // Reader armed status strip
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = if (isReaderActive) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isReaderActive) Icons.Outlined.Sensors else Icons.Outlined.Nfc,
                    contentDescription = null,
                    tint = if (isReaderActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isReaderActive) {
                            "IsoDep reader armed — ready for tap"
                        } else {
                            "Reader standby (NFC off or unavailable)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isReaderActive) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = "FLAG_READER_SKIP_NDEF_CHECK • 3s repeat guard • Min RM5.00 entry",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Last Gate Outcome Banner
        AnimatedVisibility(
            visible = lastOutcome != null,
            enter = fadeIn() + expandVertically(),
        ) {
            if (lastOutcome != null) {
                GateOutcomeBanner(outcome = lastOutcome)
            }
        }

        // Demo fare rule summary
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        ) {
            Text(
                text = "Fare rule: RM1.20 base + RM0.15 per station travelled (by list position), capped at RM6.00 — ${FareCalculator.FARE_DISCLAIMER}. New card tokens start at RM20.00.",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Room Ledger: Mock Card Balances & Journey State
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Gate Ledger (Room DB)",
                style = MaterialTheme.typography.titleMedium,
            )
            OutlinedButton(
                onClick = onResetDatabase,
                modifier = Modifier.testTag("reset_gate_db_button"),
                shape = MaterialTheme.shapes.small,
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Reset DB")
            }
        }

        if (accounts.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = "No card tokens seen yet. Tap a Card phone to register a new mock token with RM20.00 starting balance.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                accounts.forEach { account ->
                    AccountLedgerRow(
                        account = account,
                        onSetLowBalance = {
                            onSetAccountBalance(account.tokenHex, 350L) // RM3.50
                        },
                        onTopUp = {
                            onSetAccountBalance(account.tokenHex, FareCalculator.INITIAL_BALANCE_CENTS)
                        },
                    )
                }
            }
        }

        // Recent gate tap history
        if (recentEvents.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Recent Gate Events",
                style = MaterialTheme.typography.titleMedium,
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    recentEvents.take(10).forEachIndexed { idx, event ->
                        val status = if (event.statusName == GateStatus.OPEN.name) {
                            GateStatus.OPEN
                        } else {
                            GateStatus.CLOSED
                        }
                        val palette = signalColorsFor(status)
                        val time = SimpleDateFormat("HH:mm:ss", Locale.US)
                            .format(Date(event.timestampMillis))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = palette.background,
                            ) {
                                Text(
                                    text = status.label,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = palette.foreground,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${event.stationCode} ${event.modeName} • ${event.tokenHex}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                )
                                Text(
                                    text = "$time • ${event.reasonName.replace('_', ' ')}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                if (event.fareCents > 0L) {
                                    Text(
                                        text = "-${FareCalculator.formatRm(event.fareCents)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Text(
                                    text = FareCalculator.formatRm(event.balanceAfterCents),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (idx < recentEvents.take(10).lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun GateOutcomeBanner(outcome: GateReadOutcome) {
    when (outcome) {
        is GateReadOutcome.Decision -> {
            val d = outcome.decision
            val palette = signalColorsFor(d.status)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gate_decision_banner"),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = palette.background),
                border = BorderStroke(1.5.dp, palette.foreground.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GateSignalPill(status = d.status)
                        Text(
                            text = "TOKEN ${d.tokenHex}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.foreground,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = d.reason.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = d.reason.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!outcome.deliveredToCard) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Note: Phone moved away before result APDU reached Card. Gate saved decision locally.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.foreground,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = palette.foreground.copy(alpha = 0.2f))
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "Station (${d.mode.label})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (d.mode == GateMode.EXIT && d.entryStationCode != null) {
                                    "${d.entryStationCode} → ${d.stationCode} (${d.stopsTravelled} stops)"
                                } else {
                                    "${d.stationCode} ${d.stationName}"
                                },
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Fare • ${FareCalculator.FARE_DISCLAIMER}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${FareCalculator.formatRm(d.fareCents)}  |  Bal ${FareCalculator.formatRm(d.balanceAfterCents)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            }
        }

        is GateReadOutcome.IgnoredRepeat -> {
            val warn = warningPalette()
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = warn.background,
                border = BorderStroke(1.dp, warn.foreground.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PauseCircleOutline,
                        contentDescription = "Ignored repeat read",
                        tint = warn.foreground,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Ignored repeat read (3s guard)",
                            style = MaterialTheme.typography.titleSmall,
                            color = warn.foreground,
                        )
                        Text(
                            text = "Token ${outcome.tokenHex} tapped again too soon. Wait ${(outcome.remainingMs + 999) / 1000}s.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        is GateReadOutcome.Error -> {
            val warn = warningPalette()
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = warn.background,
                border = BorderStroke(1.dp, warn.foreground.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = "NFC error",
                        tint = warn.foreground,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = outcome.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountLedgerRow(
    account: CardAccountEntity,
    onSetLowBalance: () -> Unit,
    onTopUp: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "TOKEN ${account.tokenHex}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = if (account.isInJourney) {
                            "In journey from ${account.entryStationCode ?: "?"}"
                        } else {
                            "Outside paid area"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = FareCalculator.formatRm(account.balanceCents),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                    ),
                    color = if (account.balanceCents < FareCalculator.MIN_ENTRY_BALANCE_CENTS) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onSetLowBalance) {
                    Text("Test RM3.50")
                }
                TextButton(onClick = onTopUp) {
                    Text("Reset RM20.00")
                }
            }
        }
    }
}
