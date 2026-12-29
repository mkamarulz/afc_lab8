package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.apdu.ApduProtocol
import com.example.model.GateStatus
import com.example.model.NfcAvailability
import com.example.model.Station
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalClosed
import com.example.ui.theme.SignalClosedBgDark
import com.example.ui.theme.SignalClosedBgLight
import com.example.ui.theme.SignalClosedBright
import com.example.ui.theme.SignalOpen
import com.example.ui.theme.SignalOpenBgDark
import com.example.ui.theme.SignalOpenBgLight
import com.example.ui.theme.SignalOpenBright
import com.example.ui.theme.SignalWarn
import com.example.ui.theme.SignalWarnBgDark
import com.example.ui.theme.SignalWarnBgLight
import com.example.ui.theme.SignalWarnBright
import com.example.ui.theme.SlateCharcoal
import com.example.ui.theme.SlateObsidian
import com.example.ui.theme.TransitGoldBright
import com.example.ui.theme.WarmOffWhite

data class SignalPalette(
    val foreground: Color,
    val background: Color,
)

@Composable
fun signalColorsFor(status: GateStatus): SignalPalette {
    val dark = isSystemInDarkTheme()
    return when (status) {
        GateStatus.OPEN -> SignalPalette(
            foreground = if (dark) SignalOpenBright else SignalOpen,
            background = if (dark) SignalOpenBgDark else SignalOpenBgLight,
        )
        GateStatus.CLOSED -> SignalPalette(
            foreground = if (dark) SignalClosedBright else SignalClosed,
            background = if (dark) SignalClosedBgDark else SignalClosedBgLight,
        )
    }
}

@Composable
fun warningPalette(): SignalPalette {
    val dark = isSystemInDarkTheme()
    return SignalPalette(
        foreground = if (dark) SignalWarnBright else SignalWarn,
        background = if (dark) SignalWarnBgDark else SignalWarnBgLight,
    )
}

@Composable
fun NfcStatusBanner(
    availability: NfcAvailability,
    isCardRole: Boolean,
    onOpenNfcSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val warn = warningPalette()
    val bannerInfo = when {
        !availability.hasNfcHardware -> Triple(
            "NFC hardware unavailable",
            "This device has no NFC radio. You can still inspect stations, rules, and APDU logs.",
            false,
        )
        isCardRole && !availability.hasHceSupport -> Triple(
            "HCE unsupported on this device",
            "Host Card Emulation is unavailable here, so this phone cannot act as a Card. Switch to Gate mode or use an HCE-capable phone.",
            false,
        )
        !availability.isNfcEnabled -> Triple(
            "NFC is turned off",
            "Turn on NFC in system settings so two phones can exchange mock APDUs.",
            true,
        )
        else -> null
    } ?: return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nfc_status_banner"),
        shape = MaterialTheme.shapes.medium,
        color = warn.background,
        border = BorderStroke(1.dp, warn.foreground.copy(alpha = 0.4f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = "NFC warning",
                    tint = warn.foreground,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = bannerInfo.first,
                    style = MaterialTheme.typography.titleSmall,
                    color = warn.foreground,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = bannerInfo.second,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (bannerInfo.third) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenNfcSettings,
                    modifier = Modifier.testTag("open_nfc_settings_button"),
                    border = BorderStroke(1.dp, warn.foreground),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = warn.foreground),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Open NFC settings")
                }
            }
        }
    }
}

@Composable
fun GateSignalPill(
    status: GateStatus,
    modifier: Modifier = Modifier,
) {
    val palette = signalColorsFor(status)
    val icon = if (status == GateStatus.OPEN) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = palette.foreground,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = status.label,
                tint = if (isSystemInDarkTheme()) SlateObsidian else Color.White,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.sp),
                color = if (isSystemInDarkTheme()) SlateObsidian else Color.White,
            )
        }
    }
}

@Composable
fun StationCodeChip(
    code: String,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
    ) {
        Text(
            text = code,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = if (highlighted) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            },
        )
    }
}

@Composable
fun MockTransitCard(
    tokenHex: String,
    isActive: Boolean,
    tapCount: Int,
    modifier: Modifier = Modifier,
) {
    val pulseTransition = rememberInfiniteTransition(label = "nfc_wave_pulse")
    val phase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    val formattedToken = tokenHex.chunked(2).joinToString(" ")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(212.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1E242D),
                        SlateCharcoal,
                        Color(0xFF13171D),
                    ),
                ),
            ),
    ) {
        // Decorative geometric gold rail line stripe & animated NFC arcs (no official logos)
        Canvas(modifier = Modifier.matchParentSize()) {
            val stripeY = size.height * 0.72f
            drawLine(
                color = TransitGoldBright.copy(alpha = 0.25f),
                start = Offset(0f, stripeY),
                end = Offset(size.width, stripeY - 46f),
                strokeWidth = 10f,
            )
            drawLine(
                color = TransitGoldBright,
                start = Offset(0f, stripeY + 14f),
                end = Offset(size.width * 0.62f, stripeY - 14f),
                strokeWidth = 4f,
            )

            // Contactless arcs on right side
            val origin = Offset(size.width - 52f, 56f)
            for (i in 0..2) {
                val radius = 26f + i * 24f
                val alphaBase = if (isActive) {
                    val dist = ((phase * 3f) - i).let { d -> if (d < 0f) d + 3f else d }
                    (1f - (dist / 3f)).coerceIn(0.22f, 0.95f)
                } else {
                    0.28f
                }
                drawArc(
                    color = TransitGoldBright.copy(alpha = alphaBase),
                    startAngle = -55f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(origin.x - radius, origin.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 6f, cap = StrokeCap.Round),
                )
            }
            drawCircle(
                color = TransitGoldBright.copy(alpha = if (isActive) 0.95f else 0.4f),
                radius = 7f,
                center = origin,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(212.dp)
                .padding(22.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = TransitGoldBright,
                    ) {
                        Text(
                            text = "PY DEMO CARD",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            ),
                            color = SlateObsidian,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Putrajaya Line Simulator",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmOffWhite.copy(alpha = 0.72f),
                    )
                }
            }

            Column {
                Text(
                    text = "MOCK TOKEN (SELECT RSP)",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = WarmOffWhite.copy(alpha = 0.55f),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formattedToken,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        letterSpacing = 2.sp,
                    ),
                    color = WarmOffWhite,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Nfc,
                        contentDescription = null,
                        tint = TransitGoldBright,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "AID ${ApduProtocol.AID_HEX}",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmOffWhite.copy(alpha = 0.82f),
                    )
                }
                Text(
                    text = if (tapCount == 0) "NOT A PAYMENT CARD" else "TAPS: $tapCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = TransitGoldBright,
                )
            }
        }
    }
}

@Composable
fun StationPickerDialog(
    stations: List<Station>,
    selectedStation: Station,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelect: (Station) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Select Gate Station",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "36 operating stations • gaps excluded",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("station_picker_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close station picker",
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("station_picker_search"),
                    placeholder = { Text("Search code or station name…") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )

                Spacer(Modifier.height(12.dp))

                if (stations.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No matching stations for \"$query\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(stations, key = { it.code }) { station ->
                            val isSelected = station.code == selectedStation.code
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(MaterialTheme.shapes.small)
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable { onSelect(station) }
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                                    .testTag("pick_station_${station.code}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "#${(station.index + 1).toString().padStart(2, '0')}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(34.dp),
                                )
                                StationCodeChip(code = station.code, highlighted = isSelected)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = station.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                }
            }
        }
    }
}
