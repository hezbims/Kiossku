package com.itpens.kiossku.data.model.register

sealed class RegisterNewUserValidationError {
    abstract val message: String

    sealed class Email : RegisterNewUserValidationError() {
        data class Invalid(override val message: String) : Email()
        data class AlreadyRegistered(override val message: String) : Email()
    }

    sealed class PhoneNumber : RegisterNewUserValidationError() {
        data class Invalid(override val message: String) : PhoneNumber()
        data class AlreadyRegistered(override val message: String) : PhoneNumber()
    }

    sealed class PhoneCountryCode : RegisterNewUserValidationError() {
        data class Invalid(override val message: String) : PhoneCountryCode()
    }

    sealed class Password : RegisterNewUserValidationError() {
        data class Invalid(override val message: String) : Password()
    }

    sealed class FullName : RegisterNewUserValidationError() {
        data class Empty(override val message: String) : FullName()
        data class AlreadyRegistered(override val message: String) : FullName()
    }

    data class Unknown(
        override val message: String = ""
    ) : RegisterNewUserValidationError()
}
