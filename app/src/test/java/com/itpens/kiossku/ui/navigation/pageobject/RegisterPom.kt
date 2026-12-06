package com.itpens.kiossku.ui.navigation.pageobject

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithText

class RegisterPom(private val composeRule : ComposeTestRule) {

    private val registerNode = composeRule.onNodeWithText("Register")

    fun assertIsDisplayed() {
        composeRule.waitForIdle()
        registerNode.assertIsDisplayed()
    }

    fun assertDoesNotExist() {
        composeRule.waitForIdle()
        registerNode.assertDoesNotExist()
    }
}
