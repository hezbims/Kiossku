package com.itpens.kiossku.data.api.token_validity_checker

import com.itpens.kiossku.data.api.TokenValidityChecker
import com.itpens.kiossku.data.model.auth.AuthTokenPreference
import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.data.model.auth.UserType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.Base64

@DisplayName("TokenValidityChecker")
class TokenValidityCheckerTest {

    private val sut = TokenValidityChecker()

    private val nowMillis = 1_700_000_000_000L

    private fun preference(
        accessToken : String,
        savedAtMillis : Long = nowMillis,
        userType : UserType = UserType.USER,
    ) = AuthTokenPreference(
        token = TokenData(accessToken = accessToken),
        savedAtMillis = savedAtMillis,
        userType = userType,
    )

    private fun jwtWithExp(
        expSeconds : Long?,
        padded : Boolean = false,
    ) : String {
        val encoder = if (padded)
            Base64.getUrlEncoder()
        else
            Base64.getUrlEncoder().withoutPadding()

        val header = encoder.encodeToString("""{"alg":"none"}""".toByteArray())
        val payloadJson = when {
            expSeconds == null -> """{"sub":"user"}"""
            padded -> """{"exp":$expSeconds,"x":"$padded"}"""
            else -> """{"exp":$expSeconds}"""
        }

        val payload = encoder.encodeToString(payloadJson.toByteArray())

        return "$header.$payload.signature"
    }

    @Test
    @DisplayName("When a token's exp is in the future then it is valid")
    fun isValidWhenExpIsInTheFuture() {
        val expSeconds = (nowMillis / 1000) + 3600

        assertTrue(
            sut.isValid(
                preference(jwtWithExp(expSeconds)),
                nowMillis = nowMillis
            )
        )
    }

    @Test
    @DisplayName("When a token's exp is already in the past then it is invalid")
    fun isInvalidWhenExpIsInThePast() {
        val expSeconds = (nowMillis / 1000) - 60

        assertFalse(
            sut.isValid(
                preference(jwtWithExp(expSeconds)),
                nowMillis = nowMillis
            )
        )
    }

    @Test
    @DisplayName("When a token has no exp but a recent savedAtMillis then it is valid")
    fun isValidWhenNoExpButSavedAtIsRecent() {
        assertTrue(
            sut.isValid(
                preference(jwtWithExp(null), savedAtMillis = nowMillis - 10_000L),
                nowMillis = nowMillis
            )
        )
    }

    @Test
    @DisplayName("When a token has no exp and savedAtMillis is zero then it is invalid")
    fun isInvalidWhenNoExpAndSavedAtIsZero() {
        assertFalse(
            sut.isValid(
                preference(jwtWithExp(null), savedAtMillis = 0L),
                nowMillis = nowMillis
            )
        )
    }

    @Test
    @DisplayName("When a token has no exp and its default validity has elapsed then it is invalid")
    fun isInvalidWhenNoExpAndSavedAtIsTooOld() {
        assertFalse(
            sut.isValid(
                preference(
                    jwtWithExp(null),
                    savedAtMillis = nowMillis - (2 * 60 * 60 * 1000L)
                ),
                nowMillis = nowMillis
            )
        )
    }

    @Test
    @DisplayName("When a token expires inside the safety margin then it is invalid")
    fun isInvalidWhenExpIsInsideTheSafetyMargin() {
        val expSeconds = (nowMillis / 1000) + 60

        assertFalse(
            sut.isValid(
                preference(jwtWithExp(expSeconds)),
                nowMillis = nowMillis
            )
        )
    }

    @Test
    @DisplayName("When the access token is blank then it is invalid")
    fun isInvalidWhenAccessTokenIsBlank() {
        assertFalse(sut.isValid(preference(""), nowMillis = nowMillis))
        assertFalse(sut.isValid(preference("   "), nowMillis = nowMillis))
    }

    @Test
    @DisplayName("When a non-JWT token has no savedAtMillis fallback then it is invalid")
    fun isInvalidWhenTokenIsNotAJwtAndSavedAtIsZero() {
        assertFalse(
            sut.isValid(
                preference("not-a-jwt", savedAtMillis = 0L),
                nowMillis = nowMillis
            )
        )
    }

    @Test
    @DisplayName("When the payload is base64url encoded with or without padding then exp is parsed")
    fun parsesExpWithAndWithoutPadding() {
        val expSeconds = (nowMillis / 1000) + 3600

        val paddedExpiry = sut.getTokenExpiryMillis(jwtWithExp(expSeconds, padded = true))
        val unpaddedExpiry = sut.getTokenExpiryMillis(jwtWithExp(expSeconds, padded = false))

        assertEquals(expSeconds * 1000, paddedExpiry)
        assertEquals(expSeconds * 1000, unpaddedExpiry)
    }

    @Test
    @DisplayName("When the token has no exp then no expiry is returned")
    fun returnsNullExpiryWhenExpIsMissing() {
        assertNull(sut.getTokenExpiryMillis(jwtWithExp(null)))
    }
}
