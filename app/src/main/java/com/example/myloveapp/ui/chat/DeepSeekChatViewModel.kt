package com.example.myloveapp.ui.chat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.services.LocalCompanionService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val apiKeyConfigured: Boolean = true,
    val toastMessage: String? = null
)

class DeepSeekChatViewModel(
    context: Context? = null
) : ViewModel() {

    private val localCompanion = LocalCompanionService(context)

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState

    init {
        _uiState.value = _uiState.value.copy(
            apiKeyConfigured = true,
            messages = listOf(
                ChatMessage(
                    text = "Assalamu alaikum, my love. I'm here with you. I can answer from what I know, and look things up online when needed. How can I help? ❤️",
                    isUser = false
                )
            )
        )
    }

    fun sendMessage(messageText: String) {
        if (messageText.isBlank()) return

        val userMessage = ChatMessage(text = messageText, isUser = true)
        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + userMessage,
            isLoading = true,
            error = null
        )

        viewModelScope.launch {
            try {
                val reply = localCompanion.generateResponse(messageText)
                val aiMessage = ChatMessage(text = reply, isUser = false)

                _uiState.value = _uiState.value.copy(
                    messages = _uiState.value.messages + aiMessage,
                    isLoading = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message ?: "Something went wrong"
                )
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null, toastMessage = null)
    }

    fun clearToastMessage() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }

    fun refreshApiKeyStatus() {
        _uiState.value = _uiState.value.copy(apiKeyConfigured = true)
    }

    fun clearUserApiKey() {
        // No-op
    }
}
