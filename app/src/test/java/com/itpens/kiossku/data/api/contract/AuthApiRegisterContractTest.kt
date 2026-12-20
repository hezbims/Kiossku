@file:OptIn(ExperimentalCoroutinesApi::class)

package com.itpens.kiossku.data.api.contract

import au.com.dius.pact.consumer.MockServer
import au.com.dius.pact.consumer.dsl.DslPart
import au.com.dius.pact.consumer.dsl.Matchers.regexp
import au.com.dius.pact.consumer.dsl.PactBuilder
import au.com.dius.pact.consumer.dsl.PactDslJsonBody
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt
import au.com.dius.pact.consumer.junit5.PactTestFor
import au.com.dius.pact.core.model.V4Pact
import au.com.dius.pact.core.model.annotations.Pact
import com.google.gson.Gson
import com.itpens.kiossku.data.model.register.RegisterValidationErrorResponse
import com.itpens.kiossku.data.model.register.RegisterPost
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(PactConsumerTestExt::class)
@DisplayName("AuthApi - register contract")
class AuthApiRegisterContractTest {

    @Pact(consumer = PactContract.CONSUMER, provider = PactContract.PROVIDER)
    fun registerPact(builder : PactBuilder) : V4Pact =
        builder
            .given("a new user can be registered")
            .expectsToReceiveHttpInteraction("a registration request is accepted") { interaction ->
                interaction
                    .withRequest { request ->
                        request
                            .method("POST")
                            .path(PactContract.Auth.REGISTER_PATH)
                            .header(
                                "Content-Type",
                                regexp("application/json.*", "application/json")
                            )
                            .header(
                                "Idempotency-Key",
                                regexp(UUID_V4_REGEX, IDEMPOTENCY_KEY)
                            )
                            .body(registerRequestBody())
                    }
                    .willRespondWith { response ->
                        response.status(201)
                    }
            }
            .toPact()

    @Test
    @PactTestFor(
        providerName = PactContract.PROVIDER,
        pactMethod = "registerPact"
    )
    @DisplayName("When a registration request is accepted then the API returns a created response")
    fun returnsCreatedResponseWhenRegistrationIsAccepted(mockServer : MockServer) = runTest {
        val response = mockServer.createAuthApi().register(
            registerPost(),
            idempotencyKey = IDEMPOTENCY_KEY
        )

        assertTrue(response.isSuccessful)
        assertEquals(201, response.code())
        assertEquals(Unit, response.body())
    }

    @Pact(consumer = PactContract.CONSUMER, provider = PactContract.PROVIDER)
    fun invalidRegistrationPact(builder : PactBuilder) : V4Pact =
        builder
            .given("the registration data is invalid")
            .expectsToReceiveHttpInteraction("an invalid registration request is rejected") { interaction ->
                interaction
                    .withRequest { request ->
                        request
                            .method("POST")
                            .path(PactContract.Auth.REGISTER_PATH)
                            .header(
                                "Content-Type",
                                regexp("application/json.*", "application/json")
                            )
                            .header(
                                "Idempotency-Key",
                                regexp(UUID_V4_REGEX, IDEMPOTENCY_KEY)
                            )
                            .body(registerRequestBody())
                    }
                    .willRespondWith { response ->
                        response
                            .status(422)
                            .headers(mapOf("Content-Type" to "application/json"))
                            .body(invalidRegistrationResponseBody())
                    }
            }
            .toPact()

    @Test
    @PactTestFor(
        providerName = PactContract.PROVIDER,
        pactMethod = "invalidRegistrationPact"
    )
    @DisplayName("When a registration request is rejected then the API returns field errors")
    fun returnsFieldErrorsWhenRegistrationIsRejected(mockServer : MockServer) = runTest {
        val response = mockServer.createAuthApi().register(
            registerPost(),
            idempotencyKey = IDEMPOTENCY_KEY
        )

        assertFalse(response.isSuccessful)
        assertEquals(422, response.code())

        val errorResponse = Gson().fromJson(
            response.errorBody()?.string(),
            RegisterValidationErrorResponse::class.java
        )

        assertEquals("EMAIL_INVALID", errorResponse?.errors?.first()?.type)
        assertEquals("Email is invalid", errorResponse?.errors?.first()?.message)
    }

