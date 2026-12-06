@file:OptIn(ExperimentalCoroutinesApi::class)

package com.itpens.kiossku.data.api.token_refresher

import com.itpens.kiossku.data.api.AuthApi
import com.itpens.kiossku.data.api.GuestFetchResult
import com.itpens.kiossku.data.api.GuestTokenFetcher
import com.itpens.kiossku.data.api.TokenRefresher
import com.itpens.kiossku.data.api.TokenValidityChecker
import com.itpens.kiossku.data.model.auth.AuthTokenPreference
import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.data.model.auth.UserType
import com.itpens.kiossku.data.model.refresh.SuccessfulRefreshTokenResponse
import com.itpens.kiossku.data.model.refresh.TokenResponseData
import com.itpens.kiossku.domain.SessionManager
import com.itpens.kiossku.domain.model.AuthState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import retrofit2.Response
import java.io.IOException

@DisplayName("TokenRefresher")
class TokenRefresherTest {

    private lateinit var plainAuthApi : AuthApi
    private lateinit var sessionManager : SessionManager
    private lateinit var tokenValidityChecker : TokenValidityChecker
    private lateinit var guestTokenFetcher : GuestTokenFetcher
    private lateinit var sut : TokenRefresher

    private lateinit var stateFlow : MutableStateFlow<AuthState>

    @BeforeEach
    fun setup() {
        plainAuthApi = mockk()
        sessionManager = mockk(relaxed = true)
        tokenValidityChecker = mockk()
        guestTokenFetcher = mockk()
        stateFlow = MutableStateFlow(AuthState.Authenticated)

        every { sessionManager.authState } returns stateFlow

        sut = TokenRefresher(
            plainAuthApi = plainAuthApi,
            sessionManager = sessionManager,
            tokenValidityChecker = tokenValidityChecker,
            guestTokenFetcher = guestTokenFetcher,
        )
    }

    private fun tokenPreference(
        userType : UserType,
        accessToken : String,
    ) = AuthTokenPreference(
        token = TokenData(accessToken = accessToken),
        savedAtMillis = 1_000L,
        userType = userType,
    )

    private fun successfulRefreshResponse(
        accessToken : String = "newAccessToken123",
        refreshToken : String = "newRefreshToken123"
    ) = Response.success(
        SuccessfulRefreshTokenResponse(
            data = TokenResponseData(
                token = accessToken,
                refreshToken = refreshToken
            )
        )
    )

    private fun unauthorizedResponse() = Response.error<SuccessfulRefreshTokenResponse>(
        401,
        "unauthorized".toResponseBody("application/json".toMediaType())
    )

    private fun serverErrorResponse() = Response.error<SuccessfulRefreshTokenResponse>(
        500,
        "server error".toResponseBody("application/json".toMediaType())
    )

    @Test
    @DisplayName("When the user token is valid and Authenticated then it returns the stored token without refreshing")
    fun returnsStoredUserTokenWhenValidAndAuthenticated() = runTest {
        every { sessionManager.getStoredAuthToken() } returns
            tokenPreference(UserType.USER, "stillValidToken")
        every { tokenValidityChecker.isValid(any(), any()) } returns true

        val token = sut.getValidToken()

        assertEquals("stillValidToken", token)
        coVerify(exactly = 0) { plainAuthApi.refreshToken() }
    }

    @Test
    @DisplayName("When the user token is valid but the state is not Authenticated then it returns null")
    fun returnsNullWhenUserTokenIsValidButStateIsNotAuthenticated() = runTest {
        stateFlow.value = AuthState.Guest
        every { sessionManager.getStoredAuthToken() } returns
            tokenPreference(UserType.USER, "stillValidToken")
        every { tokenValidityChecker.isValid(any(), any()) } returns true

        val token = sut.getValidToken()

        assertNull(token)
        coVerify(exactly = 0) { plainAuthApi.refreshToken() }
    }

    @Test
    @DisplayName("When the user token is expired and refresh succeeds then it stores the new token and returns it")
    fun refreshesUserTokenWhenExpired() = runTest {
        every { sessionManager.getStoredAuthToken() } returns
            tokenPreference(UserType.USER, "expiredToken")
        every { tokenValidityChecker.isValid(any(), any()) } returns false
        coEvery { plainAuthApi.refreshToken() } returns successfulRefreshResponse()

        val token = sut.getValidToken()

        assertEquals("newAccessToken123", token)
        verify(exactly = 1) {
            sessionManager.onTokenRefreshed(
                TokenData(
                    accessToken = "newAccessToken123",
                    refreshToken = "newRefreshToken123"
                )
            )
        }
    }

