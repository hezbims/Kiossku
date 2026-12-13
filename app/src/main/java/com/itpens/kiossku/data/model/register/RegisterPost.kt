package com.itpens.kiossku.data.model.register

import com.google.gson.annotations.SerializedName

data class RegisterPost(
    @field:SerializedName("full_name")
    val fullName : String,

    @field:SerializedName("phone_country_code")
    val phoneCountryCode : String = "62",

    @field:SerializedName("phone_number")
    val phoneNumber : String,

    @field:SerializedName("email")
    val email : String,

    @field:SerializedName("password")
    val password : String
)
