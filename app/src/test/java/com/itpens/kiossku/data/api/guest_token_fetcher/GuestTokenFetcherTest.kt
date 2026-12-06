@file:OptIn(ExperimentalCoroutinesApi::class)

package com.itpens.kiossku.data.api.guest_token_fetcher

import com.itpens.kiossku.data.api.AuthApi
import com.itpens.kiossku.data.api.GuestFetchResult
import com.itpens.kiossku.data.api.GuestTokenFetcher
import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.data.model.guest.GuestTokenData
import com.itpens.kiossku.data.model.guest.GuestTokenResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import retrofit2.Response
import java.io.IOException

@DisplayName("GuestTokenFetcher")
class GuestTokenFetcherTest {

    private lateinit var plainAuthApi : AuthApi
    private lateinit var sut : GuestTokenFetcher

    private val nowMillis = 1_700_000_000_000L

    @BeforeEach
    fun setup() {
        plainAuthApi = mockk()
        sut = GuestTokenFetcher(plainAuthApi)
    }

    private fun successResponse(token : String = "guestToken") =
        Response.success(
            GuestTokenResponse(
                data = GuestTokenData(token = token)
            )
        )

    private fun errorResponse(statusCode : Int) =
        Response.error<GuestTokenResponse>(
            statusCode,
            """{"message":"error"}""".toResponseBody("application/json".toMediaType())
        )

    @Test
    @DisplayName("When the API returns a token then the fetch succeeds")
    fun returnsSuccessWhenApiReturnsToken() = runTest {
        coEvery { plainAuthApi.guest() } returns successResponse("guestToken")

        val result = sut.fetch(nowMillis = nowMillis)

        assertEquals(
            GuestFetchResult.Success(TokenData(accessToken = "guestToken")),
            result
        )
    }

    @Test
    @DisplayName("When the response body has no token then the fetch is retried and exhausted")
    fun retriesWhenResponseBodyHasNoToken() = runTest {
        coEvery { plainAuthApi.guest() } returns
            Response.success(GuestTokenResponse(data = null))

        val result = sut.fetch(nowMillis = nowMillis)

        assertEquals(GuestFetchResult.RetryableExhausted, result)
        coVerify(exactly = 3) { plainAuthApi.guest() }
    }

    @Test
    @DisplayName("When the response token is blank then the fetch is retried and exhausted")
    fun retriesWhenResponseTokenIsBlank() = runTest {
        coEvery { plainAuthApi.guest() } returns
            Response.success(
                GuestTokenResponse(data = GuestTokenData(token = " "))
            )

        val result = sut.fetch(nowMillis = nowMillis)

        assertEquals(GuestFetchResult.RetryableExhausted, result)
        coVerify(exactly = 3) { plainAuthApi.guest() }
    }

    @Test
    @DisplayName("When a network error happens then the fetch is retried and can still succeed")
    fun retriesAfterNetworkError() = runTest {
        var attempts = 0
        coEvery { plainAuthApi.guest() } answers {
            attempts++
            if (attempts == 1) throw IOException("offline")
            successResponse("guestToken")
        }

        val result = sut.fetch(nowMillis = nowMillis)

        assertEquals(
            GuestFetchResult.Success(TokenData(accessToken = "guestToken")),
            result
        )
        coVerify(exactly = 2) { plainAuthApi.guest() }
    }

    @Test
    @DisplayName("When all attempts fail with network errors then the fetch is retryable exhausted")
    fun returnsRetryableExhaustedAfterNetworkErrors() = runTest {
        coEvery { plainAuthApi.guest() } throws IOException("offline")

        val result = sut.fetch(nowMillis = nowMillis)

        assertEquals(GuestFetchResult.RetryableExhausted, result)
        coVerify(exactly = 3) { plainAuthApi.guest() }
    }

    @Test
    @DisplayName("When the server returns 5xx then the fetch is retried")
    fun retriesOnServerError() = runTest {
        coEvery { plainAuthApi.guest() } returns errorResponse(503)

        val result = sut.fetch(nowMillis = nowMillis)

        assertEquals(GuestFetchResult.RetryableExhausted, result)
        coVerify(exactly = 3) { plainAuthApi.guest() }
    }

    @Test
    @DisplayName("When the server returns 429 then the fetch is retried")
    fun retriesOnRateLimit() = runTest {
        coEvery { plainAuthApi.guest() } returns errorResponse(429)

        val result = sut.fetch(nowMillis = nowMillis)

        assertEquals(GuestFetchResult.RetryableExhausted, result)
        coVerify(exactly = 3) { plainAuthApi.guest() }
    }

    @Test
    @DisplayName("When the server returns another 4xx then the fetch fails fatally without retry")
    fun failsFatallyOnOtherClientError() = runTest {
        coEvery { plainAuthApi.guest() } returns errorResponse(401)

        val result = sut.fetch(nowMillis = nowMillis)

        assertEquals(GuestFetchResult.Fatal, result)
        coVerify(exactly = 1) { plainAuthApi.guest() }
    }

    @Test
    @DisplayName("When a failure just happened then a second fetch inside the cooldown is skipped")
    fun skipsFetchInsideCooldown() = runTest {
        coEvery { plainAuthApi.guest() } throws IOException("offline")

        val first = sut.fetch(nowMillis = nowMillis)
        val second = sut.fetch(nowMillis = nowMillis + 5_000L)

        assertEquals(GuestFetchResult.RetryableExhausted, first)
        assertEquals(GuestFetchResult.Cooldown, second)
        // 3 attempts from the first fetch only.
        coVerify(exactly = 3) { plainAuthApi.guest() }
    }

    @Test
    @DisplayName("When ignoreCooldown is true then the cooldown is bypassed")
    fun ignoresCooldownWhenForced() = runTest {
        coEvery { plainAuthApi.guest() } throws IOException("offline")

        sut.fetch(nowMillis = nowMillis)
        val forced = sut.fetch(ignoreCooldown = true, nowMillis = nowMillis + 5_000L)

        assertEquals(GuestFetchResult.RetryableExhausted, forced)
        coVerify(exactly = 6) { plainAuthApi.guest() }
    }

    @Test
    @DisplayName("When the token is already valid then no request is made")
    fun returnsAlreadyValidWithoutRequest() = runTest {
        val result = sut.fetch(
            isTokenAlreadyValid = { true },
            nowMillis = nowMillis,
        )

        assertEquals(GuestFetchResult.AlreadyValid, result)
        coVerify(exactly = 0) { plainAuthApi.guest() }
    }

    @Test
    @DisplayName("When a fetch succeeds then the cooldown is reset")
    fun resetsCooldownAfterSuccess() = runTest {
        var attempts = 0
        coEvery { plainAuthApi.guest() } answers {
            attempts++
            if (attempts == 1) throw IOException("offline")
            successResponse("guestToken")
        }

        val first = sut.fetch(nowMillis = nowMillis)
        val second = sut.fetch(nowMillis = nowMillis + 1_000L)

        assertTrue(first is GuestFetchResult.Success)
        assertTrue(second is GuestFetchResult.Success)
    }
}
