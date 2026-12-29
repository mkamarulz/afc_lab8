package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CardAccountEntity::class, GateTapEventEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class PyTapDatabase : RoomDatabase() {
    abstract fun cardAccountDao(): CardAccountDao
    abstract fun gateTapEventDao(): GateTapEventDao

    companion object {
        @Volatile
        private var INSTANCE: PyTapDatabase? = null

        fun getInstance(context: Context): PyTapDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PyTapDatabase::class.java,
                    "py_tap_phone.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
