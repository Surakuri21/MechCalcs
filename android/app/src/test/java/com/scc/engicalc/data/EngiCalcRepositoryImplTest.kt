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
import com.scc.engicalc.data.remote.SolveInputParamDto
import com.scc.engicalc.data.remote.SolveRequestDto
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngiCalcRepositoryImplTest {

    private val solveResponseJson = """
        {
          "status": "ok",
          "module": "pressure_head",
          "sub_formula": "static_head",
          "result": {
            "variable": "P",
            "value": 97.89,
            "unit": "kPa",
            "canonical_si": { "value": 97890.0, "unit": "Pa" },
            "alternate_display": { "value": 14.198, "unit": "psi" }
          },
          "audit_trace": {
            "governing_equation": "P = rho * g * h",
            "normalized_si_inputs": {},
            "injected_reference": { "table_slug": "fluid_densities", "record_id": "11111111-1111-4111-8111-111111111111", "label": "Water (Fresh)", "source_standard": "ASHRAE Fundamentals" }
          }
        }
    """.trimIndent()

    private val interpolateResponseJson = """
        {
          "status": "ok",
          "table_slug": "saturated_steam_pt",
          "interpolation_method": "BOUNDED_1D_LINEAR",
          "is_exact_table_hit": false,
          "result": {
            "target_axis": "pressure_kpa",
            "value": 399.435,
            "unit": "kPa",
            "canonical_si": { "value": 399435.0, "unit": "Pa" }
          },
          "bounding_rows": {
            "lower": { "temp_c": 140.0, "pressure_kpa": 361.53 },
            "upper": { "temp_c": 145.0, "pressure_kpa": 415.68 }
          },
          "bounds_metadata": {
            "min_temp_c": 0.01,
            "max_temp_c": 373.95,
            "min_pressure_kpa": 0.6117,
            "max_pressure_kpa": 22064.0,
            "source_standard": "ASME Steam Tables"
          }
        }
    """.trimIndent()

    private val manifestJson = """
        [
          { "slug": "fluid_densities", "display_name": "Standard Fluid Densities", "category_number": 1, "linked_module": "pressure_head", "source_standard": "ASHRAE Fundamentals", "version": 1, "supports_interpolation": false, "min_temp_c": null, "max_temp_c": null, "min_pressure_kpa": null, "max_pressure_kpa": null, "updated_at": "2026-12-01T00:00:00Z" },
          { "slug": "saturated_steam_pt", "display_name": "Saturated Steam P-T", "category_number": 3, "linked_module": "heat_transfer", "source_standard": "ASME Steam Tables", "version": 2, "supports_interpolation": true, "min_temp_c": 0.01, "max_temp_c": 373.95, "min_pressure_kpa": 0.6117, "max_pressure_kpa": 22064.0, "updated_at": "2026-12-02T00:00:00Z" }
        ]
    """.trimIndent()

    private val tableDetailJson = """
        {
          "metadata": { "slug": "saturated_steam_pt", "display_name": "Saturated Steam P-T", "category_number": 3, "linked_module": "heat_transfer", "source_standard": "ASME Steam Tables", "version": 2, "supports_interpolation": true, "min_temp_c": 0.01, "max_temp_c": 373.95, "min_pressure_kpa": 0.6117, "max_pressure_kpa": 22064.0, "updated_at": "2026-12-02T00:00:00Z" },
          "rows": [ { "temp_c": 140.0, "pressure_kpa": 361.53 }, { "temp_c": 145.0, "pressure_kpa": 415.68 } ]
        }
    """.trimIndent()

    private val errorUnauthorizedJson = """
        { "status": "error", "error_code": "UNAUTHORIZED", "message": "Missing or invalid Supabase JWT." }
    """.trimIndent()

    private val refreshedSessionJson = """
        { "access_token": "new-access", "refresh_token": "new-refresh", "expires_in": 3600, "user": { "id": "user-1", "email": "test@example.com" } }
    """.trimIndent()

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, "application/json")

    private fun apiWith(engine: MockEngine) = EngiCalcApiClient(
        baseUrl = "https://test.supabase.co",
        anonKey = "anon-key",
        engine = engine,
    )

    private fun repository(
        api: EngiCalcApiClient,
        tableDao: FakeTableDao = FakeTableDao(),
        logDao: FakeLogDao = FakeLogDao(),
        sessions: FakeSessionStorage = FakeSessionStorage(validSession()),
        online: Boolean = true,
    ) = EngiCalcRepositoryImpl(
        api = api,
        tableDao = tableDao,
        logDao = logDao,
        sessionStore = sessions,
        isOnline = MutableStateFlow(online),
    )

    @Test
    fun `solvePressureHead persists a recent-calculation log entry on success`() = runTest {
        val engine = MockEngine { request ->
            assertEquals("Bearer access-1", request.headers[HttpHeaders.Authorization])
            respond(solveResponseJson, HttpStatusCode.OK, jsonHeaders())
        }
        val logDao = FakeLogDao()

        val result = repository(apiWith(engine), logDao = logDao).solvePressureHead(sampleRequest())

        assertTrue(result.isSuccess)
        assertEquals(97.89, result.getOrThrow().result.value, 0.001)
        assertEquals(1, logDao.inserted.size)
        assertTrue(logDao.inserted.first().summaryResult.startsWith("P = "))
        assertEquals("pressure_head", logDao.inserted.first().moduleSlug)
    }

    @Test
    fun `solvePressureHead fails with OFFLINE and performs no HTTP call when offline`() = runTest {
        var calls = 0
        val engine = MockEngine { respond(solveResponseJson, HttpStatusCode.OK, jsonHeaders()).also { calls++ } }

        val result = repository(apiWith(engine), online = false).solvePressureHead(sampleRequest())

        assertTrue(result.isFailure)
        assertEquals("OFFLINE", (result.exceptionOrNull() as EngiCalcApiException).errorCode)
        assertEquals(0, calls)
    }

    @Test
    fun `solvePressureHead refreshes the session once on 401 then retries the request`() = runTest {
        var solveCalls = 0
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/auth/v1/token") ->
                    respond(refreshedSessionJson, HttpStatusCode.OK, jsonHeaders())
                path.endsWith("/functions/v1/solve") -> {
                    solveCalls++
                    if (request.headers[HttpHeaders.Authorization] == "Bearer access-1") {
                        respond(errorUnauthorizedJson, HttpStatusCode.Unauthorized, jsonHeaders())
                    } else {
                        respond(solveResponseJson, HttpStatusCode.OK, jsonHeaders())
                    }
                }
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders())
            }
        }
        val sessions = FakeSessionStorage(validSession())

        val result = repository(apiWith(engine), sessions = sessions).solvePressureHead(sampleRequest())

        assertTrue(result.isSuccess)
        assertEquals(2, solveCalls)
        assertEquals("new-access", sessions.state.value?.accessToken)
    }

    @Test
    fun `interpolate posts the contract payload and maps the bounded result`() = runTest {
        var capturedBody: String? = null
        val engine = MockEngine { request ->
            assertEquals("/functions/v1/interpolate", request.url.encodedPath)
            capturedBody = (request.body as io.ktor.http.content.TextContent).text
            respond(interpolateResponseJson, HttpStatusCode.OK, jsonHeaders())
        }

        val result = repository(apiWith(engine)).interpolate(
            InterpolateRequestDto(
                tableSlug = "saturated_steam_pt",
                knownAxis = "temp_c",
                inputValue = 143.5,
                inputUnit = "C",
                outputUnit = "kPa",
            ),
        )

        assertTrue(result.isSuccess)
        val body = result.getOrThrow()
        assertEquals("BOUNDED_1D_LINEAR", body.interpolationMethod)
        assertEquals(399.435, body.result.value, 0.001)
        assertEquals(140.0, body.boundingRows.lower.tempC, 0.0)
        assertTrue(capturedBody!!.contains("\"known_axis\":\"temp_c\""))
    }

    @Test
    fun `interpolate fails with OFFLINE and performs no HTTP call when offline`() = runTest {
        var calls = 0
        val engine = MockEngine { respond(interpolateResponseJson, HttpStatusCode.OK, jsonHeaders()).also { calls++ } }

        val result = repository(apiWith(engine), online = false).interpolate(
            InterpolateRequestDto(
                tableSlug = "saturated_steam_pt",
                knownAxis = "temp_c",
                inputValue = 143.5,
                inputUnit = "C",
                outputUnit = "kPa",
            ),
        )

        assertTrue(result.isFailure)
        assertEquals("OFFLINE", (result.exceptionOrNull() as EngiCalcApiException).errorCode)
        assertEquals(0, calls)
    }

    @Test
    fun `syncManifestIfOnline refetches only tables whose version changed`() = runTest {
        val fetchedSlugs = mutableListOf<String>()
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/functions/v1/tables/manifest") ->
                    respond(manifestJson, HttpStatusCode.OK, jsonHeaders())
                path.contains("/functions/v1/tables/") -> {
                    fetchedSlugs += path.substringAfterLast('/')
                    respond(tableDetailJson, HttpStatusCode.OK, jsonHeaders())
                }
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders())
            }
        }

        val tableDao = FakeTableDao().apply {
            rows["fluid_densities"] = CachedReferenceTableEntity(
                slug = "fluid_densities",
                displayName = "Standard Fluid Densities",
                sourceStandard = "ASHRAE Fundamentals",
                version = 1,
                supportsInterpolation = false,
                minTempC = null,
                maxTempC = null,
                minPressureKpa = null,
                maxPressureKpa = null,
                rowsJson = "[]",
                cachedAtEpochMs = 1L,
            )
        }

        val result = repository(apiWith(engine), tableDao = tableDao).syncManifestIfOnline()

        assertTrue(result.isSuccess)
        // fluid_densities is already at version 1 -> skipped; steam is v1 cached vs v2 -> fetched.
        assertEquals(listOf("saturated_steam_pt"), fetchedSlugs)
        assertEquals(2, tableDao.rows.size)
        assertEquals(2, tableDao.rows["saturated_steam_pt"]?.version)
    }

    @Test
    fun `observeFluidDensities decodes the cached rows JSON payload`() = runTest {
        val tableDao = FakeTableDao().apply {
            rows["fluid_densities"] = CachedReferenceTableEntity(
                slug = "fluid_densities",
                displayName = "Standard Fluid Densities",
                sourceStandard = "ASHRAE Fundamentals",
                version = 1,
                supportsInterpolation = false,
                minTempC = null,
                maxTempC = null,
                minPressureKpa = null,
                maxPressureKpa = null,
                rowsJson = """[{"id":"11111111-1111-4111-8111-111111111111","fluid_name":"Water (Fresh)","condition_label":"Liquid at 20 C","density_kg_m3":998.2,"specific_gravity":0.9982,"source_standard":"ASHRAE Fundamentals"}]""",
                cachedAtEpochMs = 1L,
            )
        }

        val cached: List<FluidDensityRowDto> =
            repository(apiWith(MockEngine { respond("{}", HttpStatusCode.OK) }), tableDao = tableDao)
                .observeFluidDensities()
                .first()

        assertEquals(1, cached.size)
        assertEquals(998.2, cached.first().densityKgM3, 0.0)
    }

    @Test
    fun `signOut clears the persisted session`() = runTest {
        val sessions = FakeSessionStorage(validSession())
        val repo = repository(apiWith(MockEngine { respond("{}", HttpStatusCode.OK) }), sessions = sessions)

        repo.signOut()

        assertNull(sessions.state.value)
    }

    private fun sampleRequest() = SolveRequestDto(
        module = "pressure_head",
        subFormula = "static_head",
        targetVariable = "P",
        outputUnit = "kPa",
        inputs = mapOf(
            "rho" to SolveInputParamDto(998.2, "kg/m^3"),
            "h" to SolveInputParamDto(10.0, "m"),
        ),
    )

    private fun validSession() = PersistedSession(
        accessToken = "access-1",
        refreshToken = "refresh-1",
        userEmail = "test@example.com",
    )

    private class FakeTableDao : CachedReferenceTableDao {
        val rows = linkedMapOf<String, CachedReferenceTableEntity>()
        override fun observeAll(): Flow<List<CachedReferenceTableEntity>> = flowOf(rows.values.toList())
        override fun observeBySlug(slug: String): Flow<CachedReferenceTableEntity?> = flowOf(rows[slug])
        override suspend fun getBySlug(slug: String): CachedReferenceTableEntity? = rows[slug]
        override suspend fun upsert(entity: CachedReferenceTableEntity) {
            rows[entity.slug] = entity
        }
    }

    private class FakeLogDao : LocalCalculationLogDao {
        val inserted = mutableListOf<LocalCalculationLogEntity>()
        override fun observeRecent(): Flow<List<LocalCalculationLogEntity>> =
            flowOf(inserted.sortedByDescending { it.createdAtEpochMs }.take(20))
        override suspend fun insert(entity: LocalCalculationLogEntity): Long {
            inserted += entity
            return inserted.size.toLong()
        }
        override suspend fun pruneBeyondTwenty() = Unit
    }

    private class FakeSessionStorage(initial: PersistedSession?) : SessionStorage {
        val state = MutableStateFlow(initial)
        override val sessionFlow: Flow<PersistedSession?> = state
        override suspend fun getCurrentSession(): PersistedSession? = state.value
        override suspend fun saveSession(accessToken: String, refreshToken: String, userEmail: String?) {
            state.value = PersistedSession(accessToken, refreshToken, userEmail)
        }
        override suspend fun clearSession() {
            state.value = null
        }
    }
}
