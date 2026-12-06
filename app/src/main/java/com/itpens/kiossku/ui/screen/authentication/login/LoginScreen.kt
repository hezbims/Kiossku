package com.itpens.kiossku.ui.screen.authentication.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.itpens.kiossku.R
import com.itpens.kiossku.domain.apiresponse.ApiResponse
import com.itpens.kiossku.route.AllRoute
import com.itpens.kiossku.ui.navigation.replaceAndNavigate
import com.itpens.kiossku.ui.screen.authentication.PasswordTextField
import com.itpens.kiossku.ui.theme.GreenKiossku
import com.itpens.kiossku.ui.theme.KiosskuTheme
import com.itpens.kiossku.ui.utils.UiResultWrapper

@Composable
fun LoginScreen(
    viewModel : LoginViewModel = hiltViewModel(),
    navController : NavHostController
){
    val uiState = viewModel.uiState.collectAsState().value

    LaunchedEffect(uiState.loginResponse, uiState.guestEntry) {
        when {
            uiState.loginResponse is ApiResponse.Success -> {
                navController.replaceAndNavigate(route = AllRoute.Home.root)
                viewModel.doneLoggingIn()
            }
            uiState.guestEntry is UiResultWrapper.Success -> {
                navController.replaceAndNavigate(route = AllRoute.Home.root)
                viewModel.doneEnteringGuest()
            }
        }
    }

    LoginScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        navigateToRegister = {
            navController.replaceAndNavigate(AllRoute.Auth.Register.route)
        }
    )
}

@Composable
private fun LoginScreen(
    uiState : LoginScreenUiState,
    onEvent : (LoginScreenEvent) -> Unit,
    navigateToRegister : () -> Unit
){
    Column(
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .fillMaxSize()
    ) {
        Image(
            painter = painterResource(id = R.drawable.kiossku_header),
            contentDescription = null,
            modifier = Modifier
                .padding(top = 56.dp)
                .width(176.dp)
                .height(44.dp)
                .align(Alignment.CenterHorizontally)
        )

        Text(
            text = stringResource(R.string.login_greeting),
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            modifier = Modifier
                .padding(top = 64.dp)
        )
        Text(
            text = stringResource(R.string.login_subtitle),
            fontSize = 12.sp
        )

        OutlinedTextField(
            value = uiState.email,
            onValueChange = { onEvent(LoginScreenEvent.ChangeEmail(it)) },
            placeholder = {
                Text(stringResource(R.string.login_email_placeholder))
            },
            modifier = Modifier
                .padding(top = 16.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        )

        PasswordTextField(
            value = uiState.password,
            onValueChange = { onEvent(LoginScreenEvent.ChangePassword(it)) },
            placeholder = {
                Text(stringResource(R.string.login_password_placeholder))
            },
            showPassword = uiState.showPassword,
            onChangeVisibility = {
                onEvent(LoginScreenEvent.ChangePasswordVisibility)
            },
            modifier = Modifier
                .padding(top = 16.dp)
                .fillMaxWidth(),
        )

        val isLoggingIn = uiState.loginResponse is ApiResponse.Loading
        val isEnteringGuest = uiState.guestEntry is UiResultWrapper.Loading
        val buttonsEnabled = !isLoggingIn && !isEnteringGuest

        Button(
            onClick = { onEvent(LoginScreenEvent.Authenticate) },
            modifier = Modifier
                .padding(top = 16.dp)
                .height(48.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            enabled = buttonsEnabled
        ) {
            if (isLoggingIn)
                CircularProgressIndicator()
            else
                Text(stringResource(R.string.login_button))
        }

        OutlinedButton(
            onClick = { onEvent(LoginScreenEvent.EnterAsGuest) },
            modifier = Modifier
                .padding(top = 12.dp)
                .height(48.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            enabled = buttonsEnabled
        ) {
            if (isEnteringGuest)
                CircularProgressIndicator()
            else
                Text(stringResource(R.string.login_guest_button))
        }

        val registerPrefix = stringResource(R.string.go_to_register, "")
        val registerSuffix = stringResource(R.string.go_to_register_spannable_text)
        val gotoRegisterText = remember(registerPrefix, registerSuffix) {
            buildAnnotatedString {
                append(registerPrefix)

                pushStringAnnotation(tag = "spanned text", annotation = "")
                withStyle(
                    style = SpanStyle(
                        color = GreenKiossku,
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append(registerSuffix)
                }
                pop()
            }
        }

        ClickableText(
            text = gotoRegisterText,
            onClick = { offset ->
                gotoRegisterText.getStringAnnotations(
                    tag = "spanned text",
                    start = offset,
                    end = offset
                ).firstOrNull()?.let {
                    navigateToRegister()
                }
            },
            modifier = Modifier
                .padding(top = 24.dp , bottom = 48.dp)
                .align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
@Preview
private fun LoginScreenPreview(){
    KiosskuTheme {
        Surface(
            modifier = Modifier
                .fillMaxSize()
        ) {
            LoginScreen(
                uiState = LoginScreenUiState(),
                onEvent = {},
                navigateToRegister = {}
            )
        }
    }
}
