package com.itpens.kiossku.data.api

import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.data.model.auth.UserType
import com.itpens.kiossku.di.PlainAuthClient
import com.itpens.kiossku.domain.SessionManager
import com.itpens.kiossku.domain.model.AuthState
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin orchestrator for token acquisition:
 *
 * - USER token refresh with retry/backoff (single-flight via [profileRefreshMutex]).
 * - Guest refresh delegation to [GuestTokenFetcher].
 * - Entry point used by [AuthHeaderInterceptor] and [TokenAuthenticator].
 *
 * USER refresh failure policy:
 * - [RefreshResult.Fatal] (401/400/4xx) -> logout + redirect to login.
 * - [RefreshResult.RetryableExhausted] (IOException/5xx/429) -> return null
 *   WITHOUT logout; the request continues without a header and the screen shows an error.
 *
 * Guests never trigger a logout / global redirect.
 *
 * Uses an AuthApi built without the interceptor ([PlainAuthClient]) so
 * refresh does not go through AuthHeaderInterceptor (avoiding recursive
 * refresh) or TokenAuthenticator.
 */
@Singleton
class TokenRefresher @Inject constructor(
    @param:PlainAuthClient private val plainAuthApi : AuthApi,
    private val sessionManager : SessionManager,
    private val tokenValidityChecker : TokenValidityChecker,
    private val guestTokenFetcher : GuestTokenFetcher,
) {
    private val profileRefreshMutex = Mutex()

    /**
     * Returns an access token that is still valid for the session type.
     * If there is no stored token -> null without refreshing.
     */
    suspend fun getValidToken() : String? {
        val stored = sessionManager.getStoredAuthToken() ?: return null

        return when (stored.userType) {
            UserType.USER -> {
                if (tokenValidityChecker.isValid(stored)) {
                    stored.token.accessToken
                        .takeIf { sessionManager.authState.value == AuthState.Authenticated }
                } else {
                    refreshProfileTokenWithRetry()
                }
            }
            UserType.GUEST -> {
                if (tokenValidityChecker.isValid(stored)) {
                    stored.token.accessToken
                        .takeIf { sessionManager.authState.value == AuthState.Guest }
                } else {
                    refreshGuestTokenWithRetry()
                }
            }
        }
    }

    /**
     * Forces a profile refresh even if the stored token still looks valid.
     * Used by TokenAuthenticator when the server rejects the token with 401.
     */
    suspend fun forceRefresh() : String? =
        profileRefreshMutex.withLock {
            if (sessionManager.authState.value != AuthState.Authenticated)
                return null

            handleProfileRefreshResult(performRefreshWithRetry())
        }

    /**
     * Used by TokenAuthenticator when a guest receives 401.
     * Does not check local validity, bypasses the cooldown, and never
     * calls onLoggedOut().
     */
    suspend fun forceGuestRefresh() : String? {
        if (sessionManager.authState.value != AuthState.Guest)
            return null

        return when (val result = guestTokenFetcher.fetch(ignoreCooldown = true)) {
            is GuestFetchResult.Success -> {
                if (sessionManager.authState.value != AuthState.Guest)
                    return null

                sessionManager.onGuestTokenRefreshed(result.tokenData)
                result.tokenData.accessToken
            }
            else -> null
        }
    }

    private fun getValidStoredProfileToken() : String? {
        val stored = sessionManager.getStoredAuthToken() ?: return null
        if (stored.userType != UserType.USER) return null
        if (sessionManager.authState.value != AuthState.Authenticated) return null
        if (!tokenValidityChecker.isValid(stored)) return null

        return stored.token.accessToken
    }

    private fun getValidStoredGuestToken() : String? {
        val stored = sessionManager.getStoredAuthToken() ?: return null
        if (stored.userType != UserType.GUEST) return null
        if (sessionManager.authState.value != AuthState.Guest) return null
        if (!tokenValidityChecker.isValid(stored)) return null

        return stored.token.accessToken
    }

    private suspend fun refreshProfileTokenWithRetry() : String? =
        profileRefreshMutex.withLock {
            // While waiting for the lock, another request may have already refreshed successfully.
            getValidStoredProfileToken()?.let { return it }

            handleProfileRefreshResult(performRefreshWithRetry())
        }

    private suspend fun refreshGuestTokenWithRetry() : String? {
        val result = guestTokenFetcher.fetch(
            ignoreCooldown = false,
            isTokenAlreadyValid = { getValidStoredGuestToken() != null },
        )

        return when (result) {
            is GuestFetchResult.Success -> {
                if (sessionManager.authState.value != AuthState.Guest)
                    return null

                sessionManager.onGuestTokenRefreshed(result.tokenData)
                result.tokenData.accessToken
            }
            GuestFetchResult.AlreadyValid ->
                getValidStoredGuestToken()
            GuestFetchResult.Cooldown,
            GuestFetchResult.RetryableExhausted,
            GuestFetchResult.Fatal ->
                null
        }
    }

    private fun handleProfileRefreshResult(result : RefreshResult) : String? =
        when (result) {
            is RefreshResult.Success -> {
                if (sessionManager.authState.value != AuthState.Authenticated) {
                    null
                } else {
                    sessionManager.onTokenRefreshed(result.tokenData)
                    result.tokenData.accessToken
                }
            }
            RefreshResult.Fatal -> {
                sessionManager.onLoggedOut()
                null
            }
            RefreshResult.RetryableExhausted -> null
        }

    private suspend fun performRefreshWithRetry() : RefreshResult {
        var backoffMillis = INITIAL_BACKOFF_MILLIS

        repeat(MAX_ATTEMPTS) { attempt ->
            when (val outcome = attemptRefresh()) {
                is RefreshOutcome.Success -> return RefreshResult.Success(outcome.tokenData)
                RefreshOutcome.Fatal -> return RefreshResult.Fatal
                RefreshOutcome.Retryable ->
                    if (attempt < MAX_ATTEMPTS - 1)
                        delay(backoffMillis.also { backoffMillis *= 2 })
            }
        }

        // Retries exhausted without a fatal failure: the session is STILL considered valid,
        // the user must not be logged out while offline.
        return RefreshResult.RetryableExhausted
    }

    private suspend fun attemptRefresh() : RefreshOutcome =
        try {
            val response = plainAuthApi.refreshToken()

            when {
                response.isSuccessful -> {
                    val tokenResponse = response.body()?.data

                    if (tokenResponse == null)
                        RefreshOutcome.Retryable
                    else
                        RefreshOutcome.Success(
                            TokenData(
                                accessToken = tokenResponse.token,
                                refreshToken = tokenResponse.refreshToken
                            )
                        )
                }
                response.code() == 429 ||
                response.code() >= 500 ->
                    // Temporary server issue / rate limit; worth retrying
                    RefreshOutcome.Retryable

                else ->
                    // Invalid refresh token / client error; retrying is pointless
                    RefreshOutcome.Fatal
            }
        } catch (_ : IOException) {
            // Network issue; worth retrying
            RefreshOutcome.Retryable
        } catch (_ : Exception) {
            RefreshOutcome.Fatal
        }

    private sealed interface RefreshResult {
        data class Success(val tokenData : TokenData) : RefreshResult
        object RetryableExhausted : RefreshResult
        object Fatal : RefreshResult
    }

    private sealed interface RefreshOutcome {
        data class Success(val tokenData : TokenData) : RefreshOutcome
        object Retryable : RefreshOutcome
        object Fatal : RefreshOutcome
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
        const val INITIAL_BACKOFF_MILLIS = 500L
    }
}
