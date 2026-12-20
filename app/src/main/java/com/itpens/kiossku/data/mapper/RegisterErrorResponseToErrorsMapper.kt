package com.itpens.kiossku.data.mapper

import com.google.gson.Gson
import com.itpens.kiossku.data.model.ApiError
import com.itpens.kiossku.data.model.register.RegisterErrorItem
import com.itpens.kiossku.data.model.register.RegisterNewUserValidationError
import com.itpens.kiossku.data.model.register.RegisterValidationErrorResponse

fun ApiError.Http.toRegisterNewUserValidationErrors(): List<RegisterNewUserValidationError> {
    val body = this.body?.string().orEmpty()

    val response = try {
        Gson().fromJson(body, RegisterValidationErrorResponse::class.java)
    } catch (_: Exception) {
        null
    }

    val items = response?.errors.orEmpty()

    if (items.isNotEmpty()) {
        return items.map { it.toRegisterNewUserValidationError() }
    }

    return listOf(
        RegisterNewUserValidationError.Unknown(
            message = response?.message.orEmpty()
        )
    )
}

private fun RegisterErrorItem.toRegisterNewUserValidationError(): RegisterNewUserValidationError =
    when (type) {
        "EMAIL_INVALID" -> RegisterNewUserValidationError.Email.Invalid(message.orEmpty())
        "EMAIL_ALREADY_USED" ->
            RegisterNewUserValidationError.Email.AlreadyRegistered(message.orEmpty())
        "PHONE_COUNTRY_CODE_INVALID" ->
            RegisterNewUserValidationError.PhoneCountryCode.Invalid(message.orEmpty())
        "PHONE_NUMBER_INVALID" ->
            RegisterNewUserValidationError.PhoneNumber.Invalid(message.orEmpty())
        "PHONE_NUMBER_ALREADY_USED" ->
            RegisterNewUserValidationError.PhoneNumber.AlreadyRegistered(message.orEmpty())
        "PASSWORD_INVALID" ->
            RegisterNewUserValidationError.Password.Invalid(message.orEmpty())
        "FULL_NAME_EMPTY" ->
            RegisterNewUserValidationError.FullName.Empty(message.orEmpty())
        "FULL_NAME_ALREADY_USED" ->
            RegisterNewUserValidationError.FullName.AlreadyRegistered(message.orEmpty())
        else -> RegisterNewUserValidationError.Unknown(
            message = message.orEmpty()
        )
    }