    @Pact(consumer = PactContract.CONSUMER, provider = PactContract.PROVIDER)
    fun rateLimitedRegistrationPact(builder : PactBuilder) : V4Pact =
        builder
            .given("the registration rate limit is exceeded")
            .expectsToReceiveHttpInteraction("a registration request is rate limited") { interaction ->
                interaction
                    .withRequest { request ->
                        request
                            .method("POST")
                            .path(PactContract.Auth.REGISTER_PATH)
                            .header(
                                "Content-Type",
                                regexp("application/json.*", "application/json")
                            )
                            .header(
                                "Idempotency-Key",
                                regexp(UUID_V4_REGEX, IDEMPOTENCY_KEY)
                            )
                            .body(registerRequestBody())
                    }
                    .willRespondWith { response ->
                        response.status(429)
                    }
            }
            .toPact()

    @Test
    @PactTestFor(
        providerName = PactContract.PROVIDER,
        pactMethod = "rateLimitedRegistrationPact"
    )
    @DisplayName("When a registration request is rate limited then the API returns 429 with an empty body")
    fun returnsRateLimitedResponseWhenRegistrationIsRateLimited(mockServer : MockServer) = runTest {
        val response = mockServer.createAuthApi().register(
            registerPost(),
            idempotencyKey = IDEMPOTENCY_KEY
        )

        assertFalse(response.isSuccessful)
        assertEquals(429, response.code())
        assertNull(response.body())
        assertTrue(response.errorBody()?.string().isNullOrEmpty())
    }

    @Pact(consumer = PactContract.CONSUMER, provider = PactContract.PROVIDER)
    fun serverErrorRegistrationPact(builder : PactBuilder) : V4Pact =
        builder
            .given("the registration service encounters an internal error")
            .expectsToReceiveHttpInteraction("a registration request fails with an internal error") { interaction ->
                interaction
                    .withRequest { request ->
                        request
                            .method("POST")
                            .path(PactContract.Auth.REGISTER_PATH)
                            .header(
                                "Content-Type",
                                regexp("application/json.*", "application/json")
                            )
                            .header(
                                "Idempotency-Key",
                                regexp(UUID_V4_REGEX, IDEMPOTENCY_KEY)
                            )
                            .body(registerRequestBody())
                    }
                    .willRespondWith { response ->
                        response.status(500)
                    }
            }
            .toPact()

    @Test
    @PactTestFor(
        providerName = PactContract.PROVIDER,
        pactMethod = "serverErrorRegistrationPact"
    )
    @DisplayName("When a registration request fails with an internal error then the API returns 500 with an empty body")
    fun returnsServerErrorResponseWhenRegistrationFailsWithInternalError(mockServer : MockServer) = runTest {
        val response = mockServer.createAuthApi().register(
            registerPost(),
            idempotencyKey = IDEMPOTENCY_KEY
        )

        assertFalse(response.isSuccessful)
        assertEquals(500, response.code())
        assertNull(response.body())
        assertTrue(response.errorBody()?.string().isNullOrEmpty())
    }

    private fun registerPost() = RegisterPost(
        fullName = "Budi Santoso",
        phoneNumber = "81234567890",
        email = "budi@example.com",
        password = "secret123",
    )

    private fun registerRequestBody() : DslPart =
        PactDslJsonBody()
            .stringType("full_name", "Budi Santoso")
            .stringType("phone_country_code", "62")
            .stringType("phone_number", "81234567890")
            .stringType("email", "budi@example.com")
            .stringType("password", "secret123")

    private fun invalidRegistrationResponseBody() : DslPart =
        PactDslJsonBody()
            .minArrayLike("errors", 1)
            .stringType("type", "EMAIL_INVALID")
            .stringType("message", "Email is invalid")
            .closeObject()!!
            .closeArray()!!

    private companion object {
        const val IDEMPOTENCY_KEY = "123e4567-e89b-42d3-a456-426614174000"

        const val UUID_V4_REGEX =
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}"
    }
}
