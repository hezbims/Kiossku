@file:Suppress("FunctionName")

package com.itpens.kiossku.data.local

import android.content.Context
import android.content.SharedPreferences
import com.itpens.kiossku.data.api.SharedPrefsCookieJar
import com.itpens.kiossku.data.model.auth.AuthTokenPreference
import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.data.model.auth.UserProfilePreference
import com.itpens.kiossku.data.model.auth.UserType
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SharedPrefsSessionStoreTest {

    private lateinit var context : Context
    private lateinit var sharedPreferences : SharedPreferences
    private lateinit var sut : SharedPrefsSessionStore

    @Before
    fun setup() {
        context = RuntimeEnvironment.getApplication()
        sharedPreferences = context.getSharedPreferences(
            "SharedPreference1",
            Context.MODE_PRIVATE,
        )
        sharedPreferences.edit().clear().commit()
        sut = SharedPrefsSessionStore(context)
    }

    private fun tokenPreference() = AuthTokenPreference(
        token = TokenData(accessToken = "accessToken", refreshToken = "refreshToken"),
        savedAtMillis = 123L,
        userType = UserType.USER,
    )

    @Test
    fun `When an auth token is written then it can be read back`() {
        val preference = tokenPreference()

        sut.writeAuthToken(preference)

        assertEquals(preference, sut.readAuthToken())
    }

    @Test
    fun `When a user profile is written then it can be read back`() {
        val profile = UserProfilePreference(
            userId = 7,
            fullName = "Budi",
            email = "budi@example.com",
            profilePictureUrl = "https://example.com/photo.png",
        )

        sut.writeUserProfile(profile)

        assertEquals(profile, sut.readUserProfile())
    }

    @Test
    fun `When the auth token is cleared then the profile is kept`() {
        sut.writeAuthToken(tokenPreference())
        sut.writeUserProfile(UserProfilePreference(userId = 7))

        sut.clearAuthToken()

        assertNull(sut.readAuthToken())
        assertNotNull(sut.readUserProfile())
    }

    @Test
    fun `When the profile is cleared then the auth token is kept`() {
        sut.writeAuthToken(tokenPreference())
        sut.writeUserProfile(UserProfilePreference(userId = 7))

        sut.clearUserProfile()

        assertNotNull(sut.readAuthToken())
        assertNull(sut.readUserProfile())
    }

    @Test
    fun `When the stored json is malformed then the auth token is null`() {
        sharedPreferences.edit().putString("AuthToken", "{broken").commit()

        assertNull(sut.readAuthToken())
    }

    @Test
    fun `When the stored token has no user type then the auth token is null`() {
        sharedPreferences.edit().putString(
            "AuthToken",
            """{"token":{"accessToken":"a"},"savedAtMillis":1}"""
        ).commit()

        assertNull(sut.readAuthToken())
    }

    @Test
    fun `When the stored token is null then the auth token is null`() {
        sharedPreferences.edit().putString(
            "AuthToken",
            """{"savedAtMillis":1,"userType":"USER"}"""
        ).commit()

        assertNull(sut.readAuthToken())
    }

    @Test
    fun `When the stored access token is blank then the auth token is null`() {
        sharedPreferences.edit().putString(
            "AuthToken",
            """{"token":{"accessToken":""},"savedAtMillis":1,"userType":"USER"}"""
        ).commit()

        assertNull(sut.readAuthToken())
    }

    @Test
    fun `When cookies are saved then clearing them removes cached and persisted cookies`() {
        val cookieJar = SharedPrefsCookieJar(context)
        val url = "https://example.com/".toHttpUrl()
        val cookie = Cookie.Builder()
            .name("sid")
            .value("abc")
            .domain("example.com")
            .path("/")
            .expiresAt(System.currentTimeMillis() + 60_000L)
            .build()

        cookieJar.saveFromResponse(url, listOf(cookie))
        assertTrue(cookieJar.loadForRequest(url).isNotEmpty())

        cookieJar.clearCookies()

        assertTrue(cookieJar.loadForRequest(url).isEmpty())
        assertTrue(
            context.getSharedPreferences("KiosskuCookieJar", Context.MODE_PRIVATE)
                .all
                .isEmpty()
        )
    }
}
