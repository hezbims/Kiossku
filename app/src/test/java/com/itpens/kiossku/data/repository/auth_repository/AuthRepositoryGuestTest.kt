@file:OptIn(ExperimentalCoroutinesApi::class)

package com.itpens.kiossku.data.repository.auth_repository

import com.itpens.kiossku.data.api.AuthApi
import com.itpens.kiossku.data.model.auth.AuthTokenPreference
import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.data.model.auth.UserType
import com.itpens.kiossku.data.model.guest.GuestEntryError
import com.itpens.kiossku.data.model.guest.GuestTokenData
import com.itpens.kiossku.data.model.guest.GuestTokenResponse
import com.itpens.kiossku.data.repository.AuthRepositoryImpl
import com.itpens.kiossku.domain.SessionManager
import com.itpens.kiossku.domain.apiresponse.ApiResponse
import com.itpens.kiossku.domain.model.AuthState
import com.itpens.kiossku.domain.model.ResultWrapper
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
import java.net.SocketTimeoutException

@DisplayName("AuthRepositoryImpl - guest and logout")
class AuthRepositoryGuestTest {

    private lateinit var authApiClient : AuthApi
    private lateinit var plainAuthApi : AuthApi
    private lateinit var sessionManager : SessionManager
    private lateinit var stateFlow : MutableStateFlow<AuthState>
    private lateinit var sut : AuthRepositoryImpl

    @BeforeEach
    fun setup() {
        authApiClient = mockk()
        plainAuthApi = mockk()
        sessionManager = mockk(relaxed = true)
        stateFlow = MutableStateFlow(AuthState.LoggedOut)

        every { sessionManager.authState } returns stateFlow

        sut = AuthRepositoryImpl(
            authApiClient = authApiClient,
            plainAuthApi = plainAuthApi,
            registerErrorMapper = mockk(),
            sessionManager = sessionManager
        )
    }

    private fun successGuestResponse(token : String) =
        Response.success(
            GuestTokenResponse(data = GuestTokenData(token = token))
        )

    private fun errorResponse(statusCode : Int) =
        Response.error<GuestTokenResponse>(
            statusCode,
            """{"message":"error"}""".toResponseBody("application/json".toMediaType())
        )

    @Test
    @DisplayName("When the guest request succeeds then the session becomes guest")
    fun entersGuestWhenRequestSucceeds() = runTest {
        coEvery { plainAuthApi.guest() } returns successGuestResponse("guestToken")

        val result = sut.enterAsGuest()

        assertTrue(result is ResultWrapper.Success)
        verify(exactly = 1) {
            sessionManager.onEnteredGuest(TokenData(accessToken = "guestToken"))
        }
    }

    @Test
    @DisplayName("When the user is already authenticated then entering as guest is rejected")
    fun rejectsGuestEntryWhenAlreadyAuthenticated() = runTest {
        stateFlow.value = AuthState.Authenticated

        val result = sut.enterAsGuest()

        assertTrue(result is ResultWrapper.Failure)
        assertEquals(
            GuestEntryError.Unexpected,
            (result as ResultWrapper.Failure).error
        )
        coVerify(exactly = 0) { plainAuthApi.guest() }
        verify(exactly = 0) { sessionManager.onEnteredGuest(any()) }
    }

    @Test
    @DisplayName("When the guest response body has no token then it is unexpected")
    fun returnsUnexpectedWhenTokenIsMissing() = runTest {
        coEvery { plainAuthApi.guest() } returns
            Response.success(GuestTokenResponse(data = null))

        val result = sut.enterAsGuest()

        assertTrue(result is ResultWrapper.Failure)
        assertEquals(
            GuestEntryError.Unexpected,
            (result as ResultWrapper.Failure).error
        )
    }

    @Test
    @DisplayName("When the guest token is blank then it is unexpected")
    fun returnsUnexpectedWhenTokenIsBlank() = runTest {
        coEvery { plainAuthApi.guest() } returns successGuestResponse("  ")

        val result = sut.enterAsGuest()

        assertTrue(result is ResultWrapper.Failure)
        assertEquals(
            GuestEntryError.Unexpected,
            (result as ResultWrapper.Failure).error
        )
    }

    @Test
    @DisplayName("When the guest request returns another 4xx then it is unexpected")
    fun returnsUnexpectedOnClientError() = runTest {
        coEvery { plainAuthApi.guest() } returns errorResponse(403)

        val result = sut.enterAsGuest()

        assertTrue(result is ResultWrapper.Failure)
        assertEquals(
            GuestEntryError.Unexpected,
            (result as ResultWrapper.Failure).error
        )
    }

    @Test
    @DisplayName("When the guest request returns 5xx then the server is unavailable")
    fun returnsServerUnavailableOnServerError() = runTest {
        coEvery { plainAuthApi.guest() } returns errorResponse(503)

        val result = sut.enterAsGuest()

        assertTrue(result is ResultWrapper.Failure)
        assertEquals(
            GuestEntryError.ServerUnavailable,
            (result as ResultWrapper.Failure).error
        )
    }

    @Test
    @DisplayName("When the guest request is rate limited then the server is unavailable")
    fun returnsServerUnavailableOnRateLimit() = runTest {
        coEvery { plainAuthApi.guest() } returns errorResponse(429)

        val result = sut.enterAsGuest()

        assertTrue(result is ResultWrapper.Failure)
        assertEquals(
            GuestEntryError.ServerUnavailable,
            (result as ResultWrapper.Failure).error
        )
    }

    @Test
    @DisplayName("When the guest request fails with a network error then it is a network error")
    fun returnsNetworkOnIOException() = runTest {
        coEvery { plainAuthApi.guest() } throws IOException("offline")

        val result = sut.enterAsGuest()

        assertTrue(result is ResultWrapper.Failure)
        assertEquals(
            GuestEntryError.Network,
            (result as ResultWrapper.Failure).error
        )
    }

    @Test
    @DisplayName("When the guest request times out then it is a timeout error")
    fun returnsTimeoutOnSocketTimeout() = runTest {
        coEvery { plainAuthApi.guest() } throws SocketTimeoutException("timeout")

        val result = sut.enterAsGuest()

        assertTrue(result is ResultWrapper.Failure)
        assertEquals(
            GuestEntryError.Timeout,
            (result as ResultWrapper.Failure).error
        )
    }

    @Test
    @DisplayName("When logging out then local state is cleared before the API call and the old token is sent")
    fun logsOutLocallyFirst() = runTest {
        every { sessionManager.getStoredAuthToken() } returns AuthTokenPreference(
            token = TokenData(accessToken = "oldToken"),
            savedAtMillis = 1_000L,
            userType = UserType.USER,
        )
        coEvery { plainAuthApi.logout(any()) } returns Response.success(
            "".toResponseBody("text/plain".toMediaType())
        )

        val result = sut.logout()

        assertTrue(result is ApiResponse.Success)
        coVerifyOrder {
            sessionManager.onLoggedOut()
            plainAuthApi.logout(authorization = "Bearer oldToken")
        }
    }

    @Test
    @DisplayName("When the logout API fails then local state is still cleared")
    fun clearsLocalSessionEvenWhenLogoutApiFails() = runTest {
        every { sessionManager.getStoredAuthToken() } returns AuthTokenPreference(
            token = TokenData(accessToken = "oldToken"),
            savedAtMillis = 1_000L,
            userType = UserType.USER,
        )
        coEvery { plainAuthApi.logout(any()) } throws IOException("offline")

        val result = sut.logout()

        assertTrue(result is ApiResponse.Failure)
        verify(exactly = 1) { sessionManager.onLoggedOut() }
    }
}
