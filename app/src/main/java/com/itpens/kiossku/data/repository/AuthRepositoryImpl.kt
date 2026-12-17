package com.itpens.kiossku.data.repository

import android.util.Log
import com.itpens.kiossku.data.api.AuthApi
import com.itpens.kiossku.data.model.ApiError
import com.itpens.kiossku.data.model.auth.FailedRefreshTokenError
import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.data.model.guest.GuestEntryError
import com.itpens.kiossku.data.model.login.LoginDto
import com.itpens.kiossku.data.model.register.RegisterNewUserError
import com.itpens.kiossku.data.model.register.RegisterPost
import com.itpens.kiossku.data.utils.safeApiCall
import com.itpens.kiossku.di.PlainAuthClient
import com.itpens.kiossku.domain.SessionManager
import com.itpens.kiossku.domain.apiresponse.ApiResponse
import com.itpens.kiossku.domain.mapper.Mapper
import com.itpens.kiossku.domain.model.AuthState
import com.itpens.kiossku.domain.model.ExternalSystemError
import com.itpens.kiossku.domain.model.ResultWrapper
import com.itpens.kiossku.domain.repo_interface.IAuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.net.HttpURLConnection
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val authApiClient : AuthApi,
    @param:PlainAuthClient private val plainAuthApi : AuthApi,
    private val registerErrorMapper : Mapper<ApiError.Http, List<RegisterNewUserError>>,
    private val sessionManager : SessionManager,
) : IAuthRepository {
    override suspend fun login(
        email : String,
        password : String
    ): ApiResponse<LoginDto> =
        try{
            val response = authApiClient.login(
                email = email,
                password = password
            )

            if (response.isSuccessful){
                val loginData = response.body()!!.loginData

                // One transition: token, profile, and session state together.
                sessionManager.onLoggedIn(
                    tokenData = TokenData(
                        accessToken = loginData.token,
                        refreshToken = null,
                    ),
                    userId = loginData.id,
                )

                ApiResponse.Success(data = response.body()!!)
            }
            else
                ApiResponse.Failure(errorCode = response.code())
        }catch (e : Exception){
            Log.e("qqqLoginError" , e.localizedMessage ?: "Unknown Error")
            ApiResponse.Failure()
        }

    override suspend fun register(
        registerBody : RegisterPost,
        idempotencyKey : UUID
    ): ResultWrapper<Unit, List<RegisterNewUserError>> {
        val result = safeApiCall {
            authApiClient.register(registerBody, idempotencyKey.toString())
        }

        return when (result) {
            is ResultWrapper.Success -> ResultWrapper.Success(Unit)
            is ResultWrapper.Failure -> ResultWrapper.Failure(
                result.error.toRegisterErrors()
            )
        }
    }

    private fun ApiError.toRegisterErrors(): List<RegisterNewUserError> =
        when (this) {
            is ApiError.Http -> registerErrorMapper.from(this)
            ApiError.Timeout -> listOf(
                RegisterNewUserError.Other(ExternalSystemError.Timeout)
            )
            ApiError.Network -> listOf(
                RegisterNewUserError.Other(ExternalSystemError.NetworkIssue)
            )
            is ApiError.Unknown -> listOf(
                RegisterNewUserError.Other(ExternalSystemError.Unexpected)
            )
        }

    override suspend fun enterAsGuest() : ResultWrapper<Unit, GuestEntryError> {
        // Do not overwrite a user session that has just logged in while the guest fetch is in flight.
        if (sessionManager.authState.value == AuthState.Authenticated)
            return ResultWrapper.Failure(GuestEntryError.Unexpected)

        val result = safeApiCall { plainAuthApi.guest() }

        return when (result) {
            is ResultWrapper.Success -> {
                val token = result.data.data?.token

                if (token.isNullOrBlank()) {
                    ResultWrapper.Failure(GuestEntryError.Unexpected)
                } else {
                    sessionManager.onEnteredGuest(
                        TokenData(
                            accessToken = token,
                            refreshToken = null,
                        )
                    )
                    ResultWrapper.Success(Unit)
                }
            }
            is ResultWrapper.Failure ->
                ResultWrapper.Failure(result.error.toGuestEntryError())
        }
    }

    private fun ApiError.toGuestEntryError() : GuestEntryError = when (this) {
        ApiError.Timeout -> GuestEntryError.Timeout
        ApiError.Network -> GuestEntryError.Network
        is ApiError.Http -> when {
            statusCode == 429 || statusCode >= 500 ->
                GuestEntryError.ServerUnavailable
            else ->
                GuestEntryError.Unexpected
        }
        is ApiError.Unknown -> GuestEntryError.Unexpected
    }

    override suspend fun sendEmailTokenConfirmation(email: String) : Flow<ApiResponse<Nothing>> =
        flow{
            emit(ApiResponse.Loading())
            try{
                val response = authApiClient.sendEmailTokenConfirmation(email)
                if (response.isSuccessful)
                    emit(ApiResponse.Success())
                else{
                    Log.e("qqqSendEmailTokenFailed" , "${response.errorBody()?.string()}")
                    emit(ApiResponse.Failure())
                }
            }catch (e : Exception){
                Log.e("qqqSendEmailError" , e.localizedMessage ?: "Unknown error")
                emit(ApiResponse.Failure())
            }
        }

    override suspend fun confirmEmail(token: String): Flow<ApiResponse<Nothing>> =
        flow {
            emit(ApiResponse.Loading())
            try{
                val response = authApiClient.confirmEmail(token)
                if (response.isSuccessful)
                    emit(ApiResponse.Success())
                else{
                    Log.e(
                        "qqqConfirmEmailFailed" ,
                        response.errorBody()?.string() ?: "Unknown error"
                    )
                    emit(ApiResponse.Failure(errorCode = response.code()))
                }
            }catch (e : Exception){
                Log.e("qqqConfirmEmailError" , e.localizedMessage ?: "Unknown error")
                emit(ApiResponse.Failure())
            }
        }

    override suspend fun refreshToken() : ResultWrapper<TokenData, FailedRefreshTokenError> {
        val refreshTokenResponse = safeApiCall { authApiClient.refreshToken() }

        if (refreshTokenResponse is ResultWrapper.Failure) {
            val error = refreshTokenResponse.error
            if (error is ApiError.Http && (
                error.statusCode == HttpURLConnection.HTTP_UNAUTHORIZED ||
                error.statusCode == HttpURLConnection.HTTP_BAD_REQUEST
            )){
                return ResultWrapper.Failure(FailedRefreshTokenError.InvalidRefreshToken)
            }

            return ResultWrapper.Failure(FailedRefreshTokenError.Other(error.toDomain()))
        }

        val tokenResponse = (refreshTokenResponse as ResultWrapper.Success).data.data
        val tokenData = TokenData(
            accessToken = tokenResponse.token,
            refreshToken = tokenResponse.refreshToken
        )

        sessionManager.onTokenRefreshed(tokenData)

        return ResultWrapper.Success(tokenData)
    }

    override suspend fun logout() : ApiResponse<Nothing> {
        // Capture the token before the local session is cleared.
        val authorizationHeader = sessionManager.getStoredAuthToken()
            ?.token?.accessToken
            ?.let { "Bearer $it" }

        // Clear the token, profile, and cookies first so the user is logged out
        // immediately even if the network is slow/offline. Navigation is handled by SessionRedirectEffect.
        sessionManager.onLoggedOut()

        return try {
            // Plain client + explicit header so this does not depend on the interceptor
            // that already sees the LoggedOut state.
            val response = plainAuthApi.logout(authorization = authorizationHeader)
            if (response.isSuccessful)
                ApiResponse.Success()
            else
                ApiResponse.Failure(errorCode = response.code())
        } catch (e : Exception) {
            Log.e("qqqLogoutError", e.localizedMessage ?: "Unknown Error")
            ApiResponse.Failure()
        }
    }
}
