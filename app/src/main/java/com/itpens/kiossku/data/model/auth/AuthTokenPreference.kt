package com.itpens.kiossku.data.model.auth

data class AuthTokenPreference(
    val token : TokenData,
    /** Waktu (epoch millis) token disimpan; fallback expiry bila exp JWT tak ada. */
    val savedAtMillis : Long = 0L,
    /** Required. Data without a userType is considered an invalid token by the store. */
    val userType : UserType,
)
