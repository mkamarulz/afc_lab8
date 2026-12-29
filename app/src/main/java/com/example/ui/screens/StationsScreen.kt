package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Station
import com.example.rules.FareCalculator
import com.example.ui.components.StationCodeChip

@Composable
fun StationsScreen(
    stations: List<Station>,
    totalCount: Int,
    selectedGateStation: Station,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectAsGateStation: (Station) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stations_search_input"),
                placeholder = { Text("Search code or station name…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            ) {
                Text(
                    text = "${stations.size} of $totalCount operating stations • Tap any station to use it at Gate • Fare uses list position (${FareCalculator.FARE_DISCLAIMER})",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (stations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.Train,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "No matching stations",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Try searching \"PY23\" or \"Putrajaya\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                itemsIndexed(stations, key = { _, s -> s.code }) { rowIdx, station ->
                    val isSelected = station.code == selectedGateStation.code
                    val isFirst = rowIdx == 0
                    val isLast = rowIdx == stations.lastIndex
                    val fareFromGate = FareCalculator.calculateDemoFareCents(
                        selectedGateStation.index,
                        station.index,
                    )
                    val stopsFromGate = FareCalculator.stopsBetween(
                        selectedGateStation.index,
                        station.index,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp)
                            .clickable { onSelectAsGateStation(station) }
                            .padding(horizontal = 16.dp)
                            .testTag("station_row_${station.code}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Transit line spine drawn in Canvas
                        Canvas(
                            modifier = Modifier
                                .width(24.dp)
                                .fillMaxHeight(),
                        ) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            if (!isFirst) {
                                drawLine(
                                    color = lineColor,
                                    start = Offset(cx, 0f),
                                    end = Offset(cx, cy),
                                    strokeWidth = 6f,
                                )
                            }
                            if (!isLast) {
                                drawLine(
                                    color = lineColor,
                                    start = Offset(cx, cy),
                                    end = Offset(cx, size.height),
                                    strokeWidth = 6f,
                                )
                            }
                            drawCircle(
                                color = lineColor,
                                radius = if (isSelected) 16f else 11f,
                                center = Offset(cx, cy),
                            )
                            drawCircle(
                                color = if (isSelected) lineColor else surfaceColor,
                                radius = if (isSelected) 8f else 5.5f,
                                center = Offset(cx, cy),
                            )
                        }

                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "#${(station.index + 1).toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(30.dp),
                        )
                        StationCodeChip(code = station.code, highlighted = isSelected)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = station.name,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isSelected) {
                                    "Current Gate station"
                                } else {
                                    "$stopsFromGate stops from ${selectedGateStation.code} • ${FareCalculator.formatRm(fareFromGate)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 52.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}
