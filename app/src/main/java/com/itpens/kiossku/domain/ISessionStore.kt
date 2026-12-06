package com.itpens.kiossku.domain

import com.itpens.kiossku.data.model.auth.AuthTokenPreference
import com.itpens.kiossku.data.model.auth.UserProfilePreference

/**
 * Session persistence with domain types (not generic getString/putString).
 * Serialization and storage details belong entirely to the implementation.
 */
interface ISessionStore {
    fun readAuthToken() : AuthTokenPreference?
    fun writeAuthToken(preference : AuthTokenPreference)
    fun clearAuthToken()

    fun readUserProfile() : UserProfilePreference?
    fun writeUserProfile(preference : UserProfilePreference)
    fun clearUserProfile()
}
