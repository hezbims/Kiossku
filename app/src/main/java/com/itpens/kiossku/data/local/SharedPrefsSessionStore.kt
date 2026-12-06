package com.itpens.kiossku.data.local

import android.content.Context
import com.google.gson.Gson
import com.itpens.kiossku.data.model.auth.AuthTokenPreference
import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.data.model.auth.UserProfilePreference
import com.itpens.kiossku.data.model.auth.UserType
import com.itpens.kiossku.domain.ISessionStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SharedPreferences-based implementation of [ISessionStore].
 *
 * Reads tokens defensively: corrupt JSON, missing fields, null token,
 * blank accessToken, or null userType are treated as an invalid token (null).
 * This matters because Gson does not apply Kotlin default values during
 * deserialization.
 */
@Singleton
class SharedPrefsSessionStore @Inject constructor(
    @ApplicationContext context : Context,
) : ISessionStore {

    private val sharedPreferences = context.getSharedPreferences(
        SHARED_PREF_NAME, Context.MODE_PRIVATE
    )
    private val gson = Gson()

    /** Internal DTO with nullable fields to detect old/corrupt data. */
    private data class StoredAuthToken(
        val token : TokenData? = null,
        val savedAtMillis : Long = 0L,
        val userType : UserType? = null,
    )

    override fun readAuthToken() : AuthTokenPreference? {
        val json = sharedPreferences.getString(AUTH_TOKEN_KEY, null) ?: return null

        return try {
            val stored = gson.fromJson(json, StoredAuthToken::class.java)
                ?: return null

            val token = stored.token
                ?.takeIf { !it.accessToken.isNullOrBlank() }
                ?: return null
            val userType = stored.userType ?: return null

            AuthTokenPreference(
                token = token,
                savedAtMillis = stored.savedAtMillis,
                userType = userType,
            )
        } catch (_ : Exception) {
            null
        }
    }

    override fun writeAuthToken(preference : AuthTokenPreference) {
        sharedPreferences.edit().putString(
            AUTH_TOKEN_KEY,
            gson.toJson(preference),
        ).apply()
    }

    override fun clearAuthToken() {
        sharedPreferences.edit().remove(AUTH_TOKEN_KEY).apply()
    }

    override fun readUserProfile() : UserProfilePreference? {
        val json = sharedPreferences.getString(USER_PROFILE_KEY, null) ?: return null

        return try {
            gson.fromJson(json, UserProfilePreference::class.java)
        } catch (_ : Exception) {
            null
        }
    }

    override fun writeUserProfile(preference : UserProfilePreference) {
        sharedPreferences.edit().putString(
            USER_PROFILE_KEY,
            gson.toJson(preference),
        ).apply()
    }

    override fun clearUserProfile() {
        sharedPreferences.edit().remove(USER_PROFILE_KEY).apply()
    }

    private companion object {
        const val SHARED_PREF_NAME = "SharedPreference1"
        const val AUTH_TOKEN_KEY = "AuthToken"
        const val USER_PROFILE_KEY = "UserProfile"
    }
}
