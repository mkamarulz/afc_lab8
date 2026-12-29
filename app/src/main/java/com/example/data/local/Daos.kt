package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CardAccountDao {
    @Query("SELECT * FROM card_accounts ORDER BY updatedAtMillis DESC")
    fun observeAllAccounts(): Flow<List<CardAccountEntity>>

    @Query("SELECT * FROM card_accounts WHERE tokenHex = :tokenHex LIMIT 1")
    suspend fun getAccount(tokenHex: String): CardAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: CardAccountEntity)

    @Query("DELETE FROM card_accounts")
    suspend fun clearAllAccounts()
}

@Dao
interface GateTapEventDao {
    @Query("SELECT * FROM gate_tap_events ORDER BY timestampMillis DESC LIMIT 50")
    fun observeRecentEvents(): Flow<List<GateTapEventEntity>>

    @Insert
    suspend fun insertEvent(event: GateTapEventEntity)

    @Query("DELETE FROM gate_tap_events")
    suspend fun clearAllEvents()
}
