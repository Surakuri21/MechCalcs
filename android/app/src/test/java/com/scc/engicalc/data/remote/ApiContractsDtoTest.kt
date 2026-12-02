package com.scc.engicalc.data.remote

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ApiContractsDtoTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Test
    fun `SolveRequestDto serializes matching API-CONTRACTS v1 solve schema`() {
        val req = SolveRequestDto(
            module = "pressure_head",
            subFormula = "static_head",
            targetVariable = "P",
            outputUnit = "kPa",
            inputs = mapOf(
                "h" to SolveInputParamDto(value = 10.0, unit = "m"),
            ),
            injectedReference = InjectedReferenceDto(
                tableSlug = "fluid_densities",
                recordId = "11111111-1111-4111-8111-111111111111",
                parameterKey = "density_kg_m3",
            ),
        )

        val encoded = json.encodeToString(SolveRequestDto.serializer(), req)
        val decoded = json.decodeFromString(SolveRequestDto.serializer(), encoded)
        assertEquals("pressure_head", decoded.module)
        assertEquals("static_head", decoded.subFormula)
        assertEquals("P", decoded.targetVariable)
        assertEquals("kPa", decoded.outputUnit)
        assertEquals(10.0, decoded.inputs["h"]?.value ?: 0.0, 1e-9)
        assertEquals("density_kg_m3", decoded.injectedReference?.parameterKey)
    }

    @Test
    fun `SolveResponseDto deserializes server response with audit_trace and alternate_display`() {
        val raw = """
            {
              "status": "ok",
              "module": "pressure_head",
              "sub_formula": "static_head",
              "result": {
                "variable": "P",
                "value": 97.8899783,
                "unit": "kPa",
                "canonical_si": { "value": 97889.9783, "unit": "Pa" },
                "alternate_display": { "value": 14.19774, "unit": "psi" }
              },
              "audit_trace": {
                "governing_equation": "P = rho * g * h",
                "normalized_si_inputs": {
                  "rho": { "value": 998.2, "unit": "kg/m^3" },
                  "g": { "value": 9.80665, "unit": "m/s^2" },
                  "h": { "value": 10.0, "unit": "m" }
                },
                "injected_reference": {
                  "table_slug": "fluid_densities",
                  "record_id": "11111111-1111-4111-8111-111111111111",
                  "label": "Water (Fresh) (Liquid at 20°C, 1 atm: 998.2 kg/m³)",
                  "source_standard": "ASHRAE Fundamentals"
                }
              }
            }
        """.trimIndent()

        val dto = json.decodeFromString(SolveResponseDto.serializer(), raw)
        assertEquals("ok", dto.status)
        assertEquals(97.8899783, dto.result.value, 1e-6)
        assertEquals("psi", dto.result.alternateDisplay?.unit)
        assertEquals("P = rho * g * h", dto.auditTrace.governingEquation)
        assertNotNull(dto.auditTrace.injectedReference)
        assertEquals("ASHRAE Fundamentals", dto.auditTrace.injectedReference?.sourceStandard)
    }

    @Test
    fun `ApiErrorDto deserializes 422 physical constraint error`() {
        val raw = """
            {
              "status": "error",
              "error_code": "PHYSICAL_CONSTRAINT_VIOLATION",
              "message": "Fluid density (rho) must be strictly positive (> 0)."
            }
        """.trimIndent()

        val err = json.decodeFromString(ApiErrorDto.serializer(), raw)
        assertEquals("PHYSICAL_CONSTRAINT_VIOLATION", err.errorCode)
    }
}
