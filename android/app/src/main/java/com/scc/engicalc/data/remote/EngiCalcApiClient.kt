package com.scc.engicalc.data.remote

import com.scc.engicalc.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class EngiCalcApiException(
    val httpStatus: Int,
    val errorCode: String,
    override val message: String,
) : Exception(message)

class EngiCalcApiClient(
    private val baseUrl: String = BuildConfig.SUPABASE_URL.trimEnd('/'),
    private val anonKey: String = BuildConfig.SUPABASE_ANON_KEY,
    engine: HttpClientEngine? = null,
) {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val client: HttpClient = run {
        val config: HttpClientConfig<*>.() -> Unit = {
            install(ContentNegotiation) {
                json(this@EngiCalcApiClient.json)
            }
        }
        if (engine != null) HttpClient(engine, config) else HttpClient(OkHttp, config)
    }

    private fun requireConfigured() {
        if (baseUrl.isBlank() || anonKey.isBlank()) {
            throw EngiCalcApiException(
                httpStatus = 0,
                errorCode = "MISSING_CONFIG",
                message = "Configure SUPABASE_URL and SUPABASE_ANON_KEY in android/local.properties.",
            )
        }
    }

    suspend fun signInWithGoogleIdToken(idToken: String): SupabaseAuthSessionDto {
        requireConfigured()
        val response = client.post("$baseUrl/auth/v1/token") {
            parameter("grant_type", "id_token")
            header("apikey", anonKey)
            contentType(ContentType.Application.Json)
            setBody(SupabaseIdTokenRequestDto(idToken = idToken))
        }
        return parseOrThrow(response)
    }

    suspend fun refreshSession(refreshToken: String): SupabaseAuthSessionDto {
        requireConfigured()
        val response = client.post("$baseUrl/auth/v1/token") {
            parameter("grant_type", "refresh_token")
            header("apikey", anonKey)
            contentType(ContentType.Application.Json)
            setBody(SupabaseRefreshTokenRequestDto(refreshToken = refreshToken))
        }
        return parseOrThrow(response)
    }

    suspend fun getTablesManifest(accessToken: String): List<DatasetMetadataDto> {
        requireConfigured()
        val response = client.get("$baseUrl/functions/v1/tables/manifest") {
            header("apikey", anonKey)
            header(HttpHeaders.Authorization, "Bearer $accessToken")
        }
        return parseOrThrow(response)
    }

    suspend fun getTableBySlug(
        accessToken: String,
        slug: String,
        unitSystem: String = "si",
    ): TableDetailRawResponseDto {
        requireConfigured()
        val response = client.get("$baseUrl/functions/v1/tables/$slug") {
            parameter("unit_system", unitSystem)
            header("apikey", anonKey)
            header(HttpHeaders.Authorization, "Bearer $accessToken")
        }
        return parseOrThrow(response)
    }

    suspend fun solve(
        accessToken: String,
        request: SolveRequestDto,
    ): SolveResponseDto {
        requireConfigured()
        val response = client.post("$baseUrl/functions/v1/solve") {
            header("apikey", anonKey)
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        return parseOrThrow(response)
    }

    suspend fun interpolate(
        accessToken: String,
        request: InterpolateRequestDto,
    ): InterpolateResponseDto {
        requireConfigured()
        val response = client.post("$baseUrl/functions/v1/interpolate") {
            header("apikey", anonKey)
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        return parseOrThrow(response)
    }

    private suspend inline fun <reified T> parseOrThrow(response: HttpResponse): T {
        if (response.status.isSuccess()) {
            return response.body()
        }
        val raw = response.bodyAsText()
        val parsedError = runCatching {
            json.decodeFromString(ApiErrorDto.serializer(), raw)
        }.getOrNull()
        throw EngiCalcApiException(
            httpStatus = response.status.value,
            errorCode = parsedError?.errorCode ?: "HTTP_${response.status.value}",
            message = parsedError?.message ?: raw.ifBlank { "Request failed (${response.status.value})" },
        )
    }
}
