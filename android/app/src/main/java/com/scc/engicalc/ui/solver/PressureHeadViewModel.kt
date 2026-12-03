package com.scc.engicalc.ui.solver

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scc.engicalc.data.remote.FluidDensityRowDto
import com.scc.engicalc.data.remote.InjectedReferenceDto
import com.scc.engicalc.data.remote.SolveInputParamDto
import com.scc.engicalc.data.remote.SolveRequestDto
import com.scc.engicalc.data.remote.SolveResponseDto
import com.scc.engicalc.domain.EngiCalcRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PressureSubFormula(val slug: String, val label: String) {
    UNIT_SCALE("unit_scale", "Unit Scale"),
    STATIC_HEAD("static_head", "Static Head (P = ρgh)"),
}

data class PressureHeadUiState(
    val subFormula: PressureSubFormula = PressureSubFormula.STATIC_HEAD,
    val targetVariable: String = "P",
    val pressureInput: String = "",
    val pressureUnit: String = "kPa",
    val densityInput: String = "",
    val densityUnit: String = "kg/m^3",
    val heightInput: String = "",
    val heightUnit: String = "m",
    val outputUnit: String = "kPa",
    val selectedFluid: FluidDensityRowDto? = null,
    val fluidCatalog: List<FluidDensityRowDto> = emptyList(),
    val isOnline: Boolean = true,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val lastResponse: SolveResponseDto? = null,
) {
    val canCalculate: Boolean
        get() = isOnline && !isLoading
}

