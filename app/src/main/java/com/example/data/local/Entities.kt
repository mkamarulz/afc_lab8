package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "card_accounts")
data class CardAccountEntity(
    @PrimaryKey val tokenHex: String,
    val balanceCents: Long,
    val isInJourney: Boolean,
    val entryStationIndex: Int?,
    val entryStationCode: String?,
    val updatedAtMillis: Long,
)

@Entity(tableName = "gate_tap_events")
data class GateTapEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tokenHex: String,
    val modeName: String,
    val statusName: String,
    val reasonName: String,
    val stationIndex: Int,
    val stationCode: String,
    val stationName: String,
    val fareCents: Long,
    val balanceAfterCents: Long,
    val timestampMillis: Long,
)
