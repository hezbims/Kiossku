package com.itpens.kiossku.ui.screen.authentication.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.itpens.kiossku.R
import com.itpens.kiossku.data.model.login.LoginDto
import com.itpens.kiossku.domain.apiresponse.ApiResponse
import com.itpens.kiossku.domain.repo_interface.IAuthRepository
import com.itpens.kiossku.ui.utils.IToastDisplayer
import com.itpens.kiossku.ui.utils.UiResultWrapper
import com.itpens.kiossku.ui.utils.UiText
import com.itpens.kiossku.ui.utils.toUiResultWrapper
import com.itpens.kiossku.ui.utils.toUiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository : IAuthRepository,
    private val toastDisplayer : IToastDisplayer,
) : ViewModel(){
    private val _uiState = MutableStateFlow(LoginScreenUiState())
    val uiState = _uiState.asStateFlow()

    fun onEvent(event : LoginScreenEvent){
        when(event){
            is LoginScreenEvent.ChangeEmail ->
                _uiState.update { it.copy(email = event.newEmail) }
            is LoginScreenEvent.ChangePassword ->
                _uiState.update { it.copy(password = event.newPassword) }
            is LoginScreenEvent.ChangePasswordVisibility -> {
                val newValue = !_uiState.value.showPassword
                _uiState.update {
                    it.copy(showPassword = newValue)
                }
            }
            is LoginScreenEvent.Authenticate ->
                authenticate()
            LoginScreenEvent.EnterAsGuest ->
                enterAsGuest()
        }
    }

    private fun authenticate() {
        if (_uiState.value.loginResponse !is ApiResponse.Loading) {
            _uiState.update {
                it.copy(loginResponse = ApiResponse.Loading())
            }

            viewModelScope.launch(Dispatchers.IO) {
                val response = authRepository.login(
                    email = _uiState.value.email,
                    password = _uiState.value.password
                )

                _uiState.update { it.copy(loginResponse = response) }

                if (response is ApiResponse.Failure)
                    withContext(Dispatchers.Main) {
                        toastDisplayer(response.toLoginErrorMessage())
                    }
            }
        }
    }

    private fun enterAsGuest() {
        if (_uiState.value.guestEntry is UiResultWrapper.Loading) return

        _uiState.update { it.copy(guestEntry = UiResultWrapper.Loading) }

        viewModelScope.launch(Dispatchers.IO) {
            val result = authRepository.enterAsGuest()
                .toUiResultWrapper { error -> error.toUiText() }

            _uiState.update { it.copy(guestEntry = result) }

            if (result is UiResultWrapper.Failure) {
                withContext(Dispatchers.Main) {
                    toastDisplayer(result.error)
                }
            }
        }
    }

    fun doneLoggingIn() =
        _uiState.update {
            it.copy(loginResponse = ApiResponse.Failure())
        }

    fun doneEnteringGuest() =
        _uiState.update {
            it.copy(guestEntry = UiResultWrapper.Idle)
        }

    private fun ApiResponse.Failure<LoginDto>.toLoginErrorMessage() : UiText =
        when (errorCode) {
            HTTP_BAD_REQUEST,
            HTTP_UNAUTHORIZED -> UiText.Resource(R.string.login_invalid_credentials)

            null -> UiText.Resource(R.string.login_network_error)

            else -> UiText.Resource(R.string.external_system_error_unexpected)
        }

    private companion object {
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_UNAUTHORIZED = 401
    }
}

data class LoginScreenUiState(
    val email : String = "",
    val password : String = "",
    val showPassword : Boolean = false,
    val loginResponse : ApiResponse<LoginDto>? = null,
    val guestEntry : UiResultWrapper<Unit, UiText> = UiResultWrapper.Idle,
)

sealed class LoginScreenEvent{
    class ChangeEmail(val newEmail : String) : LoginScreenEvent()
    class ChangePassword(val newPassword : String) : LoginScreenEvent()
    object ChangePasswordVisibility : LoginScreenEvent()
    object Authenticate : LoginScreenEvent()
    object EnterAsGuest : LoginScreenEvent()
}
