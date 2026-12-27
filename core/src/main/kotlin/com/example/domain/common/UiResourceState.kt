package com.example.domain.common

/**
 * Standardized asynchronous resource state for formulary, disease detail, Jan Aushadhi,
 * and prescription history surfaces.
 */
sealed interface UiResourceState<out T> {
    data object Loading : UiResourceState<Nothing>
    data class Success<T>(val data: T) : UiResourceState<T>
    data class Empty(val message: String) : UiResourceState<Nothing>
    data class Error(val message: String, val isRetryable: Boolean = true) : UiResourceState<Nothing>
}
