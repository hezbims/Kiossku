package com.itpens.kiossku.data.model.register

import com.itpens.kiossku.domain.model.ExternalSystemError

sealed class RegisterNewUserError {
    data class Other(val error: ExternalSystemError) : RegisterNewUserError()
    data class Validation(val errors: List<RegisterNewUserValidationError>) : RegisterNewUserError()
}
