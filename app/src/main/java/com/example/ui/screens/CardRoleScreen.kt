package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contactless
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.NfcAvailability
import com.example.model.TapResultPayload
import com.example.rules.FareCalculator
import com.example.ui.components.GateSignalPill
import com.example.ui.components.MockTransitCard
import com.example.ui.components.NfcStatusBanner
import com.example.ui.components.StationCodeChip
import com.example.ui.components.signalColorsFor
import com.example.ui.components.warningPalette
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CardRoleScreen(
    tokenHex: String,
    lastResult: TapResultPayload?,
    tapCount: Int,
    transportMessage: String?,
    nfcAvailability: NfcAvailability,
    onRotateToken: () -> Unit,
    onOpenNfcSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canEmulate = nfcAvailability.hasNfcHardware &&
        nfcAvailability.hasHceSupport &&
        nfcAvailability.isNfcEnabled

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        NfcStatusBanner(
            availability = nfcAvailability,
            isCardRole = true,
            onOpenNfcSettings = onOpenNfcSettings,
        )

        MockTransitCard(
            tokenHex = tokenHex,
            isActive = canEmulate,
            tapCount = tapCount,
        )

        // Status strip & token rotate action
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Contactless,
                        contentDescription = null,
                        tint = if (canEmulate) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (canEmulate) "HCE ready to tap" else "HCE standby",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "HostApduService active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onRotateToken,
                modifier = Modifier.testTag("new_random_token_button"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("New Token")
            }
        }

        // Mid-exchange removal warning
        AnimatedVisibility(
            visible = transportMessage != null,
            enter = fadeIn() + expandVertically(),
        ) {
            val warn = warningPalette()
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_link_lost_banner"),
                shape = MaterialTheme.shapes.medium,
                color = warn.background,
                border = BorderStroke(1.dp, warn.foreground.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = "Link lost warning",
                        tint = warn.foreground,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = transportMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Last Gate Result Display
        if (lastResult != null) {
            CardResultPanel(result = lastResult)
        } else {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_waiting_state"),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Smartphone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Waiting for Gate reader",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Hold the back of this phone near a second phone set to Gate mode. The gate result (station, Entry/Exit, fare, balance, and OPEN/CLOSED) will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Compact protocol cheat-sheet for teaching
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "CARD ROLE APDU BEHAVIOR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "1. SELECT F0010203040506 → <token> 9000",
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = "2. SET_GATE_RESULT (80 10) → updates screen, returns 9000",
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = "3. Unknown command → error SW (6A82 / 6D00 / 6E00)",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun CardResultPanel(result: TapResultPayload) {
    val palette = signalColorsFor(result.status)
    val timeStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(result.timestampMillis))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_result_panel"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = palette.background),
        border = BorderStroke(1.5.dp, palette.foreground.copy(alpha = 0.6f)),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GateSignalPill(status = result.status)
                Text(
                    text = "${result.mode.label.uppercase()} • $timeStr",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.foreground,
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                StationCodeChip(code = result.stationCode, highlighted = true)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = result.stationName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = result.reason.title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.foreground,
            )
            Text(
                text = result.reason.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = palette.foreground.copy(alpha = 0.25f))
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Fare (demo fare, not official)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = FareCalculator.formatRm(result.fareCents),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Mock balance",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = FareCalculator.formatRm(result.balanceCents),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.foreground,
                    )
                }
            }
        }
    }
}
