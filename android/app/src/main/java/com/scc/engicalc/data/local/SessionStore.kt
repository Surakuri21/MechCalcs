package com.scc.engicalc.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "engicalc_session")

data class PersistedSession(
    val accessToken: String,
    val refreshToken: String,
    val userEmail: String?,
)

/**
 * Persistence port for the Supabase session. [SessionStore] is the DataStore-backed
 * production adapter; tests substitute an in-memory implementation so repository
 * logic can be verified without an Android DataStore.
 */
interface SessionStorage {
    val sessionFlow: Flow<PersistedSession?>
    suspend fun getCurrentSession(): PersistedSession?
    suspend fun saveSession(accessToken: String, refreshToken: String, userEmail: String?)
    suspend fun clearSession()
}

class SessionStore(private val context: Context) : SessionStorage {
    private val keyAccessToken = stringPreferencesKey("access_token")
    private val keyRefreshToken = stringPreferencesKey("refresh_token")
    private val keyUserEmail = stringPreferencesKey("user_email")

    override val sessionFlow: Flow<PersistedSession?> = context.sessionDataStore.data.map { prefs ->
        val access = prefs[keyAccessToken]
        val refresh = prefs[keyRefreshToken]
        if (access.isNullOrBlank() || refresh.isNullOrBlank()) {
            null
        } else {
            PersistedSession(
                accessToken = access,
                refreshToken = refresh,
                userEmail = prefs[keyUserEmail],
            )
        }
    }

    override suspend fun getCurrentSession(): PersistedSession? = sessionFlow.first()

    override suspend fun saveSession(accessToken: String, refreshToken: String, userEmail: String?) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyAccessToken] = accessToken
            prefs[keyRefreshToken] = refreshToken
            if (userEmail != null) {
                prefs[keyUserEmail] = userEmail
            } else {
                prefs.remove(keyUserEmail)
            }
        }
    }

    override suspend fun clearSession() {
        context.sessionDataStore.edit { it.clear() }
    }
}
