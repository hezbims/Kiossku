package com.itpens.kiossku.data.model.guest

sealed interface GuestEntryError {
    object Network : GuestEntryError
    object Timeout : GuestEntryError
    object ServerUnavailable : GuestEntryError
    object Unexpected : GuestEntryError
}
