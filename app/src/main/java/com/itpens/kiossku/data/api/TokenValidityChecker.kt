package com.itpens.kiossku.data.api

import com.google.gson.Gson
import com.itpens.kiossku.data.model.auth.AuthTokenPreference
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The single owner of the "is the token valid?" logic.
 *
 * - Prefer the "exp" field in the JWT payload (epoch seconds).
 * - If it is missing/unparseable, fall back to
 *   [DEFAULT_TOKEN_VALIDITY_MILLIS] since the token was saved.
 * - Pure: does not touch SessionManager, storage, or UI state.
 *
 * Parsing uses [java.util.Base64] (not android.util.Base64) so pure JVM
 * tests do not need Robolectric. Requires desugar_jdk_libs 2.0.4+.
 */
@Singleton
class TokenValidityChecker @Inject constructor() {
    private val gson = Gson()

    fun isValid(
        preference : AuthTokenPreference,
        nowMillis : Long = System.currentTimeMillis(),
    ) : Boolean {
        if (preference.token.accessToken.isBlank()) return false

        val expiryMillis = getTokenExpiryMillis(preference.token.accessToken)
        val savedAtMillis = preference.savedAtMillis

        // savedAtMillis == 0L without exp means the token cannot be trusted.
        if (expiryMillis == null && savedAtMillis <= 0L) return false

        val effectiveExpiryMillis = expiryMillis
            ?: (savedAtMillis + DEFAULT_TOKEN_VALIDITY_MILLIS)

        return nowMillis <
            effectiveExpiryMillis - EXPIRY_SAFETY_MARGIN_MILLIS
    }

    fun getTokenExpiryMillis(token : String) : Long? =
        try {
            val parts = token.split(".")
            if (parts.size != 3)
                null
            else {
                val payloadJson = String(
                    Base64.getUrlDecoder().decode(addBase64UrlPadding(parts[1])),
                    Charsets.UTF_8,
                )
                val payload = gson.fromJson(payloadJson, Map::class.java)
                (payload?.get("exp") as? Number)?.toLong()?.times(1000)
            }
        } catch (_ : Exception) {
            null
        }

    private fun addBase64UrlPadding(segment : String) : String {
        val remainder = segment.length % 4
        return if (remainder == 0)
            segment
        else
            segment + "=".repeat(4 - remainder)
    }

    private companion object {
        const val EXPIRY_SAFETY_MARGIN_MILLIS = 90 * 1000L
        const val DEFAULT_TOKEN_VALIDITY_MILLIS = 60 * 60 * 1000L
    }
}
