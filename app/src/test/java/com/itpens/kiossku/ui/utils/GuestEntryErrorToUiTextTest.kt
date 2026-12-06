package com.itpens.kiossku.ui.utils

import com.itpens.kiossku.R
import com.itpens.kiossku.data.model.guest.GuestEntryError
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("GuestEntryError.toUiText")
class GuestEntryErrorToUiTextTest {

    @Test
    @DisplayName("When the error is Network then it maps to the network issue string")
    fun mapsNetwork() {
        assertEquals(
            UiText.Resource(R.string.external_system_error_network_issue),
            GuestEntryError.Network.toUiText()
        )
    }

    @Test
    @DisplayName("When the error is Timeout then it maps to the timeout string")
    fun mapsTimeout() {
        assertEquals(
            UiText.Resource(R.string.external_system_error_timeout),
            GuestEntryError.Timeout.toUiText()
        )
    }

    @Test
    @DisplayName("When the error is ServerUnavailable then it maps to the service unavailable string")
    fun mapsServerUnavailable() {
        assertEquals(
            UiText.Resource(R.string.external_system_error_service_unavailable),
            GuestEntryError.ServerUnavailable.toUiText()
        )
    }

    @Test
    @DisplayName("When the error is Unexpected then it maps to the unexpected error string")
    fun mapsUnexpected() {
        assertEquals(
            UiText.Resource(R.string.external_system_error_unexpected),
            GuestEntryError.Unexpected.toUiText()
        )
    }
}