class PressureHeadViewModel(
    private val repository: EngiCalcRepository,
    isOnline: StateFlow<Boolean>,
) : ViewModel() {

    private val localState = MutableStateFlow(PressureHeadUiState(isOnline = isOnline.value))

    val uiState: StateFlow<PressureHeadUiState> = combine(
        localState,
        repository.observeFluidDensities(),
        isOnline,
    ) { state, fluids, online ->
        state.copy(
            fluidCatalog = fluids,
            isOnline = online,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = localState.value,
    )

    init {
        viewModelScope.launch {
            repository.refreshFluidDensitiesIfOnline()
        }
    }

    fun onSubFormulaSelected(subFormula: PressureSubFormula) {
        val current = localState.value
        val nextTarget = if (subFormula == PressureSubFormula.UNIT_SCALE) "P" else current.targetVariable
        val nextOut = defaultUnitForTarget(nextTarget)
        localState.value = current.copy(
            subFormula = subFormula,
            targetVariable = nextTarget,
            outputUnit = nextOut,
            selectedFluid = if (subFormula == PressureSubFormula.UNIT_SCALE) null else current.selectedFluid,
            errorMessage = null,
            lastResponse = null,
        )
    }

    fun onTargetVariableSelected(target: String) {
        val current = localState.value
        localState.value = current.copy(
            targetVariable = target,
            outputUnit = defaultUnitForTarget(target),
            selectedFluid = if (target == "rho") null else current.selectedFluid,
            densityInput = if (target == "rho") "" else current.densityInput,
            errorMessage = null,
        )
    }

    fun onPressureChanged(value: String) {
        localState.value = localState.value.copy(pressureInput = value, errorMessage = null)
    }

    fun onPressureUnitChanged(unit: String) {
        localState.value = localState.value.copy(pressureUnit = unit, errorMessage = null)
    }

    fun onDensityChanged(value: String) {
        localState.value = localState.value.copy(
            densityInput = value,
            selectedFluid = null,
            errorMessage = null,
        )
    }

    fun onDensityUnitChanged(unit: String) {
        localState.value = localState.value.copy(densityUnit = unit, errorMessage = null)
    }

    fun onHeightChanged(value: String) {
        localState.value = localState.value.copy(heightInput = value, errorMessage = null)
    }

    fun onHeightUnitChanged(unit: String) {
        localState.value = localState.value.copy(heightUnit = unit, errorMessage = null)
    }

    fun onOutputUnitChanged(unit: String) {
        localState.value = localState.value.copy(outputUnit = unit, errorMessage = null)
    }

    fun onFluidSelected(fluid: FluidDensityRowDto) {
        localState.value = localState.value.copy(
            selectedFluid = fluid,
            densityInput = "",
            errorMessage = null,
        )
    }

    fun onClearSelectedFluid() {
        localState.value = localState.value.copy(selectedFluid = null, errorMessage = null)
    }

    fun calculate() {
        val state = uiState.value
        if (!state.isOnline) {
            localState.value = state.copy(errorMessage = "Internet required for verified server computation.")
            return
        }

        val request = buildRequest(state) ?: return
        localState.value = state.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            val result = repository.solvePressureHead(request)
            localState.value = localState.value.copy(
                isLoading = false,
                lastResponse = result.getOrNull(),
                errorMessage = result.exceptionOrNull()?.message,
            )
        }
    }

    private fun buildRequest(state: PressureHeadUiState): SolveRequestDto? {
        if (state.subFormula == PressureSubFormula.UNIT_SCALE) {
            val pVal = state.pressureInput.toDoubleOrNull()
            if (pVal == null) {
                localState.value = state.copy(errorMessage = "Enter a valid numeric pressure.")
                return null
            }
            return SolveRequestDto(
                module = "pressure_head",
                subFormula = "unit_scale",
                targetVariable = "P",
                outputUnit = state.outputUnit,
                inputs = mapOf("P" to SolveInputParamDto(pVal, state.pressureUnit)),
            )
        }

        val inputs = mutableMapOf<String, SolveInputParamDto>()
        var injectedRef: InjectedReferenceDto? = null

        if (state.targetVariable != "P") {
            val pVal = state.pressureInput.toDoubleOrNull()
            if (pVal == null) {
                localState.value = state.copy(errorMessage = "Enter a valid numeric pressure (P).")
                return null
            }
            inputs["P"] = SolveInputParamDto(pVal, state.pressureUnit)
        }

        if (state.targetVariable != "rho") {
            val fluid = state.selectedFluid
            if (fluid != null) {
                injectedRef = InjectedReferenceDto(
                    tableSlug = "fluid_densities",
                    recordId = fluid.id,
                    parameterKey = "density_kg_m3",
                )
            } else {
                val rhoVal = state.densityInput.toDoubleOrNull()
                if (rhoVal == null) {
                    localState.value = state.copy(errorMessage = "Enter fluid density (ρ) or select a fluid from the table.")
                    return null
                }
                inputs["rho"] = SolveInputParamDto(rhoVal, state.densityUnit)
            }
        }

        if (state.targetVariable != "h") {
            val hVal = state.heightInput.toDoubleOrNull()
            if (hVal == null) {
                localState.value = state.copy(errorMessage = "Enter a valid numeric head (h).")
                return null
            }
            inputs["h"] = SolveInputParamDto(hVal, state.heightUnit)
        }

        return SolveRequestDto(
            module = "pressure_head",
            subFormula = "static_head",
            targetVariable = state.targetVariable,
            outputUnit = state.outputUnit,
            inputs = inputs,
            injectedReference = injectedRef,
        )
    }

    companion object {
        val PRESSURE_UNITS = listOf("Pa", "kPa", "MPa", "bar", "psi", "atm", "mmHg", "inH2O")
        val LENGTH_UNITS = listOf("m", "mm", "cm", "km", "ft", "in")
        val DENSITY_UNITS = listOf("kg/m^3", "g/cm^3", "lb/ft^3", "sg")

        fun unitsForTarget(target: String): List<String> = when (target) {
            "h" -> LENGTH_UNITS
            "rho" -> DENSITY_UNITS
            else -> PRESSURE_UNITS
        }

        private fun defaultUnitForTarget(target: String): String = when (target) {
            "h" -> "m"
            "rho" -> "kg/m^3"
            else -> "kPa"
        }
    }
}
