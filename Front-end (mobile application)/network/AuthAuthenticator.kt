package com.hyper.medapp.network

import com.hyper.medapp.data.TokenManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

class AuthAuthenticator(
    private val tokenManager: TokenManager
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        if (responseCount(response) >= 3) {
            return null
        }

        val refreshToken = tokenManager.getRefreshTokenSync() ?: return null

        return synchronized(this) {
            val newToken = runBlocking {
                tokenManager.accessToken.first()
            }

            val currentAuthHeader = response.request.header("Authorization")
            if (currentAuthHeader != null && currentAuthHeader != "Bearer $newToken") {
                return@synchronized response.request.newBuilder()
                    .header("Authorization", "Bearer $newToken")
                    .build()
            }

            val updatedTokenResponse = getNewToken(refreshToken)

            if (updatedTokenResponse != null) {

                val currentName = runBlocking {
                    tokenManager.accountName.first()
                } ?: ""

                tokenManager.saveTokensSync(
                    updatedTokenResponse.access_token,
                    updatedTokenResponse.refresh_token,
                    currentName
                )

                response.request.newBuilder()
                    .header("Authorization", "Bearer ${updatedTokenResponse.access_token}")
                    .build()
            } else {
                null
            }
        }
    }

    private fun getNewToken(refreshToken: String): AuthResponse? {
        return try {
            runBlocking {
                RetrofitInstance.auth.refresh(RefreshRequest(refreshToken))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun responseCount(response: Response): Int {
        var result = 1
        var prior = response.priorResponse
        while (prior != null) {
            result++
            prior = prior.priorResponse
        }
        return result
    }
}