package com.itpens.kiossku.data.api

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Adds the "Authorization: Bearer <token>" header to every request
 * that goes through the authenticated OkHttpClient.
 *
 * - The token is taken from SessionManager; if there is no USER/GUEST token or
 *   it has expired, [TokenRefresher] obtains a new token for the session type.
 * - A guest fetch that fails due to network/5xx means the request continues WITHOUT
 *   a header; the screen shows an error, not a redirect.
 * - Requests to public auth endpoints (token/login/register/verification/confirm)
 *   are skipped so the guest token is not attached when the user wants to upgrade
 *   their account or verify email.
 *
 * This interceptor is not installed on the DaerahApi client.
 */
@Singleton
class AuthHeaderInterceptor @Inject constructor(
    private val tokenRefresher : TokenRefresher
) : Interceptor {

    override fun intercept(chain : Interceptor.Chain) : Response {
        val request = chain.request()

        if (request.url.pathSegments.lastOrNull() in SKIPPED_PATH_SEGMENTS)
            return chain.proceed(request)

        val token = runBlocking { tokenRefresher.getValidToken() }

        val authenticatedRequest =
            if (token != null)
                request.newBuilder()
                    .header(AUTHORIZATION_HEADER, "Bearer $token")
                    .build()
            else
                request

        return chain.proceed(authenticatedRequest)
    }

    private companion object{
        const val AUTHORIZATION_HEADER = "Authorization"

        val SKIPPED_PATH_SEGMENTS = setOf(
            "token",
            "login",
            "register",
            "verification", // email/verification
            "confirm",      // email/confirm
        )
    }
}
