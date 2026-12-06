@file:OptIn(ExperimentalCoroutinesApi::class)

package com.itpens.kiossku.domain.session_manager

import com.itpens.kiossku.data.model.auth.AuthTokenPreference
import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.data.model.auth.UserProfilePreference
import com.itpens.kiossku.data.model.auth.UserType
import com.itpens.kiossku.domain.FakeSessionCookieStore
import com.itpens.kiossku.domain.FakeSessionStore
import com.itpens.kiossku.domain.SessionManager
import com.itpens.kiossku.domain.model.AuthState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("SessionManager")
class SessionManagerTest {

    private fun tokenPreference(userType : UserType) = AuthTokenPreference(
        token = TokenData(accessToken = "accessToken"),
        savedAtMillis = 1_000L,
        userType = userType,
    )

    @Test
    @DisplayName("When the stored token belongs to a user then the initial state is Authenticated")
    fun initialisesAuthenticatedFromStoredUserToken() {
        val store = FakeSessionStore(initialToken = tokenPreference(UserType.USER))

        val sut = SessionManager(store, FakeSessionCookieStore())

        assertEquals(AuthState.Authenticated, sut.authState.value)
    }

    @Test
    @DisplayName("When the stored token belongs to a guest then the initial state is Guest")
    fun initialisesGuestFromStoredGuestToken() {
        val store = FakeSessionStore(initialToken = tokenPreference(UserType.GUEST))

        val sut = SessionManager(store, FakeSessionCookieStore())

        assertEquals(AuthState.Guest, sut.authState.value)
    }

    @Test
    @DisplayName("When there is no stored token then the initial state is LoggedOut")
    fun initialisesLoggedOutWhenStoreIsEmpty() {
        val sut = SessionManager(FakeSessionStore(), FakeSessionCookieStore())

        assertEquals(AuthState.LoggedOut, sut.authState.value)
    }

    @Test
    @DisplayName("When the user logs in then the token, profile, and state are written together")
    fun writesTokenAndProfileWhenUserLogsIn() {
        val store = FakeSessionStore()
        val sut = SessionManager(store, FakeSessionCookieStore())

        sut.onLoggedIn(TokenData(accessToken = "userToken"), userId = 42)

        assertEquals(AuthState.Authenticated, sut.authState.value)
        assertEquals("userToken", store.storedToken?.token?.accessToken)
        assertEquals(UserType.USER, store.storedToken?.userType)
        assertEquals(42, store.storedProfile?.userId)
        assertEquals(42, sut.getUserId())
    }

    @Test
    @DisplayName("When entering as guest then the profile is cleared")
    fun clearsProfileWhenEnteringAsGuest() {
        val store = FakeSessionStore(
            initialProfile = UserProfilePreference(userId = 7)
        )
        val sut = SessionManager(store, FakeSessionCookieStore())

        sut.onEnteredGuest(TokenData(accessToken = "guestToken"))

        assertEquals(AuthState.Guest, sut.authState.value)
        assertEquals(UserType.GUEST, store.storedToken?.userType)
        assertNull(store.storedProfile)
        assertNull(sut.getUserId())
    }

    @Test
    @DisplayName("When entering as guest while authenticated then the user session is not overwritten")
    fun doesNotOverwriteAuthenticatedSessionWhenEnteringAsGuest() {
        val store = FakeSessionStore()
        val sut = SessionManager(store, FakeSessionCookieStore())
        sut.onLoggedIn(TokenData(accessToken = "userToken"), userId = 9)

        sut.onEnteredGuest(TokenData(accessToken = "guestToken"))

        assertEquals(AuthState.Authenticated, sut.authState.value)
        assertEquals("userToken", store.storedToken?.token?.accessToken)
        assertEquals(UserType.USER, store.storedToken?.userType)
        assertEquals(9, store.storedProfile?.userId)
    }

    @Test
    @DisplayName("When the user token is refreshed then the profile is left untouched")
    fun doesNotTouchProfileWhenTokenIsRefreshed() {
        val store = FakeSessionStore()
        val sut = SessionManager(store, FakeSessionCookieStore())
        sut.onLoggedIn(TokenData(accessToken = "oldToken"), userId = 11)

        sut.onTokenRefreshed(TokenData(accessToken = "newToken"))

        assertEquals("newToken", store.storedToken?.token?.accessToken)
        assertEquals(UserType.USER, store.storedToken?.userType)
        assertEquals(11, store.storedProfile?.userId)
    }

    @Test
    @DisplayName("When a token is refreshed while not Authenticated then nothing is written")
    fun doesNotWriteUserTokenWhenStateIsNotAuthenticated() {
        val store = FakeSessionStore(
            initialToken = tokenPreference(UserType.GUEST)
        )
        val sut = SessionManager(store, FakeSessionCookieStore())
        val before = store.storedToken

        sut.onTokenRefreshed(TokenData(accessToken = "shouldBeIgnored"))

        assertEquals(before, store.storedToken)
        assertEquals(AuthState.Guest, sut.authState.value)
    }

    @Test
    @DisplayName("When the guest token is refreshed then only the guest token is written")
    fun writesGuestTokenWhenGuestTokenIsRefreshed() {
        val store = FakeSessionStore(
            initialToken = tokenPreference(UserType.GUEST)
        )
        val sut = SessionManager(store, FakeSessionCookieStore())

        sut.onGuestTokenRefreshed(TokenData(accessToken = "newGuestToken"))

        assertEquals("newGuestToken", store.storedToken?.token?.accessToken)
        assertEquals(UserType.GUEST, store.storedToken?.userType)
        assertEquals(AuthState.Guest, sut.authState.value)
    }

    @Test
    @DisplayName("When a guest token is refreshed while not Guest then nothing is written")
    fun doesNotWriteGuestTokenWhenStateIsNotGuest() {
        val store = FakeSessionStore()
        val sut = SessionManager(store, FakeSessionCookieStore())
        sut.onLoggedIn(TokenData(accessToken = "userToken"), userId = 1)
        val before = store.storedToken

        sut.onGuestTokenRefreshed(TokenData(accessToken = "guestToken"))

        assertEquals(before, store.storedToken)
        assertEquals(AuthState.Authenticated, sut.authState.value)
    }

    @Test
    @DisplayName("When logging out then token, profile, cookies, and state are cleared")
    fun clearsEverythingWhenLoggingOut() {
        val store = FakeSessionStore()
        val cookieStore = FakeSessionCookieStore()
        val sut = SessionManager(store, cookieStore)
        sut.onLoggedIn(TokenData(accessToken = "userToken"), userId = 3)

        sut.onLoggedOut()

        assertEquals(AuthState.LoggedOut, sut.authState.value)
        assertNull(store.storedToken)
        assertNull(store.storedProfile)
        assertNull(sut.getUserId())
        assertEquals(1, cookieStore.clearCookiesCallCount)
    }

    @Test
    @DisplayName("When there is no profile then getUserId returns null")
    fun returnsNullUserIdWhenThereIsNoProfile() {
        val sut = SessionManager(FakeSessionStore(), FakeSessionCookieStore())

        assertNull(sut.getUserId())
    }
}
