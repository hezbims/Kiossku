package com.itpens.kiossku.data.api.contract

internal object PactContract {
    const val CONSUMER = "Kiossku-Android"
    const val PROVIDER = "Kiossku-Backend"

    object Auth {
        const val BASE_PATH = "/api/auth"
        const val GUEST_PATH = "$BASE_PATH/guest"
        const val REGISTER_PATH = "$BASE_PATH/register"
    }
}
