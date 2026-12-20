package com.itpens.kiossku.data.mapper

import com.itpens.kiossku.data.model.ApiError
import com.itpens.kiossku.data.model.register.RegisterNewUserValidationError
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

@DisplayName("RegisterErrorResponseToValidationErrors")
class RegisterValidationErrorResponseToErrorsMapperTest {

    private fun httpError(body : String) = ApiError.Http(
        body = body.toResponseBody("application/json".toMediaType()),
        statusCode = 422
    )

    private fun map(body : String) = httpError(body).toRegisterNewUserValidationErrors()

    companion object {
        @JvmStatic
        fun knownTypeMappings() : Stream<Arguments> = Stream.of(
            Arguments.of("EMAIL_INVALID", RegisterNewUserValidationError.Email.Invalid("msg")),
            Arguments.of(
                "EMAIL_ALREADY_USED",
                RegisterNewUserValidationError.Email.AlreadyRegistered("msg")
            ),
            Arguments.of(
                "PHONE_COUNTRY_CODE_INVALID",
                RegisterNewUserValidationError.PhoneCountryCode.Invalid("msg")
            ),
            Arguments.of(
                "PHONE_NUMBER_INVALID",
                RegisterNewUserValidationError.PhoneNumber.Invalid("msg")
            ),
            Arguments.of(
                "PHONE_NUMBER_ALREADY_USED",
                RegisterNewUserValidationError.PhoneNumber.AlreadyRegistered("msg")
            ),
            Arguments.of("PASSWORD_INVALID", RegisterNewUserValidationError.Password.Invalid("msg")),
            Arguments.of("FULL_NAME_EMPTY", RegisterNewUserValidationError.FullName.Empty("msg")),
            Arguments.of(
                "FULL_NAME_ALREADY_USED",
                RegisterNewUserValidationError.FullName.AlreadyRegistered("msg")
            )
        )
    }

    @DisplayName("When the error type is known then it maps to the matching field error")
    @ParameterizedTest(name = "When the error type is {0}")
    @MethodSource("knownTypeMappings")
    fun mapsKnownTypeToFieldError(
        type : String,
        expected : RegisterNewUserValidationError
    ) {
        val body = """{"errors": [{"type": "$type", "message": "msg"}]}"""

        assertEquals(listOf(expected), map(body))
    }

    @DisplayName("When the error type is unknown then it maps to an unknown validation error")
    @Test
    fun mapsUnknownTypeToUnknownValidationError() {
        val body = """{"errors": [{"type": "SOMETHING_ELSE", "message": "boom"}]}"""

        assertEquals(
            listOf(RegisterNewUserValidationError.Unknown("boom")),
            map(body)
        )
    }

    @DisplayName("When the error type is null then it maps to an unknown validation error")
    @Test
    fun mapsNullTypeToUnknownValidationError() {
        val body = """{"errors": [{"message": "boom"}]}"""

        assertEquals(
            listOf(RegisterNewUserValidationError.Unknown("boom")),
            map(body)
        )
    }

    @DisplayName("When there are no errors but a top-level message then it maps the message to an unknown validation error")
    @Test
    fun mapsTopLevelMessageToUnknownValidationErrorWhenErrorsAreAbsent() {
        val body = """{"message": "boom"}"""

        assertEquals(
            listOf(RegisterNewUserValidationError.Unknown("boom")),
            map(body)
        )
    }

    @DisplayName("When the body is empty then it maps to an unknown validation error without a message")
    @Test
    fun mapsEmptyBodyToUnknownValidationErrorWithoutMessage() {
        assertEquals(
            listOf(RegisterNewUserValidationError.Unknown("")),
            map("")
        )
    }

    @DisplayName("When the body is malformed then it maps to an unknown validation error without a message")
    @Test
    fun mapsMalformedBodyToUnknownValidationErrorWithoutMessage() {
        assertEquals(
            listOf(RegisterNewUserValidationError.Unknown("")),
            map("""{"errors": [""")
        )
    }

    @DisplayName("When known and unknown error types are mixed then it maps both entries")
    @Test
    fun mapsBothKnownAndUnknownErrorsWhenMixed() {
        val body = """
            {
              "errors": [
                {"type": "EMAIL_INVALID", "message": "bad email"},
                {"type": "SOMETHING_ELSE", "message": "weird"}
              ]
            }
        """.trimIndent()

        assertEquals(
            listOf(
                RegisterNewUserValidationError.Email.Invalid("bad email"),
                RegisterNewUserValidationError.Unknown("weird")
            ),
            map(body)
        )
    }
}
