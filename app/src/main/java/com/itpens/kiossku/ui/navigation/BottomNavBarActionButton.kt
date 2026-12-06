package com.itpens.kiossku.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.FloatingActionButton
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddToPhotos
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.itpens.kiossku.R
import com.itpens.kiossku.domain.model.AuthState
import com.itpens.kiossku.route.AllRoute
import com.itpens.kiossku.ui.theme.GreenKiossku

@Composable
fun BottomNavBarActionButton(
    navController : NavHostController,
    showButton : Boolean,
    authState : AuthState,
){
    AnimatedVisibility(
        visible = showButton,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        FloatingActionButton(
            shape = CircleShape,
            backgroundColor = GreenKiossku,
            contentColor = Color.White,
            onClick = {
                when (authState) {
                    AuthState.Authenticated -> navController.replaceAndNavigate(
                        route = AllRoute.SubmitKios.root,
                        saveCurrentState = true,
                        restoreCurrentState = false
                    )
                    AuthState.Guest,
                    AuthState.LoggedOut -> navController.navigate(
                        AllRoute.Auth.Login.route
                    ) {
                        launchSingleTop = true
                    }
                }
            }
        ) {
            Icon(
                imageVector = Icons.Outlined.AddToPhotos,
                contentDescription = stringResource(
                    R.string.submit_kios_action_content_description
                ),
                modifier = Modifier
                    .size(24.dp)
            )
        }
    }
}
