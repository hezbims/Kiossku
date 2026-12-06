package com.itpens.kiossku.data.model.guest

import com.google.gson.annotations.SerializedName

data class GuestTokenResponse(
    @field:SerializedName("data")
    val data : GuestTokenData? = null,

    @field:SerializedName("message")
    val message : String? = null,
)

data class GuestTokenData(
    @field:SerializedName("access_token")
    val token : String,
)
