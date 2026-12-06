package com.itpens.kiossku.data.model.auth

data class TokenData(
    val accessToken : String,
    val refreshToken : String? = null,
)
