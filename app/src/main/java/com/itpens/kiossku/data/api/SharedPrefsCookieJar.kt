package com.itpens.kiossku.data.api

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.itpens.kiossku.domain.ISessionCookieStore
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import androidx.core.content.edit

/**
 * A CookieJar persisted to SharedPreferences, shared by all Kiossku
 * OkHttpClients (except DaerahApi) so session cookies — required by the
 * refresh-token endpoint — are stored and sent across client instances
 * and even after the process dies.
 */
@Singleton
class SharedPrefsCookieJar @Inject constructor(
    @ApplicationContext context : Context
) : CookieJar, ISessionCookieStore {

    private val sharedPreferences : SharedPreferences =
        context.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE)

    private val gson = Gson()

    /**
     * In-memory cache per host to avoid parsing JSON on every request.
     * URLs are matched by OkHttp itself through Cookie.matches(url),
     * so it is enough to store cookies per originating host (the URL at save time).
     */
    private val cookieCache = ConcurrentHashMap<String, MutableList<Cookie>>()

    init {
        loadPersistedCookies()
    }

    override fun saveFromResponse(url : HttpUrl, cookies : List<Cookie>) {
        if (cookies.isEmpty())
            return

        val host = url.host

        synchronized(this){
            val existing = cookieCache[host] ?: mutableListOf()

            cookies.forEach{ newCookie ->
                existing.removeAll { it.name == newCookie.name }
                existing.add(newCookie)
            }

            // Expired / max-age cookies do not need to be stored
            existing.removeAll { it.expiresAt <= System.currentTimeMillis() }

            cookieCache[host] = existing

            persistCookies(host, existing)
        }
    }

    override fun loadForRequest(url : HttpUrl) : List<Cookie> =
        synchronized(this){
            cookieCache.flatMap{ it.value }
                .filter { it.matches(url) && it.expiresAt > System.currentTimeMillis() }
        }

    private fun loadPersistedCookies() {
        val allEntries = sharedPreferences.all

        allEntries.forEach{ (host, value) ->
            if (value is String){
                try{
                    val cookies : MutableList<Cookie> = gson.fromJson(
                        value,
                        object : TypeToken<MutableList<Cookie>>(){}.type
                    )

                    cookieCache[host] = cookies
                }catch (_ : Exception){
                    // Corrupt data / old format; ignore
                }
            }
        }
    }

    private fun persistCookies(host : String, cookies : List<Cookie>) {
        sharedPreferences.edit {
            putString(host, gson.toJson(cookies))
        }
    }

    override fun clearCookies() {
        synchronized(this) {
            cookieCache.clear()
            sharedPreferences.edit().clear().apply()
        }
    }

    private companion object{
        const val SHARED_PREF_NAME = "KiosskuCookieJar"
    }
}
