package com.itpens.kiossku.data.model.auth

/**
 * User profile data, separated from token data. Guests have no profile,
 * so this slot stays empty for guest sessions.
 */
data class UserProfilePreference(
    val userId : Int? = null,
    val fullName : String? = null,
    val email : String? = null,
    val profilePictureUrl : String? = null,
)
