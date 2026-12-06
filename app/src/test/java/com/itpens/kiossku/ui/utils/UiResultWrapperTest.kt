package com.itpens.kiossku.ui.utils

import com.itpens.kiossku.domain.model.ResultWrapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("UiResultWrapper")
class UiResultWrapperTest {

    @Test
    @DisplayName("When a successful ResultWrapper is converted then it becomes a successful UiResultWrapper")
    fun mapsSuccess() {
        val result = ResultWrapper.Success<Int, String>(data = 7)

        val mapped = result.toUiResultWrapper()

        assertEquals(UiResultWrapper.Success(7), mapped)
    }

    @Test
    @DisplayName("When a failed ResultWrapper is converted then it becomes a failed UiResultWrapper")
    fun mapsFailure() {
        val result = ResultWrapper.Failure<Int, String>(error = "boom")

        val mapped = result.toUiResultWrapper()

        assertEquals(UiResultWrapper.Failure("boom"), mapped)
    }

    @Test
    @DisplayName("When the error-mapping overload is used then the error is transformed")
    fun mapsFailureError() {
        val result = ResultWrapper.Failure<Int, String>(error = "boom")

        val mapped = result.toUiResultWrapper { error -> error.length }

        assertEquals(UiResultWrapper.Failure(4), mapped)
    }

    @Test
    @DisplayName("When mapData is applied then only success data is transformed")
    fun mapDataTransformsOnlySuccess() {
        assertEquals(
            UiResultWrapper.Success(14),
            UiResultWrapper.Success(7).mapData { it * 2 }
        )

        val failure : UiResultWrapper<Int, String> = UiResultWrapper.Failure("boom")
        assertEquals(
            UiResultWrapper.Failure("boom"),
            failure.mapData { it * 2 }
        )

        val idle : UiResultWrapper<Int, String> = UiResultWrapper.Idle
        assertSame(UiResultWrapper.Idle, idle.mapData { it * 2 })

        val loading : UiResultWrapper<Int, String> = UiResultWrapper.Loading
        assertSame(UiResultWrapper.Loading, loading.mapData { it * 2 })
    }
}
