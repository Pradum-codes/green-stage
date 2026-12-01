package com.greenstage.ui.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.greenstage.data.repository.BookmarkRepository
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.RegistrationRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EventViewModel(
    private val eventRepository: EventRepository,
    private val registrationRepository: RegistrationRepository,
    private val bookmarkRepository: BookmarkRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<EventUiState>(EventUiState.Loading)
    val uiState: StateFlow<EventUiState> = _uiState.asStateFlow()

    fun loadEvent(eventId: String) {
        _uiState.value = EventUiState.Loading
        viewModelScope.launch {
            val eventResult = eventRepository.getEvent(eventId)
            if (eventResult.isFailure) {
                _uiState.value = EventUiState.Error(
                    eventResult.exceptionOrNull()?.message ?: "Failed to load event details."
                )
                return@launch
            }
            val event = eventResult.getOrThrow()

            val isRegisteredDeferred = async { registrationRepository.isRegistered(eventId).getOrDefault(false) }
            val isBookmarkedDeferred = async { bookmarkRepository.isBookmarked(eventId).getOrDefault(false) }
            val countDeferred = async { registrationRepository.getRegistrationCount(eventId).getOrDefault(0L) }
            val participantsDeferred = async { registrationRepository.getEventParticipants(eventId).getOrDefault(emptyList()) }

            val isRegistered = isRegisteredDeferred.await()
            val isBookmarked = isBookmarkedDeferred.await()
            val registrationCount = countDeferred.await()
            val participants = participantsDeferred.await()

            _uiState.value = EventUiState.Success(
                event = event,
                isRegistered = isRegistered,
                isBookmarked = isBookmarked,
                registrationCount = registrationCount,
                participants = participants
            )
        }
    }

    fun registerForEvent(eventId: String, context: android.content.Context? = null) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        _uiState.value = currentState.copy(isActionLoading = true, actionError = null)
        viewModelScope.launch {
            val result = registrationRepository.registerForEvent(eventId)
            if (result.isSuccess) {
                val countResult = registrationRepository.getRegistrationCount(eventId)
                _uiState.value = currentState.copy(
                    isRegistered = true,
                    registrationCount = countResult.getOrDefault(currentState.registrationCount + 1),
                    isActionLoading = false
                )
                context?.let { ctx ->
                    com.greenstage.notifications.EventReminderManager.scheduleReminder(
                        context = ctx,
                        eventId = currentState.event.id,
                        eventTitle = currentState.event.title,
                        venue = currentState.event.venue,
                        startAt = currentState.event.startAt
                    )
                }
            } else {
                _uiState.value = currentState.copy(
                    isActionLoading = false,
                    actionError = result.exceptionOrNull()?.message ?: "Failed to register."
                )
            }
        }
    }

    fun cancelRegistration(eventId: String, context: android.content.Context? = null) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        _uiState.value = currentState.copy(isActionLoading = true, actionError = null)
        viewModelScope.launch {
            val result = registrationRepository.cancelRegistration(eventId)
            if (result.isSuccess) {
                val countResult = registrationRepository.getRegistrationCount(eventId)
                _uiState.value = currentState.copy(
                    isRegistered = false,
                    registrationCount = countResult.getOrDefault(maxOf(0L, currentState.registrationCount - 1)),
                    isActionLoading = false
                )
                if (!currentState.isBookmarked && context != null) {
                    com.greenstage.notifications.EventReminderManager.cancelReminder(context, eventId)
                }
            } else {
                _uiState.value = currentState.copy(
                    isActionLoading = false,
                    actionError = result.exceptionOrNull()?.message ?: "Failed to cancel registration."
                )
            }
        }
    }

    fun addBookmark(eventId: String, context: android.content.Context? = null) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        _uiState.value = currentState.copy(isActionLoading = true, actionError = null)
        viewModelScope.launch {
            val result = bookmarkRepository.addBookmark(eventId)
            if (result.isSuccess) {
                _uiState.value = currentState.copy(
                    isBookmarked = true,
                    isActionLoading = false
                )
                context?.let { ctx ->
                    com.greenstage.notifications.EventReminderManager.scheduleReminder(
                        context = ctx,
                        eventId = currentState.event.id,
                        eventTitle = currentState.event.title,
                        venue = currentState.event.venue,
                        startAt = currentState.event.startAt
                    )
                }
            } else {
                _uiState.value = currentState.copy(
                    isActionLoading = false,
                    actionError = result.exceptionOrNull()?.message ?: "Failed to bookmark."
                )
            }
        }
    }

    fun removeBookmark(eventId: String, context: android.content.Context? = null) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        _uiState.value = currentState.copy(isActionLoading = true, actionError = null)
        viewModelScope.launch {
            val result = bookmarkRepository.removeBookmark(eventId)
            if (result.isSuccess) {
                _uiState.value = currentState.copy(
                    isBookmarked = false,
                    isActionLoading = false
                )
                if (!currentState.isRegistered && context != null) {
                    com.greenstage.notifications.EventReminderManager.cancelReminder(context, eventId)
                }
            } else {
                _uiState.value = currentState.copy(
                    isActionLoading = false,
                    actionError = result.exceptionOrNull()?.message ?: "Failed to remove bookmark."
                )
            }
        }
    }

    class Factory(
        private val eventRepository: EventRepository,
        private val registrationRepository: RegistrationRepository,
        private val bookmarkRepository: BookmarkRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(EventViewModel::class.java)) {
                return EventViewModel(eventRepository, registrationRepository, bookmarkRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
