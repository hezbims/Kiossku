package com.itpens.kiossku.domain

import com.itpens.kiossku.data.model.auth.AuthTokenPreference
import com.itpens.kiossku.data.model.auth.UserProfilePreference

/**
 * In-memory fake [ISessionStore] for pure JVM unit tests.
 */
class FakeSessionStore(
    initialToken : AuthTokenPreference? = null,
    initialProfile : UserProfilePreference? = null,
) : ISessionStore {

    var storedToken : AuthTokenPreference? = initialToken
        private set

    var storedProfile : UserProfilePreference? = initialProfile
        private set

    override fun readAuthToken() : AuthTokenPreference? = storedToken

    override fun writeAuthToken(preference : AuthTokenPreference) {
        storedToken = preference
    }

    override fun clearAuthToken() {
        storedToken = null
    }

    override fun readUserProfile() : UserProfilePreference? = storedProfile

    override fun writeUserProfile(preference : UserProfilePreference) {
        storedProfile = preference
    }

    override fun clearUserProfile() {
        storedProfile = null
    }
}

class FakeSessionCookieStore : ISessionCookieStore {
    var clearCookiesCallCount : Int = 0
        private set

    override fun clearCookies() {
        clearCookieCalls()
    }

    private fun clearCookieCalls() {
        clearCookiesCallCount++
    }
}
