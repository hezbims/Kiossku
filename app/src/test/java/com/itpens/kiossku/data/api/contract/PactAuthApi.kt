package com.itpens.kiossku.data.api.contract

import au.com.dius.pact.consumer.MockServer
import com.itpens.kiossku.data.api.AuthApi
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

internal fun MockServer.createAuthApi() : AuthApi =
    Retrofit.Builder()
        .baseUrl("${getUrl()}${PactContract.Auth.BASE_PATH}/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(AuthApi::class.java)
