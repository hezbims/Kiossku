package com.itpens.kiossku.domain.model

/**
 * Exclusive session state: only one active token at a time.
 * Uses `object` (not `data object`) because the project still targets Kotlin 1.7.20.
 */
sealed interface AuthState {
    object Authenticated : AuthState
    object Guest : AuthState
    object LoggedOut : AuthState
}
