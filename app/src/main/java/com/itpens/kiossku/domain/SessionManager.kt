package com.itpens.kiossku.domain

import com.itpens.kiossku.data.model.auth.AuthTokenPreference
import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.data.model.auth.UserProfilePreference
import com.itpens.kiossku.data.model.auth.UserType
import com.itpens.kiossku.domain.model.AuthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The single owner of session state & persistence.
 *
 * Every transition is performed through one call (no more paired
 * setX + markY) so the token, profile, cookies, and [AuthState] never
 * become out of sync.
 */
@Singleton
class SessionManager @Inject constructor(
    private val sessionStore : ISessionStore,
    private val sessionCookieStore : ISessionCookieStore,
) {
    private val _authState = MutableStateFlow(initialAuthState())
    val authState : StateFlow<AuthState> = _authState.asStateFlow()

    private fun initialAuthState() : AuthState =
        when (sessionStore.readAuthToken()?.userType) {
            UserType.USER  -> AuthState.Authenticated
            UserType.GUEST -> AuthState.Guest
            null           -> AuthState.LoggedOut
        }

    /** Raw token for TokenRefresher / TokenAuthenticator (without an expiry check). */
    fun getStoredAuthToken() : AuthTokenPreference? = sessionStore.readAuthToken()

    /** Null when not logged in / guest (guests have no profile). */
    fun getUserId() : Int? = sessionStore.readUserProfile()?.userId

    fun onLoggedIn(tokenData : TokenData, userId : Int) {
        sessionStore.writeAuthToken(
            AuthTokenPreference(
                token = tokenData,
                savedAtMillis = System.currentTimeMillis(),
                userType = UserType.USER,
            )
        )
        sessionStore.writeUserProfile(UserProfilePreference(userId = userId))
        _authState.value = AuthState.Authenticated
    }

    fun onEnteredGuest(tokenData : TokenData) {
        // Do not overwrite a user session that may have just logged in while the guest fetch was in flight.
        if (_authState.value == AuthState.Authenticated) return

        sessionStore.writeAuthToken(
            AuthTokenPreference(
                token = tokenData,
                savedAtMillis = System.currentTimeMillis(),
                userType = UserType.GUEST,
            )
        )
        sessionStore.clearUserProfile()
        _authState.value = AuthState.Guest
    }

    fun onTokenRefreshed(tokenData : TokenData) {
        if (_authState.value != AuthState.Authenticated) return

        sessionStore.writeAuthToken(
            AuthTokenPreference(
                token = tokenData,
                savedAtMillis = System.currentTimeMillis(),
                userType = UserType.USER,
            )
        )
    }

    fun onGuestTokenRefreshed(tokenData : TokenData) {
        if (_authState.value != AuthState.Guest) return

        sessionStore.writeAuthToken(
            AuthTokenPreference(
                token = tokenData,
                savedAtMillis = System.currentTimeMillis(),
                userType = UserType.GUEST,
            )
        )
    }

    fun onLoggedOut() {
        sessionStore.clearAuthToken()
        sessionStore.clearUserProfile()
        sessionCookieStore.clearCookies()
        _authState.value = AuthState.LoggedOut
    }
}
