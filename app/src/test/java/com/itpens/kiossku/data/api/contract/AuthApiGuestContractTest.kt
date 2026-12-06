@file:OptIn(ExperimentalCoroutinesApi::class)

package com.itpens.kiossku.data.api.contract

import au.com.dius.pact.consumer.MockServer
import au.com.dius.pact.consumer.dsl.DslPart
import au.com.dius.pact.consumer.dsl.PactBuilder
import au.com.dius.pact.consumer.dsl.PactDslJsonBody
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt
import au.com.dius.pact.consumer.junit5.PactTestFor
import au.com.dius.pact.core.model.V4Pact
import au.com.dius.pact.core.model.annotations.Pact
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(PactConsumerTestExt::class)
@DisplayName("AuthApi - guest contract")
class AuthApiGuestContractTest {

    @Pact(consumer = PactContract.CONSUMER, provider = PactContract.PROVIDER)
    fun guestTokenPact(builder : PactBuilder) : V4Pact =
        builder
            .given("a guest token can be issued")
            .expectsToReceiveHttpInteraction("a guest token is requested") { interaction ->
                interaction
                    .withRequest { request ->
                        request
                            .method("POST")
                            .path(PactContract.Auth.GUEST_PATH)
                    }
                    .willRespondWith { response ->
                        response
                            .status(200)
                            .headers(mapOf("Content-Type" to "application/json"))
                            .body(guestTokenResponseBody())
                    }
            }
            .toPact()

    @Test
    @PactTestFor(
        providerName = PactContract.PROVIDER,
        pactMethod = "guestTokenPact"
    )
    @DisplayName("When a guest token is requested then the API returns the access token")
    fun returnsAccessTokenWhenGuestTokenIsRequested(mockServer : MockServer) = runTest {
        val response = mockServer.createAuthApi().guest()

        assertTrue(response.isSuccessful)
        assertEquals(
            "guest-access-token",
            response.body()?.data?.token
        )
    }

    // message not included in DSL because it is optional
    private fun guestTokenResponseBody() : DslPart =
        PactDslJsonBody()
            .`object`("data")
            .stringType("access_token", "guest-access-token")
            .closeObject()!!
}
