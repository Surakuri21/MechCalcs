package com.scc.engicalc.data

import com.scc.engicalc.data.local.CachedReferenceTableDao
import com.scc.engicalc.data.local.CachedReferenceTableEntity
import com.scc.engicalc.data.local.LocalCalculationLogDao
import com.scc.engicalc.data.local.LocalCalculationLogEntity
import com.scc.engicalc.data.local.PersistedSession
import com.scc.engicalc.data.local.SessionStorage
import com.scc.engicalc.data.remote.EngiCalcApiClient
import com.scc.engicalc.data.remote.EngiCalcApiException
import com.scc.engicalc.data.remote.FluidDensityRowDto
import com.scc.engicalc.data.remote.InterpolateRequestDto
import com.scc.engicalc.data.remote.InterpolateResponseDto
import com.scc.engicalc.data.remote.SolveRequestDto
import com.scc.engicalc.data.remote.SolveResponseDto
import com.scc.engicalc.data.remote.TableDetailRawResponseDto
import com.scc.engicalc.domain.EngiCalcRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.util.Locale

class EngiCalcRepositoryImpl(
    private val api: EngiCalcApiClient,
    private val tableDao: CachedReferenceTableDao,
    private val logDao: LocalCalculationLogDao,
    private val sessionStore: SessionStorage,
    private val isOnline: StateFlow<Boolean>,
) : EngiCalcRepository {

    private val json = api.json

    override fun observeSession(): Flow<PersistedSession?> = sessionStore.sessionFlow

    override fun observeCachedTables(): Flow<List<CachedReferenceTableEntity>> = tableDao.observeAll()

    override fun observeCachedTable(slug: String): Flow<CachedReferenceTableEntity?> =
        tableDao.observeBySlug(slug)

    override fun observeRecentLogs(): Flow<List<LocalCalculationLogEntity>> = logDao.observeRecent()

    override fun observeFluidDensities(): Flow<List<FluidDensityRowDto>> {
        return tableDao.observeBySlug("fluid_densities").map { entity ->
            if (entity == null) {
                emptyList()
            } else {
                runCatching {
                    json.decodeFromString(
                        ListSerializer(FluidDensityRowDto.serializer()),
                        entity.rowsJson,
                    )
                }.getOrDefault(emptyList())
            }
        }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = runCatching {
        val session = api.signInWithGoogleIdToken(idToken)
        sessionStore.saveSession(
            accessToken = session.accessToken,
            refreshToken = session.refreshToken,
            userEmail = session.user?.email,
        )
    }

    override suspend fun signOut() {
        sessionStore.clearSession()
    }

    override suspend fun syncManifestIfOnline(): Result<Unit> = runCatching {
        if (!isOnline.value) return@runCatching
        val manifest = withFreshAccessToken { token -> api.getTablesManifest(token) }
        for (item in manifest) {
            val existing = tableDao.getBySlug(item.slug)
            if (existing == null || existing.version != item.version) {
                val detail = withFreshAccessToken { token ->
                    api.getTableBySlug(token, item.slug, "si")
                }
                cacheTableDetail(detail)
            }
        }
    }

    override suspend fun refreshFluidDensitiesIfOnline() {
        if (!isOnline.value) return
        runCatching {
            val detail = withFreshAccessToken { token ->
                api.getTableBySlug(token, "fluid_densities", "si")
            }
            cacheTableDetail(detail)
        }
    }

    override suspend fun fetchOnlineTableWithUnitSystem(
        slug: String,
        unitSystem: String,
    ): Result<TableDetailRawResponseDto> = runCatching {
        if (!isOnline.value) {
            throw EngiCalcApiException(
                httpStatus = 0,
                errorCode = "OFFLINE",
                message = "Internet required to fetch unit-converted table.",
            )
        }
        val detail = withFreshAccessToken { token ->
            api.getTableBySlug(token, slug, unitSystem)
        }
        if (unitSystem == "si") {
            cacheTableDetail(detail)
        }
        detail
    }

    override suspend fun solvePressureHead(request: SolveRequestDto): Result<SolveResponseDto> =
        runCatching {
            if (!isOnline.value) {
                throw EngiCalcApiException(
                    httpStatus = 0,
                    errorCode = "OFFLINE",
                    message = "Internet required for verified server computation.",
                )
            }

            val response = withFreshAccessToken { token ->
                api.solve(token, request)
            }

            val primaryFormatted = String.format(
                Locale.US,
                "%.4g %s",
                response.result.value,
                response.result.unit,
            )
            val altFormatted = response.result.alternateDisplay?.let {
                String.format(Locale.US, " (%.4g %s)", it.value, it.unit)
            }.orEmpty()
            val refLabel = response.auditTrace.injectedReference?.label?.let { " • $it" }.orEmpty()

            logDao.insertAndPrune(
                LocalCalculationLogEntity(
                    moduleSlug = response.module,
                    subFormulaSlug = response.subFormula,
                    titleLabel = "Pressure & Head (${response.subFormula})$refLabel",
                    summaryResult = "${response.result.variable} = $primaryFormatted$altFormatted",
                    requestJson = json.encodeToString(SolveRequestDto.serializer(), request),
                    responseJson = json.encodeToString(SolveResponseDto.serializer(), response),
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
            response
        }

    override suspend fun interpolate(
        request: InterpolateRequestDto,
    ): Result<InterpolateResponseDto> = runCatching {
        if (!isOnline.value) {
            throw EngiCalcApiException(
                httpStatus = 0,
                errorCode = "OFFLINE",
                message = "Internet required for verified table interpolation.",
            )
        }
        withFreshAccessToken { token -> api.interpolate(token, request) }
    }

    private suspend fun cacheTableDetail(detail: TableDetailRawResponseDto) {
        val rowsJson = json.encodeToString(
            ListSerializer(JsonObject.serializer()),
            detail.rows,
        )
        tableDao.upsert(
            CachedReferenceTableEntity(
                slug = detail.metadata.slug,
                displayName = detail.metadata.displayName,
                sourceStandard = detail.metadata.sourceStandard,
                version = detail.metadata.version,
                supportsInterpolation = detail.metadata.supportsInterpolation,
                minTempC = detail.metadata.minTempC,
                maxTempC = detail.metadata.maxTempC,
                minPressureKpa = detail.metadata.minPressureKpa,
                maxPressureKpa = detail.metadata.maxPressureKpa,
                rowsJson = rowsJson,
                cachedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    private suspend fun <T> withFreshAccessToken(block: suspend (String) -> T): T {
        val session = sessionStore.getCurrentSession()
            ?: throw EngiCalcApiException(
                httpStatus = 401,
                errorCode = "UNAUTHORIZED",
                message = "Not signed in. Please sign in with Google.",
            )
        return try {
            block(session.accessToken)
        } catch (err: EngiCalcApiException) {
            if (err.httpStatus != 401) throw err
            val refreshed = api.refreshSession(session.refreshToken)
            sessionStore.saveSession(
                accessToken = refreshed.accessToken,
                refreshToken = refreshed.refreshToken,
                userEmail = refreshed.user?.email ?: session.userEmail,
            )
            block(refreshed.accessToken)
        }
    }
}
