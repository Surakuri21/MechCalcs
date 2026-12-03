package com.scc.engicalc.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric 4.14.1 supports up to SDK 35; pin the test JVM to API 34 (Android 14)
// while the app compiles/targets SDK 36.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomCacheDaoTest {
    private lateinit var db: EngiCalcDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EngiCalcDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `insertAndPrune caps local_calculation_logs at 20 most recent rows`() = runTest {
        val dao = db.localCalculationLogDao()
        repeat(25) { index ->
            dao.insertAndPrune(
                LocalCalculationLogEntity(
                    moduleSlug = "pressure_head",
                    subFormulaSlug = "static_head",
                    titleLabel = "Run #$index",
                    summaryResult = "P = ${index * 10} kPa",
                    requestJson = "{}",
                    responseJson = "{}",
                    createdAtEpochMs = 1_000L + index,
                ),
            )
        }

        val logs = dao.observeRecent().first()
        assertEquals(20, logs.size)
        assertEquals("Run #24", logs.first().titleLabel)
        assertEquals("Run #5", logs.last().titleLabel)
    }

    @Test
    fun `cachedReferenceTableDao stores and retrieves cached table payload`() = runTest {
        val dao = db.cachedReferenceTableDao()
        dao.upsert(
            CachedReferenceTableEntity(
                slug = "fluid_densities",
                displayName = "Standard Fluid Densities",
                sourceStandard = "ASHRAE Fundamentals",
                version = 1,
                supportsInterpolation = false,
                minTempC = null,
                maxTempC = null,
                minPressureKpa = null,
                maxPressureKpa = null,
                rowsJson = """[{"fluid_name":"Water (Fresh)","density_kg_m3":998.2}]""",
                cachedAtEpochMs = 123456L,
            ),
        )

        val fetched = dao.getBySlug("fluid_densities")
        assertEquals("Standard Fluid Densities", fetched?.displayName)
        assertEquals(1, fetched?.version)
    }
}
