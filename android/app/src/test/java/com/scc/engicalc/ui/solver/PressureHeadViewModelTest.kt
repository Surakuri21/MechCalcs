package com.scc.engicalc.ui.solver

import com.scc.engicalc.data.remote.FluidDensityRowDto
import com.scc.engicalc.data.remote.QuantityUnitDto
import com.scc.engicalc.data.remote.SolveAuditTraceDto
import com.scc.engicalc.data.remote.SolveRequestDto
import com.scc.engicalc.data.remote.SolveResponseDto
import com.scc.engicalc.data.remote.SolveResultDto
import com.scc.engicalc.domain.EngiCalcRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PressureHeadViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    /**
     * `uiState` is built with `stateIn(..., SharingStarted.WhileSubscribed(...))`.
     * WhileSubscribed never starts the upstream `combine` until an active subscriber
     * exists, so `uiState.value` stays frozen at the construction-time initial value
     * unless something is collecting. Collect on an UnconfinedTestDispatcher to
     * subscribe eagerly; the job lives in the test's backgroundScope so runTest
     * cancels it automatically at the end of each test.
     */
    private fun TestScope.observeUiState(vm: PressureHeadViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect { /* keep the WhileSubscribed upstream hot */ }
        }
    }

    @Test
    fun `offline connectivity disables Calculate while preserving inputs`() = runTest {
        val onlineFlow = MutableStateFlow(true)
        val vm = PressureHeadViewModel(
            repository = FakeSolverRepository(),
            isOnline = onlineFlow,
        )
        observeUiState(vm)

        vm.onHeightChanged("10.0")
        advanceUntilIdle()
        val initialState = vm.uiState.value
        assertTrue(initialState.canCalculate)

        onlineFlow.value = false
        advanceUntilIdle()
        val offlineState = vm.uiState.value
        assertFalse(offlineState.isOnline)
        assertFalse(offlineState.canCalculate)
        assertEquals("10.0", offlineState.heightInput)
    }

    @Test
    fun `selecting target rho clears and disables fluid picker and manual rho`() = runTest {
        val vm = PressureHeadViewModel(
            repository = FakeSolverRepository(),
            isOnline = MutableStateFlow(true),
        )
        observeUiState(vm)

        val water = FluidDensityRowDto(
            id = "11111111-1111-4111-8111-111111111111",
            fluidName = "Water (Fresh)",
            conditionLabel = "Liquid at 20°C, 1 atm",
            densityKgM3 = 998.2,
            specificGravity = 0.9982,
            sourceStandard = "ASHRAE Fundamentals",
        )
        vm.onFluidSelected(water)
        advanceUntilIdle()
        val afterFluidSelect = vm.uiState.value
        assertNotNull(afterFluidSelect.selectedFluid)

        vm.onTargetVariableSelected("rho")
        advanceUntilIdle()
        val afterTargetSelect = vm.uiState.value
        assertNull(afterTargetSelect.selectedFluid)
        assertEquals("kg/m^3", afterTargetSelect.outputUnit)
    }

    @Test
    fun `calculate executes server solve and stores response`() = runTest {
        val repo = FakeSolverRepository()
        val vm = PressureHeadViewModel(
            repository = repo,
            isOnline = MutableStateFlow(true),
        )
        observeUiState(vm)

        vm.onDensityChanged("998.2")
        vm.onHeightChanged("10.0")
        advanceUntilIdle()
        vm.calculate()
        advanceUntilIdle()

        val finalState = vm.uiState.value
        assertNotNull(finalState.lastResponse)
        assertEquals(97.89, finalState.lastResponse?.result?.value ?: 0.0, 0.01)
        assertEquals(1, repo.savedCount)
    }

    private class FakeSolverRepository : EngiCalcRepository {
        var savedCount = 0
        private val fluidDensities = MutableStateFlow(
            listOf(
                FluidDensityRowDto(
                    id = "11111111-1111-4111-8111-111111111111",
                    fluidName = "Water (Fresh)",
                    conditionLabel = "Liquid at 20°C, 1 atm",
                    densityKgM3 = 998.2,
                    specificGravity = 0.9982,
                    sourceStandard = "ASHRAE Fundamentals",
                ),
            ),
        )

        override fun observeFluidDensities(): Flow<List<FluidDensityRowDto>> = fluidDensities

        override suspend fun refreshFluidDensitiesIfOnline() = Unit

        override suspend fun solvePressureHead(request: SolveRequestDto): Result<SolveResponseDto> {
            savedCount += 1
            return Result.success(
                SolveResponseDto(
                    status = "ok",
                    module = "pressure_head",
                    subFormula = request.subFormula,
                    result = SolveResultDto(
                        variable = request.targetVariable,
                        value = 97.89,
                        unit = request.outputUnit,
                        canonicalSi = QuantityUnitDto(97890.0, "Pa"),
                        alternateDisplay = QuantityUnitDto(14.198, "psi"),
                    ),
                    auditTrace = SolveAuditTraceDto(
                        governingEquation = "P = rho * g * h",
                        normalizedSiInputs = emptyMap(),
                    ),
                ),
            )
        }
    }
}
