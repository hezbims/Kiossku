package com.itpens.kiossku.ui.utils

import com.itpens.kiossku.R
import com.itpens.kiossku.data.model.guest.GuestEntryError

fun GuestEntryError.toUiText() : UiText = when (this) {
    GuestEntryError.Network ->
        UiText.Resource(R.string.external_system_error_network_issue)
    GuestEntryError.Timeout ->
        UiText.Resource(R.string.external_system_error_timeout)
    GuestEntryError.ServerUnavailable ->
        UiText.Resource(R.string.external_system_error_service_unavailable)
    GuestEntryError.Unexpected ->
        UiText.Resource(R.string.external_system_error_unexpected)
}
