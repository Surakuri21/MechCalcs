package com.scc.engicalc.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedReferenceTableEntity::class,
        LocalCalculationLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class EngiCalcDatabase : RoomDatabase() {
    abstract fun cachedReferenceTableDao(): CachedReferenceTableDao
    abstract fun localCalculationLogDao(): LocalCalculationLogDao

    companion object {
        @Volatile
        private var INSTANCE: EngiCalcDatabase? = null

        fun getInstance(context: Context): EngiCalcDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EngiCalcDatabase::class.java,
                    "engicalc_cache.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
