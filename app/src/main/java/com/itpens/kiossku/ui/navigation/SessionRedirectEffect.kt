package com.itpens.kiossku.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import com.itpens.kiossku.domain.SessionManager
import com.itpens.kiossku.domain.model.AuthState
import com.itpens.kiossku.route.AllRoute
import kotlinx.coroutines.flow.collectLatest

/**
 * Observes [SessionManager.authState].
 * When the state becomes [AuthState.LoggedOut] and the user is outside the auth graph,
 * the entire back stack is cleared and the user is redirected to the login page.
 *
 * The auth graph check prevents a user who is on Register/ConfirmEmail
 * from being kicked to Login on a lifecycle restart (no token = LoggedOut).
 *
 * Extracted from MainActivity as a composable so it is easy to test.
 */
@Composable
fun SessionRedirectEffect(
    navController : NavHostController,
    sessionManager : SessionManager,
){
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(navController, sessionManager){
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED){
            sessionManager.authState.collectLatest { authState ->
                val inAuthGraph = navController.currentBackStackEntry
                    ?.destination
                    ?.hierarchy
                    ?.any { it.route == AllRoute.Auth.root } == true

                if (authState == AuthState.LoggedOut && !inAuthGraph){
                    navController.replaceAndNavigate(AllRoute.Auth.Login.route)
                }
            }
        }
    }
}