    @Test
    @DisplayName("When the user refresh is rejected then it logs out and returns null")
    fun logsOutWhenUserRefreshIsFatal() = runTest {
        every { sessionManager.getStoredAuthToken() } returns
            tokenPreference(UserType.USER, "expiredToken")
        every { tokenValidityChecker.isValid(any(), any()) } returns false
        coEvery { plainAuthApi.refreshToken() } returns unauthorizedResponse()

        val token = sut.getValidToken()

        assertNull(token)
        verify(exactly = 1) { sessionManager.onLoggedOut() }
        verify(exactly = 0) { sessionManager.onTokenRefreshed(any()) }
    }

    @Test
    @DisplayName("When the user refresh fails only with retryable errors then it returns null without logging out")
    fun doesNotLogOutWhenUserRefreshRetriesAreExhausted() = runTest {
        every { sessionManager.getStoredAuthToken() } returns
            tokenPreference(UserType.USER, "expiredToken")
        every { tokenValidityChecker.isValid(any(), any()) } returns false
        coEvery { plainAuthApi.refreshToken() } throws IOException("offline")

        val token = sut.getValidToken()

        assertNull(token)
        coVerify(exactly = 3) { plainAuthApi.refreshToken() }
        verify(exactly = 0) { sessionManager.onLoggedOut() }
        assertEquals(AuthState.Authenticated, stateFlow.value)
    }

    @Test
    @DisplayName("When the refresh server returns 5xx then the retries are exhausted without logging out")
    fun doesNotLogOutWhenServerReturns5xx() = runTest {
        every { sessionManager.getStoredAuthToken() } returns
            tokenPreference(UserType.USER, "expiredToken")
        every { tokenValidityChecker.isValid(any(), any()) } returns false
        coEvery { plainAuthApi.refreshToken() } returns serverErrorResponse()

        val token = sut.getValidToken()

        assertNull(token)
        coVerify(exactly = 3) { plainAuthApi.refreshToken() }
        verify(exactly = 0) { sessionManager.onLoggedOut() }
    }

    @Test
    @DisplayName("When forceRefresh is fatal then it logs out and returns null")
    fun forceRefreshLogsOutWhenFatal() = runTest {
        coEvery { plainAuthApi.refreshToken() } returns unauthorizedResponse()

        val token = sut.forceRefresh()

        assertNull(token)
        verify(exactly = 1) { sessionManager.onLoggedOut() }
    }

    @Test
    @DisplayName("When forceRefresh is retryable exhausted then it returns null without logging out")
    fun forceRefreshDoesNotLogOutWhenRetryableExhausted() = runTest {
        coEvery { plainAuthApi.refreshToken() } throws IOException("offline")

        val token = sut.forceRefresh()

        assertNull(token)
        coVerify(exactly = 3) { plainAuthApi.refreshToken() }
        verify(exactly = 0) { sessionManager.onLoggedOut() }
    }

    @Test
    @DisplayName("When forceRefresh is called while not Authenticated then it returns null without calling the API")
    fun forceRefreshReturnsNullWhenNotAuthenticated() = runTest {
        stateFlow.value = AuthState.Guest

        val token = sut.forceRefresh()

        assertNull(token)
        coVerify(exactly = 0) { plainAuthApi.refreshToken() }
    }

    @Test
    @DisplayName("When the guest token is valid and Guest then it returns the stored token without fetching")
    fun returnsStoredGuestTokenWhenValidAndGuest() = runTest {
        stateFlow.value = AuthState.Guest
        every { sessionManager.getStoredAuthToken() } returns
            tokenPreference(UserType.GUEST, "guestToken")
        every { tokenValidityChecker.isValid(any(), any()) } returns true

        val token = sut.getValidToken()

        assertEquals("guestToken", token)
        coVerify(exactly = 0) { guestTokenFetcher.fetch(any(), any(), any()) }
    }

    @Test
    @DisplayName("When the guest token is valid but the state is not Guest then it returns null")
    fun returnsNullWhenGuestTokenIsValidButStateIsNotGuest() = runTest {
        stateFlow.value = AuthState.Authenticated
        every { sessionManager.getStoredAuthToken() } returns
            tokenPreference(UserType.GUEST, "guestToken")
        every { tokenValidityChecker.isValid(any(), any()) } returns true

        val token = sut.getValidToken()

        assertNull(token)
    }

