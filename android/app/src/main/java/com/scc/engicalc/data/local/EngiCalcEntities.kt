package com.scc.engicalc.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_reference_tables")
data class CachedReferenceTableEntity(
    @PrimaryKey val slug: String,
    val displayName: String,
    val sourceStandard: String,
    val version: Int,
    val supportsInterpolation: Boolean,
    val minTempC: Double?,
    val maxTempC: Double?,
    val minPressureKpa: Double?,
    val maxPressureKpa: Double?,
    val rowsJson: String,
    val cachedAtEpochMs: Long,
)

@Entity(tableName = "local_calculation_logs")
data class LocalCalculationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val moduleSlug: String,
    val subFormulaSlug: String,
    val titleLabel: String,
    val summaryResult: String,
    val requestJson: String,
    val responseJson: String,
    val createdAtEpochMs: Long,
)
