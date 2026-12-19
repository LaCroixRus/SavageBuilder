package com.savagebuilder.app.viewmodel

sealed interface UiEvent {
    data class ShowMessage(
        val message: String,
        val isError: Boolean = false
    ) : UiEvent
}
