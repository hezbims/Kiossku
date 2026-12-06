package com.itpens.kiossku.data.api

import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.di.PlainAuthClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface GuestFetchResult {
    data class Success(val tokenData : TokenData) : GuestFetchResult
    object AlreadyValid : GuestFetchResult
    object Cooldown : GuestFetchResult
    object RetryableExhausted : GuestFetchResult
    object Fatal : GuestFetchResult
}

/**
 * Owns the entire guest fetch cycle: single-flight, retry/backoff, cooldown,
 * and result classification.
 *
 * It does not write to SessionManager and never calls onLoggedOut().
 * The guest endpoint only goes through the plain client ([PlainAuthClient]) so
 * there is no interceptor -> getValidToken -> guest fetch -> interceptor recursion.
 */
@Singleton
class GuestTokenFetcher @Inject constructor(
    @param:PlainAuthClient private val plainAuthApi : AuthApi,
) {
    private val guestFetchMutex = Mutex()

    @Volatile
    private var lastGuestFetchFailureAtMillis = 0L

    /**
     * @param ignoreCooldown true for a forced refresh (explicit 401).
     * @param isTokenAlreadyValid called inside the mutex so single-flight
     *        still respects a token that another request has just refreshed.
     * @param nowMillis injectable for cooldown tests (defaults to system time).
     */
    suspend fun fetch(
        ignoreCooldown : Boolean = false,
        isTokenAlreadyValid : () -> Boolean = { false },
        nowMillis : Long = System.currentTimeMillis(),
    ) : GuestFetchResult =
        guestFetchMutex.withLock {
            if (isTokenAlreadyValid())
                return GuestFetchResult.AlreadyValid

            if (!ignoreCooldown && isInCooldown(nowMillis))
                return GuestFetchResult.Cooldown

            performFetchWithRetry(nowMillis)
        }

    private fun isInCooldown(nowMillis : Long) : Boolean =
        lastGuestFetchFailureAtMillis != 0L &&
            nowMillis - lastGuestFetchFailureAtMillis <
            GUEST_FETCH_COOLDOWN_MILLIS

    private suspend fun performFetchWithRetry(nowMillis : Long) : GuestFetchResult {
        var backoffMillis = INITIAL_BACKOFF_MILLIS

        repeat(MAX_ATTEMPTS) { attempt ->
            when (val outcome = attemptFetch()) {
                is FetchOutcome.Success -> {
                    lastGuestFetchFailureAtMillis = 0L
                    return GuestFetchResult.Success(outcome.tokenData)
                }
                FetchOutcome.Fatal -> {
                    lastGuestFetchFailureAtMillis = nowMillis
                    return GuestFetchResult.Fatal
                }
                FetchOutcome.Retryable ->
                    if (attempt < MAX_ATTEMPTS - 1)
                        delay(backoffMillis.also { backoffMillis *= 2 })
            }
        }

        lastGuestFetchFailureAtMillis = nowMillis
        return GuestFetchResult.RetryableExhausted
    }

    private suspend fun attemptFetch() : FetchOutcome =
        try {
            val response = plainAuthApi.guest()

            if (response.isSuccessful) {
                val token = response.body()?.data?.token

                if (token.isNullOrBlank())
                    FetchOutcome.Retryable
                else
                    FetchOutcome.Success(
                        TokenData(
                            accessToken = token,
                            refreshToken = null,
                        )
                    )
            } else {
                when {
                    response.code() == 429 ||
                    response.code() >= 500 ->
                        FetchOutcome.Retryable

                    else ->
                        // Other 4xx (401/400/403/404, etc.): retrying is pointless
                        FetchOutcome.Fatal
                }
            }
        } catch (_ : IOException) {
            // Includes timeouts; worth retrying
            FetchOutcome.Retryable
        } catch (_ : Exception) {
            FetchOutcome.Fatal
        }

    private sealed interface FetchOutcome {
        data class Success(val tokenData : TokenData) : FetchOutcome
        object Retryable : FetchOutcome
        object Fatal : FetchOutcome
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
        const val INITIAL_BACKOFF_MILLIS = 500L
        const val GUEST_FETCH_COOLDOWN_MILLIS = 10_000L
    }
}
