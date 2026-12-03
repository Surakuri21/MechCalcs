package com.scc.engicalc.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class SolveInputParamDto(
    val value: Double,
    val unit: String,
)

@Serializable
data class InjectedReferenceDto(
    @SerialName("table_slug") val tableSlug: String,
    @SerialName("record_id") val recordId: String,
    @SerialName("parameter_key") val parameterKey: String,
)

@Serializable
data class SolveRequestDto(
    val module: String,
    @SerialName("sub_formula") val subFormula: String,
    @SerialName("target_variable") val targetVariable: String,
    @SerialName("output_unit") val outputUnit: String,
    val inputs: Map<String, SolveInputParamDto>,
    @SerialName("injected_reference") val injectedReference: InjectedReferenceDto? = null,
)

@Serializable
data class QuantityUnitDto(
    val value: Double,
    val unit: String,
)

@Serializable
data class SolveResultDto(
    val variable: String,
    val value: Double,
    val unit: String,
    @SerialName("canonical_si") val canonicalSi: QuantityUnitDto,
    @SerialName("alternate_display") val alternateDisplay: QuantityUnitDto? = null,
)

@Serializable
data class InjectedReferenceTraceDto(
    @SerialName("table_slug") val tableSlug: String,
    @SerialName("record_id") val recordId: String,
    val label: String,
    @SerialName("source_standard") val sourceStandard: String,
)

@Serializable
data class SolveAuditTraceDto(
    @SerialName("governing_equation") val governingEquation: String,
    @SerialName("normalized_si_inputs") val normalizedSiInputs: Map<String, QuantityUnitDto>,
    @SerialName("injected_reference") val injectedReference: InjectedReferenceTraceDto? = null,
)

@Serializable
data class SolveResponseDto(
    val status: String,
    val module: String,
    @SerialName("sub_formula") val subFormula: String,
    val result: SolveResultDto,
    @SerialName("audit_trace") val auditTrace: SolveAuditTraceDto,
)

@Serializable
data class BoundsDto(
    val min: Double,
    val max: Double,
    val unit: String,
)

@Serializable
data class ApiErrorDto(
    val status: String = "error",
    @SerialName("error_code") val errorCode: String,
    val message: String,
    val bounds: BoundsDto? = null,
)

@Serializable
data class DatasetMetadataDto(
    val slug: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("category_number") val categoryNumber: Int,
    @SerialName("linked_module") val linkedModule: String? = null,
    @SerialName("source_standard") val sourceStandard: String,
    val version: Int,
    @SerialName("supports_interpolation") val supportsInterpolation: Boolean,
    @SerialName("min_temp_c") val minTempC: Double? = null,
    @SerialName("max_temp_c") val maxTempC: Double? = null,
    @SerialName("min_pressure_kpa") val minPressureKpa: Double? = null,
    @SerialName("max_pressure_kpa") val maxPressureKpa: Double? = null,
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class FluidDensityRowDto(
    val id: String,
    @SerialName("fluid_name") val fluidName: String,
    @SerialName("condition_label") val conditionLabel: String,
    @SerialName("density_kg_m3") val densityKgM3: Double,
    @SerialName("specific_gravity") val specificGravity: Double,
    @SerialName("source_standard") val sourceStandard: String,
)

@Serializable
data class TableDetailRawResponseDto(
    val metadata: DatasetMetadataDto,
    val rows: List<JsonObject>,
)

@Serializable
data class SupabaseIdTokenRequestDto(
    val provider: String = "google",
    @SerialName("id_token") val idToken: String,
)

@Serializable
data class SupabaseRefreshTokenRequestDto(
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
data class SupabaseUserDto(
    val id: String,
    val email: String? = null,
)

@Serializable
data class SupabaseAuthSessionDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: Long = 3600,
    val user: SupabaseUserDto? = null,
)

@Serializable
data class InterpolateRequestDto(
    @SerialName("table_slug") val tableSlug: String,
    @SerialName("refrigerant_code") val refrigerantCode: String? = null,
    @SerialName("known_axis") val knownAxis: String,
    @SerialName("input_value") val inputValue: Double,
    @SerialName("input_unit") val inputUnit: String,
    @SerialName("output_unit") val outputUnit: String,
)

@Serializable
data class InterpolateResultDto(
    @SerialName("target_axis") val targetAxis: String,
    val value: Double,
    val unit: String,
    @SerialName("canonical_si") val canonicalSi: QuantityUnitDto,
)

@Serializable
data class InterpolationBoundingRowDto(
    @SerialName("temp_c") val tempC: Double,
    @SerialName("pressure_kpa") val pressureKpa: Double,
)

@Serializable
data class InterpolationBoundingRowsDto(
    val lower: InterpolationBoundingRowDto,
    val upper: InterpolationBoundingRowDto,
)

@Serializable
data class InterpolationBoundsMetadataDto(
    @SerialName("min_temp_c") val minTempC: Double? = null,
    @SerialName("max_temp_c") val maxTempC: Double? = null,
    @SerialName("min_pressure_kpa") val minPressureKpa: Double? = null,
    @SerialName("max_pressure_kpa") val maxPressureKpa: Double? = null,
    @SerialName("source_standard") val sourceStandard: String,
)

@Serializable
data class InterpolateResponseDto(
    val status: String,
    @SerialName("table_slug") val tableSlug: String,
    @SerialName("interpolation_method") val interpolationMethod: String,
    @SerialName("is_exact_table_hit") val isExactTableHit: Boolean,
    val result: InterpolateResultDto,
    @SerialName("bounding_rows") val boundingRows: InterpolationBoundingRowsDto,
    @SerialName("bounds_metadata") val boundsMetadata: InterpolationBoundsMetadataDto,
)
