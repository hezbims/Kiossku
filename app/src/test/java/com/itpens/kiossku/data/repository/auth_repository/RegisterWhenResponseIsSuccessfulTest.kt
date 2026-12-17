@file:OptIn(ExperimentalCoroutinesApi::class)

package com.itpens.kiossku.data.repository.auth_repository

import com.itpens.kiossku.data.api.AuthApi
import com.itpens.kiossku.data.mapper.RegisterErrorResponseToErrorsMapper
import com.itpens.kiossku.data.model.register.RegisterPost
import com.itpens.kiossku.data.repository.AuthRepositoryImpl
import com.itpens.kiossku.domain.model.ResultWrapper
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import retrofit2.Response
import java.util.UUID

@DisplayName("AuthRepositoryImpl - register - successful response")
class RegisterWhenResponseIsSuccessfulTest {

    private lateinit var authApiClient : AuthApi
    private lateinit var sut : AuthRepositoryImpl

    @BeforeEach
    fun setup() {
        authApiClient = mockk()
        sut = AuthRepositoryImpl(
            authApiClient = authApiClient,
            plainAuthApi = mockk(relaxed = true),
            registerErrorMapper = RegisterErrorResponseToErrorsMapper(),
            sessionManager = mockk(relaxed = true)
        )
    }

    private fun registerPost() = RegisterPost(
        fullName = "Budi",
        phoneNumber = "81234567890",
        email = "budi@example.com",
        password = "secret123",
    )

    @DisplayName("When registration succeeds then it returns a successful result and forwards the request body")
    @Test
    fun returnsSuccessAndForwardsRequestBodyWhenResponseIsSuccessful() = runTest {
        val post = registerPost()
        val idempotencyKey = UUID.fromString("123e4567-e89b-42d3-a456-426614174000")
        val capturedPost = slot<RegisterPost>()
        val capturedIdempotencyKey = slot<String>()

        coEvery {
            authApiClient.register(capture(capturedPost), capture(capturedIdempotencyKey))
        } returns Response.success(Unit)

        val result = sut.register(post, idempotencyKey)

        assertTrue(result is ResultWrapper.Success)
        assertEquals(Unit, (result as ResultWrapper.Success).data)
        coVerify(exactly = 1) { authApiClient.register(any(), any()) }
        assertEquals(post, capturedPost.captured)
        assertEquals(idempotencyKey.toString(), capturedIdempotencyKey.captured)
    }
}
