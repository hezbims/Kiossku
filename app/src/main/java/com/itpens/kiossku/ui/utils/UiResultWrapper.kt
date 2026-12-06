package com.itpens.kiossku.ui.utils

import com.itpens.kiossku.domain.model.ResultWrapper

/**
 * UI state that has Idle/Loading, so presentation code is not forced to use
 * raw [ResultWrapper] (which only has Success/Failure).
 *
 * Uses `object` (not `data object`) because the project still targets Kotlin 1.7.20.
 * The `out` variance allows [Idle] and [Loading] to be used for any type.
 */
sealed interface UiResultWrapper<out T, out E> {
    object Idle : UiResultWrapper<Nothing, Nothing>
    object Loading : UiResultWrapper<Nothing, Nothing>
    data class Success<T>(val data : T) : UiResultWrapper<T, Nothing>
    data class Failure<E>(val error : E) : UiResultWrapper<Nothing, E>
}

/** Basic mapping: the error keeps its original type. */
fun <T, E> ResultWrapper<T, E>.toUiResultWrapper() : UiResultWrapper<T, E> =
    when (this) {
        is ResultWrapper.Success -> UiResultWrapper.Success(data)
        is ResultWrapper.Failure -> UiResultWrapper.Failure(error)
    }

/** Mapping that also transforms the error into a UI type (e.g. UiText). */
fun <T, E, F> ResultWrapper<T, E>.toUiResultWrapper(
    mapError : (E) -> F
) : UiResultWrapper<T, F> =
    when (this) {
        is ResultWrapper.Success -> UiResultWrapper.Success(data)
        is ResultWrapper.Failure -> UiResultWrapper.Failure(mapError(error))
    }

/** Transforms success data without touching other states. */
fun <T, E, R> UiResultWrapper<T, E>.mapData(
    transform : (T) -> R
) : UiResultWrapper<R, E> =
    when (this) {
        UiResultWrapper.Idle -> UiResultWrapper.Idle
        UiResultWrapper.Loading -> UiResultWrapper.Loading
        is UiResultWrapper.Success -> UiResultWrapper.Success(transform(data))
        is UiResultWrapper.Failure -> UiResultWrapper.Failure(error)
    }
