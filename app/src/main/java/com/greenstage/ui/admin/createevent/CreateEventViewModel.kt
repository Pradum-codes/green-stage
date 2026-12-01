package com.greenstage.ui.admin.createevent

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.greenstage.data.model.Event
import com.greenstage.data.repository.CommunityRepository
import com.greenstage.data.repository.EventRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class CreateEventViewModel(
    private val eventRepository: EventRepository,
    private val communityRepository: CommunityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateEventUiState())
    val uiState: StateFlow<CreateEventUiState> = _uiState.asStateFlow()

    fun loadEventForEditing(eventId: String) {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            val result = eventRepository.getEvent(eventId)
            if (result.isSuccess) {
                val event = result.getOrThrow()
                _uiState.value = CreateEventUiState(
                    initialEvent = event,
                    isEditMode = true,
                    isLoading = false
                )
            } else {
                _uiState.value = CreateEventUiState(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.message ?: "Failed to load event for editing."
                )
            }
        }
    }

    fun createEvent(
        title: String,
        description: String,
        category: String,
        venue: String,
        startAt: Long,
        endAt: Long,
        registrationDeadline: Long? = null,
        imageUrl: String? = null,
        isPublished: Boolean
    ) {
        saveEvent(
            context = null,
            eventIdToEdit = null,
            title = title,
            description = description,
            category = category,
            venue = venue,
            startAt = startAt,
            endAt = endAt,
            registrationDeadline = registrationDeadline,
            imageUri = null,
            imageUrl = imageUrl,
            isPublished = isPublished
        )
    }

    fun saveEvent(
        context: Context? = null,
        eventIdToEdit: String? = null,
        title: String,
        description: String,
        category: String,
        venue: String,
        startAt: Long,
        endAt: Long,
        registrationDeadline: Long? = null,
        imageUri: Uri? = null,
        imageUrl: String? = null,
        isPublished: Boolean
    ) {
        if (title.isBlank() || description.isBlank() || category.isBlank() || venue.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Title, description, category, and venue are required.")
            return
        }

        if (endAt <= startAt) {
            _uiState.value = _uiState.value.copy(errorMessage = "End time must be after start time.")
            return
        }

        if (registrationDeadline != null && registrationDeadline > startAt) {
            _uiState.value = _uiState.value.copy(errorMessage = "Registration deadline must be before or equal to event start time.")
            return
        }

        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            val communityResult = communityRepository.getOwnedCommunity()
            if (communityResult.isFailure) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = communityResult.exceptionOrNull()?.message ?: "Failed to get owned community."
                )
                return@launch
            }

            val community = communityResult.getOrThrow()
            var finalImageUrl = imageUrl?.trim()?.ifBlank { null }

            if (imageUri != null && context != null) {
                try {
                    finalImageUrl = uploadToCloudinary(context, imageUri)
                } catch (e: Exception) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Cloudinary upload failed: ${e.message}"
                    )
                    return@launch
                }
            }

            val now = System.currentTimeMillis()

            if (eventIdToEdit != null) {
                val existingEvent = _uiState.value.initialEvent
                val updatedEvent = Event(
                    id = eventIdToEdit,
                    title = title.trim(),
                    description = description.trim(),
                    category = category.trim(),
                    venue = venue.trim(),
                    startAt = startAt,
                    endAt = endAt,
                    registrationDeadline = registrationDeadline,
                    imageUrl = finalImageUrl ?: existingEvent?.imageUrl,
                    communityId = community.id,
                    createdBy = existingEvent?.createdBy ?: community.createdBy,
                    createdAt = existingEvent?.createdAt ?: now,
                    updatedAt = now,
                    isPublished = isPublished
                )

                val result = eventRepository.updateEvent(updatedEvent)
                if (result.isFailure) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Failed to update event."
                    )
                } else {
                    _uiState.value = CreateEventUiState(isSuccess = true)
                }
            } else {
                val newEvent = Event(
                    id = UUID.randomUUID().toString(),
                    title = title.trim(),
                    description = description.trim(),
                    category = category.trim(),
                    venue = venue.trim(),
                    startAt = startAt,
                    endAt = endAt,
                    registrationDeadline = registrationDeadline,
                    imageUrl = finalImageUrl,
                    communityId = community.id,
                    createdBy = community.createdBy,
                    createdAt = now,
                    updatedAt = now,
                    isPublished = isPublished
                )

                val result = eventRepository.createEvent(newEvent)
                if (result.isFailure) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Failed to create event."
                    )
                } else {
                    _uiState.value = CreateEventUiState(isSuccess = true)
                }
            }
        }
    }

    private suspend fun uploadToCloudinary(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val cloudName = "dsax7zaig"
        val uploadPreset = "green-stage-pre"

        val inputStream = context.contentResolver.openInputStream(uri) ?: error("Cannot open image stream")
        val bytes = inputStream.readBytes()
        inputStream.close()

        val url = URL("https://api.cloudinary.com/v1_1/$cloudName/image/upload")
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.doInput = true

        val boundary = "Boundary-" + System.currentTimeMillis()
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")

        val outputStream = DataOutputStream(connection.outputStream)

        // Write upload_preset field
        outputStream.writeBytes("--$boundary\r\n")
        outputStream.writeBytes("Content-Disposition: form-data; name=\"upload_preset\"\r\n\r\n")
        outputStream.writeBytes("$uploadPreset\r\n")

        // Write file field
        outputStream.writeBytes("--$boundary\r\n")
        outputStream.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"banner.jpg\"\r\n")
        outputStream.writeBytes("Content-Type: image/jpeg\r\n\r\n")
        outputStream.write(bytes)
        outputStream.writeBytes("\r\n")

        // End boundary
        outputStream.writeBytes("--$boundary--\r\n")
        outputStream.flush()
        outputStream.close()

        val responseCode = connection.responseCode
        if (responseCode == HttpURLConnection.HTTP_OK) {
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(response)
            json.getString("secure_url")
        } else {
            val errorResponse = connection.errorStream?.bufferedReader()?.use { it.readText() } ?: "Unknown error"
            error("Cloudinary upload failed ($responseCode): $errorResponse")
        }
    }

    fun resetState() {
        _uiState.value = CreateEventUiState()
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    class Factory(
        private val eventRepository: EventRepository,
        private val communityRepository: CommunityRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(CreateEventViewModel::class.java)) {
                return CreateEventViewModel(eventRepository, communityRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