    @Test
    @DisplayName("When the guest token is expired and the fetch succeeds then it stores and returns the new token")
    fun refreshesGuestTokenWhenExpired() = runTest {
        stateFlow.value = AuthState.Guest
        every { sessionManager.getStoredAuthToken() } returns
            tokenPreference(UserType.GUEST, "expiredGuestToken")
        every { tokenValidityChecker.isValid(any(), any()) } returns false
        coEvery {
            guestTokenFetcher.fetch(
                ignoreCooldown = false,
                isTokenAlreadyValid = any(),
                nowMillis = any()
            )
        } returns GuestFetchResult.Success(TokenData(accessToken = "newGuestToken"))

        val token = sut.getValidToken()

        assertEquals("newGuestToken", token)
        verify(exactly = 1) {
            sessionManager.onGuestTokenRefreshed(TokenData(accessToken = "newGuestToken"))
        }
        verify(exactly = 0) { sessionManager.onLoggedOut() }
    }

    @Test
    @DisplayName("When the guest fetch is on cooldown then it returns null without logging out")
    fun returnsNullWhenGuestFetchIsInCooldown() = runTest {
        stateFlow.value = AuthState.Guest
        every { sessionManager.getStoredAuthToken() } returns
            tokenPreference(UserType.GUEST, "expiredGuestToken")
        every { tokenValidityChecker.isValid(any(), any()) } returns false
        coEvery {
            guestTokenFetcher.fetch(
                ignoreCooldown = false,
                isTokenAlreadyValid = any(),
                nowMillis = any()
            )
        } returns GuestFetchResult.Cooldown

        val token = sut.getValidToken()

        assertNull(token)
        verify(exactly = 0) { sessionManager.onLoggedOut() }
    }

    @Test
    @DisplayName("When the fetcher reports AlreadyValid then the stored guest token is returned")
    fun returnsStoredTokenWhenFetcherReportsAlreadyValid() = runTest {
        stateFlow.value = AuthState.Guest
        every { sessionManager.getStoredAuthToken() } returns
            tokenPreference(UserType.GUEST, "storedGuestToken")
        every { tokenValidityChecker.isValid(any(), any()) } returnsMany
            listOf(false, true)
        coEvery {
            guestTokenFetcher.fetch(
                ignoreCooldown = false,
                isTokenAlreadyValid = any(),
                nowMillis = any()
            )
        } returns GuestFetchResult.AlreadyValid

        val token = sut.getValidToken()

        assertEquals("storedGuestToken", token)
    }

    @Test
    @DisplayName("When forceGuestRefresh succeeds then it stores and returns the new token")
    fun forceGuestRefreshStoresNewToken() = runTest {
        stateFlow.value = AuthState.Guest
        coEvery {
            guestTokenFetcher.fetch(
                ignoreCooldown = true,
                isTokenAlreadyValid = any(),
                nowMillis = any()
            )
        } returns GuestFetchResult.Success(TokenData(accessToken = "forcedGuestToken"))

        val token = sut.forceGuestRefresh()

        assertEquals("forcedGuestToken", token)
        verify(exactly = 1) {
            sessionManager.onGuestTokenRefreshed(TokenData(accessToken = "forcedGuestToken"))
        }
        verify(exactly = 0) { sessionManager.onLoggedOut() }
    }

    @Test
    @DisplayName("When forceGuestRefresh fails then it returns null without logging out")
    fun forceGuestRefreshReturnsNullWithoutLogOutOnFailure() = runTest {
        stateFlow.value = AuthState.Guest
        coEvery {
            guestTokenFetcher.fetch(
                ignoreCooldown = true,
                isTokenAlreadyValid = any(),
                nowMillis = any()
            )
        } returns GuestFetchResult.Fatal

        val token = sut.forceGuestRefresh()

        assertNull(token)
        verify(exactly = 0) { sessionManager.onLoggedOut() }
    }

    @Test
    @DisplayName("When the state is not Guest then forceGuestRefresh does not fetch")
    fun forceGuestRefreshReturnsNullWhenNotGuest() = runTest {
        stateFlow.value = AuthState.LoggedOut

        val token = sut.forceGuestRefresh()

        assertNull(token)
        coVerify(exactly = 0) { guestTokenFetcher.fetch(any(), any(), any()) }
    }
}
