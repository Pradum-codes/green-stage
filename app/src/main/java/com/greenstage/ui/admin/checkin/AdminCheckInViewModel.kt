package com.greenstage.ui.admin.checkin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.greenstage.data.repository.RegistrationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AdminCheckInUiState(
    val isLoading: Boolean = false,
    val successMessage: String? = null,
    val errorMessage: String? = null
)

class AdminCheckInViewModel(
    private val registrationRepository: RegistrationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminCheckInUiState())
    val uiState: StateFlow<AdminCheckInUiState> = _uiState.asStateFlow()

    fun checkInParticipant(eventId: String, studentUid: String) {
        if (eventId.isBlank() || studentUid.isBlank()) {
            _uiState.value = AdminCheckInUiState(errorMessage = "Invalid ticket QR code format.")
            return
        }

        _uiState.value = AdminCheckInUiState(isLoading = true)

        viewModelScope.launch {
            val result = registrationRepository.checkInParticipant(eventId, studentUid)
            if (result.isSuccess) {
                _uiState.value = AdminCheckInUiState(successMessage = "Student successfully checked in!")
            } else {
                _uiState.value = AdminCheckInUiState(
                    errorMessage = result.exceptionOrNull()?.message ?: "Check-in failed."
                )
            }
        }
    }

    fun resetState() {
        _uiState.value = AdminCheckInUiState()
    }

    class Factory(
        private val registrationRepository: RegistrationRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AdminCheckInViewModel::class.java)) {
                return AdminCheckInViewModel(registrationRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
