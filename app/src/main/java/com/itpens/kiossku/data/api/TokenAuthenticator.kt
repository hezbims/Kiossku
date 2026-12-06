package com.itpens.kiossku.data.api

import com.itpens.kiossku.data.model.auth.UserType
import com.itpens.kiossku.domain.SessionManager
import com.itpens.kiossku.domain.model.AuthState
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Second layer after [AuthHeaderInterceptor]: triggered automatically by OkHttp
 * when the server responds with 401.
 *
 * - USER: the token may already have been updated by another request -> retry; if not,
 *   force a refresh. A refresh that fails due to a temporary issue (offline/5xx)
 *   does NOT log out; the response is returned to the screen.
 * - GUEST: one forced refresh (forceGuestRefresh), then retry. Guests
 *   never trigger a global logout/redirect.
 * - If refresh fails / the refreshed token is the same as the rejected one,
 *   return the response as-is to avoid an endless retry loop.
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val tokenRefresher : TokenRefresher,
    private val sessionManager : SessionManager,
) : Authenticator {

    override fun authenticate(route : Route?, response : Response) : Request? {
        if (responseCount(response) >= MAX_AUTHENTICATION_RETRY)
            return null

        return when (sessionManager.authState.value) {
            AuthState.Authenticated -> authenticateUser(response)
            AuthState.Guest -> authenticateGuest(response)
            AuthState.LoggedOut -> null
        }
    }

    private fun authenticateUser(response : Response) : Request? {
        val previousAuthHeader = response.request.header(AUTHORIZATION_HEADER)

        // The token may already have been updated by another request that received 401
        val latestStoredToken = sessionManager.getStoredAuthToken()
            ?.takeIf { it.userType == UserType.USER }
            ?.token?.accessToken

        if (latestStoredToken != null && "Bearer $latestStoredToken" != previousAuthHeader)
            return buildRequestWithToken(response.request, latestStoredToken)

        val refreshedToken = runBlocking { tokenRefresher.forceRefresh() }
            ?: return null

        // Refresh produced the same token that the server rejected,
        // retrying will only produce another 401
        if ("Bearer $refreshedToken" == previousAuthHeader)
            return null

        return buildRequestWithToken(response.request, refreshedToken)
    }

    private fun authenticateGuest(response : Response) : Request? {
        val previousAuthHeader = response.request.header(AUTHORIZATION_HEADER)

        val latestStoredToken = sessionManager.getStoredAuthToken()
            ?.takeIf { it.userType == UserType.GUEST }
            ?.token?.accessToken

        if (latestStoredToken != null &&
            "Bearer $latestStoredToken" != previousAuthHeader
        )
            return buildRequestWithToken(response.request, latestStoredToken)

        val refreshedToken = runBlocking { tokenRefresher.forceGuestRefresh() }
            ?: return null

        if ("Bearer $refreshedToken" == previousAuthHeader)
            return null

        return buildRequestWithToken(response.request, refreshedToken)
    }

    private fun buildRequestWithToken(request : Request, token : String) =
        request.newBuilder()
            .header(AUTHORIZATION_HEADER, "Bearer $token")
            .build()

    private fun responseCount(response : Response) : Int {
        var count = 1
        var priorResponse = response.priorResponse

        while (priorResponse != null){
            count++
            priorResponse = priorResponse.priorResponse
        }

        return count
    }

    private companion object{
        const val AUTHORIZATION_HEADER = "Authorization"
        const val MAX_AUTHENTICATION_RETRY = 2
    }
}
