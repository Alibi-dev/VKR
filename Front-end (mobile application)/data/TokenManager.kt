package com.hyper.medapp.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

object TokenKeys {
    val ACCESS = stringPreferencesKey("access_token")
    val REFRESH = stringPreferencesKey("refresh_token")
    val ACCOUNT = stringPreferencesKey("username")
}

val Context.dataStore by preferencesDataStore(name = "tokens")

class TokenManager(private val context: Context) {
    suspend fun saveTokens(access: String, refresh: String, username: String) {
        context.dataStore.edit { prefs ->
            prefs[TokenKeys.ACCESS] = access
            prefs[TokenKeys.REFRESH] = refresh
            prefs[TokenKeys.ACCOUNT] = username
        }
    }

    val accessToken: Flow<String?> = context.dataStore.data.map { it[TokenKeys.ACCESS] }
    val refreshToken: Flow<String?> = context.dataStore.data.map { it[TokenKeys.REFRESH] }
    val accountName: Flow<String?> = context.dataStore.data.map { it[TokenKeys.ACCOUNT] }


    suspend fun clearTokens() {
        context.dataStore.edit {
            it.remove(TokenKeys.ACCESS)
            it.remove(TokenKeys.REFRESH)
            it.remove(TokenKeys.ACCOUNT)
        }
    }

    fun getRefreshTokenSync(): String? {
        return runBlocking {
            refreshToken.first()
        }
    }

    fun saveTokensSync(accessToken: String, refreshToken: String, username: String) {
        runBlocking {
            saveTokens(accessToken, refreshToken, username)
        }
    }
}