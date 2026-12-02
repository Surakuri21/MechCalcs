package com.scc.engicalc.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CachedReferenceTableDao {
    @Query("SELECT * FROM cached_reference_tables ORDER BY displayName ASC")
    fun observeAll(): Flow<List<CachedReferenceTableEntity>>

    @Query("SELECT * FROM cached_reference_tables WHERE slug = :slug LIMIT 1")
    fun observeBySlug(slug: String): Flow<CachedReferenceTableEntity?>

    @Query("SELECT * FROM cached_reference_tables WHERE slug = :slug LIMIT 1")
    suspend fun getBySlug(slug: String): CachedReferenceTableEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedReferenceTableEntity)
}

@Dao
interface LocalCalculationLogDao {
    @Query("SELECT * FROM local_calculation_logs ORDER BY createdAtEpochMs DESC, id DESC LIMIT 20")
    fun observeRecent(): Flow<List<LocalCalculationLogEntity>>

    @Insert
    suspend fun insert(entity: LocalCalculationLogEntity): Long

    @Query(
        """
        DELETE FROM local_calculation_logs
        WHERE id NOT IN (
            SELECT id FROM local_calculation_logs
            ORDER BY createdAtEpochMs DESC, id DESC
            LIMIT 20
        )
        """,
    )
    suspend fun pruneBeyondTwenty()

    @Transaction
    suspend fun insertAndPrune(entity: LocalCalculationLogEntity) {
        insert(entity)
        pruneBeyondTwenty()
    }
}
