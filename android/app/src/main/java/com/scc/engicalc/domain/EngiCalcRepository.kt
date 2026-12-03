package com.scc.engicalc.domain

import com.scc.engicalc.data.local.CachedReferenceTableEntity
import com.scc.engicalc.data.local.LocalCalculationLogEntity
import com.scc.engicalc.data.local.PersistedSession
import com.scc.engicalc.data.remote.FluidDensityRowDto
import com.scc.engicalc.data.remote.InterpolateRequestDto
import com.scc.engicalc.data.remote.InterpolateResponseDto
import com.scc.engicalc.data.remote.SolveRequestDto
import com.scc.engicalc.data.remote.SolveResponseDto
import com.scc.engicalc.data.remote.TableDetailRawResponseDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

interface EngiCalcRepository {
    fun observeFluidDensities(): Flow<List<FluidDensityRowDto>>
    suspend fun refreshFluidDensitiesIfOnline()
    suspend fun solvePressureHead(request: SolveRequestDto): Result<SolveResponseDto>

    /** Bounded 1D P–T lookup against the curated steam / refrigerant tables. */
    suspend fun interpolate(
        request: InterpolateRequestDto,
    ): Result<InterpolateResponseDto> = Result.failure(UnsupportedOperationException())

    fun observeSession(): Flow<PersistedSession?> = emptyFlow()
    fun observeCachedTables(): Flow<List<CachedReferenceTableEntity>> = emptyFlow()
    fun observeCachedTable(slug: String): Flow<CachedReferenceTableEntity?> = emptyFlow()
    fun observeRecentLogs(): Flow<List<LocalCalculationLogEntity>> = emptyFlow()
    suspend fun syncManifestIfOnline(): Result<Unit> = Result.success(Unit)
    suspend fun fetchOnlineTableWithUnitSystem(
        slug: String,
        unitSystem: String,
    ): Result<TableDetailRawResponseDto> = Result.failure(UnsupportedOperationException())
    suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = Result.success(Unit)
    suspend fun signOut() = Unit
}
