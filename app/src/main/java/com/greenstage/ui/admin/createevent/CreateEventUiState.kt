package com.greenstage.ui.admin.createevent

import com.greenstage.data.model.Event

data class CreateEventUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isSuccess: Boolean = false,
    val initialEvent: Event? = null,
    val isEditMode: Boolean = false
)
