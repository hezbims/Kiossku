@file:Suppress("FunctionName")

package com.itpens.kiossku.ui.navigation

import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navigation
import com.itpens.kiossku.data.model.auth.AuthTokenPreference
import com.itpens.kiossku.data.model.auth.TokenData
import com.itpens.kiossku.data.model.auth.UserType
import com.itpens.kiossku.domain.FakeSessionCookieStore
import com.itpens.kiossku.domain.FakeSessionStore
import com.itpens.kiossku.domain.SessionManager
import com.itpens.kiossku.route.AllRoute
import com.itpens.kiossku.ui.navigation.pageobject.HomePom
import com.itpens.kiossku.ui.navigation.pageobject.LoginPom
import com.itpens.kiossku.ui.navigation.pageobject.RegisterPom
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Tests automatic redirection when [SessionManager.authState] becomes LoggedOut.
 * Runs on the JVM via Robolectric (not an emulator).
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SessionRedirectEffectTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var sessionManager : SessionManager
    private lateinit var navController : NavHostController

    private val homePom by lazy { HomePom(composeRule) }
    private val loginPom by lazy { LoginPom(composeRule) }
    private val registerPom by lazy { RegisterPom(composeRule) }

    private fun userToken() = AuthTokenPreference(
        token = TokenData(accessToken = "userToken"),
        savedAtMillis = 1_000L,
        userType = UserType.USER,
    )

    private fun guestToken() = AuthTokenPreference(
        token = TokenData(accessToken = "guestToken"),
        savedAtMillis = 1_000L,
        userType = UserType.GUEST,
    )

    private fun start(
        initialToken : AuthTokenPreference? = null,
        startDestination : String = AllRoute.Home.root,
    ) {
        sessionManager = SessionManager(
            sessionStore = FakeSessionStore(initialToken = initialToken),
            sessionCookieStore = FakeSessionCookieStore(),
        )

        composeRule.setContent {
            TestGraph(startDestination = startDestination)
        }

        composeRule.waitForIdle()
    }

    @Composable
    private fun TestGraph(startDestination : String) {
        navController = rememberNavController()

        NavHost(
            navController = navController,
            startDestination = startDestination
        ) {
            composable(AllRoute.Home.root) { Text("Home") }

            navigation(
                route = AllRoute.Auth.root,
                startDestination = AllRoute.Auth.Login.route
            ) {
                composable(AllRoute.Auth.Login.route) { Text("Login") }
                composable(AllRoute.Auth.Register.route) { Text("Register") }
            }
        }

        // SessionRedirectEffect is installed as in MainActivity
        SessionRedirectEffect(
            navController = navController,
            sessionManager = sessionManager
        )
    }

    @Test
    fun `When there is no token then the login screen is displayed`() {
        start(initialToken = null)

        loginPom.assertIsDisplayed()
        homePom.assertDoesNotExist()
    }

    @Test
    fun `When the user has a token then the home screen is displayed`() {
        start(initialToken = userToken())

        homePom.assertIsDisplayed()
        loginPom.assertDoesNotExist()
    }

    @Test
    fun `When the user is a guest then the home screen is displayed`() {
        start(initialToken = guestToken())

        homePom.assertIsDisplayed()
        loginPom.assertDoesNotExist()
    }

    @Test
    fun `When the app starts inside the auth graph while logged out then it stays in the auth graph`() {
        start(
            initialToken = null,
            startDestination = AllRoute.Auth.root,
        )

        loginPom.assertIsDisplayed()

        composeRule.runOnUiThread {
            navController.navigate(AllRoute.Auth.Register.route)
        }
        composeRule.waitForIdle()

        registerPom.assertIsDisplayed()
        loginPom.assertDoesNotExist()
    }

    @Test
    fun `When logging out from the register screen then it does not redirect to login`() {
        start(initialToken = userToken())

        homePom.assertIsDisplayed()

        composeRule.runOnUiThread {
            navController.navigate(AllRoute.Auth.Register.route)
        }
        composeRule.waitForIdle()
        registerPom.assertIsDisplayed()

        sessionManager.onLoggedOut()
        composeRule.waitForIdle()

        registerPom.assertIsDisplayed()
        loginPom.assertDoesNotExist()
    }

    @Test
    fun `When logging out from a non auth screen then it redirects to login`() {
        start(initialToken = userToken())

        homePom.assertIsDisplayed()

        sessionManager.onLoggedOut()
        composeRule.waitForIdle()

        loginPom.assertIsDisplayed()
        homePom.assertDoesNotExist()
    }
}
