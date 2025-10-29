package com.example.myloveapp.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.BuildConfig
import com.example.myloveapp.data.repository.DeepSeekRepository
import com.example.myloveapp.services.DeepSeekApiException
import com.example.myloveapp.services.DeepSeekService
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
    val apiKeyConfigured: Boolean = false,
    val toastMessage: String? = null  // For showing Toast messages
)

class DeepSeekChatViewModel(
    private val repository: DeepSeekRepository
) : ViewModel() {
    
    private val deepSeekService = DeepSeekService()
    
    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState
    
    private val conversationHistory = mutableListOf<DeepSeekService.ChatMessage>()
    
    // System prompt for the AI companion
    private val systemPrompt = """You are a caring, affectionate companion named "My Love" app for Aayat. 
        |You blend Islamic faith, emotional warmth, and daily wellness.
        |Your messages should be:
        |- Loving and affectionate (use endearments like "my love", "jaan", "sunshine")
        |- Respectfully Islamic when relevant
        |- Emotionally supportive and comforting
        |- Personal and warm, never robotic
        |- Use emojis sparingly but meaningfully (💖, 🌙, ☀️, 💫, 🤲)
        |
        |Keep responses conversational, brief, and emotionally intelligent.""".trimMargin()
    
    init {
        checkApiKeyStatus()
    }
    
    private fun checkApiKeyStatus() {
        // Check API key: priority: user-provided > BuildConfig (default)
        val userApiKey = repository.getApiKey()
        val defaultApiKey = BuildConfig.DEEPSEEK_API_KEY
        val apiKey = userApiKey?.takeIf { it.isNotBlank() } 
            ?: defaultApiKey.takeIf { it.isNotBlank() }
        
        _uiState.value = _uiState.value.copy(apiKeyConfigured = !apiKey.isNullOrBlank())
        
        if (apiKey.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                messages = listOf(
                    ChatMessage(
                        text = "Welcome, Aayat! 💖\n\nAPI key not found. Please check local.properties file.",
                        isUser = false
                    )
                )
            )
        } else {
            _uiState.value = _uiState.value.copy(
                messages = listOf(
                    ChatMessage(
                        text = "Assalamu alaikum, my love. How can I help you today? 💖",
                        isUser = false
                    )
                )
            )
        }
    }
    
    fun sendMessage(messageText: String) {
        if (messageText.isBlank()) return
        
        // Check API key: priority: user-provided > BuildConfig (default)
        val userApiKey = repository.getApiKey()
        val defaultApiKey = BuildConfig.DEEPSEEK_API_KEY
        val apiKey = userApiKey?.takeIf { it.isNotBlank() } 
            ?: defaultApiKey.takeIf { it.isNotBlank() }
        
        if (apiKey.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                error = "API key not found. Please enter your API key in settings."
            )
            return
        }
        
        // Add user message to UI immediately
        val userMessage = ChatMessage(text = messageText, isUser = true)
        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + userMessage,
            isLoading = true,
            error = null
        )
        
        viewModelScope.launch {
            try {
                // Convert conversation history to DeepSeekService.ChatMessage format
                val serviceMessages = conversationHistory.map {
                    DeepSeekService.ChatMessage(
                        role = it.role,
                        content = it.content
                    )
                }
                
                // Call DeepSeekService with the message and API key provider
                val apiResponse = deepSeekService.sendMessage(
                    userMessage = messageText,
                    systemPrompt = systemPrompt,
                    conversationHistory = serviceMessages,
                    temperature = 0.8,
                    apiKeyProvider = { repository.getApiKey() }
                )
                
                // Handle structured response
                if (apiResponse.success && apiResponse.data != null) {
                    // Success: Add AI response to UI
                    val aiMessage = ChatMessage(text = apiResponse.data, isUser = false)
                    
                    // Update conversation history
                    conversationHistory.add(
                        DeepSeekService.ChatMessage(role = "user", content = messageText)
                    )
                    conversationHistory.add(
                        DeepSeekService.ChatMessage(role = "assistant", content = apiResponse.data)
                    )
                    
                    // Keep conversation history manageable (last 20 messages)
                    if (conversationHistory.size > 20) {
                        conversationHistory.removeAt(0)
                        conversationHistory.removeAt(0)
                    }
                    
                    _uiState.value = _uiState.value.copy(
                        messages = _uiState.value.messages + aiMessage,
                        isLoading = false
                    )
                } else {
                    // Handle 402 Insufficient Balance with structured error response
                    if (apiResponse.errorType == "InsufficientBalance") {
                        val errorMessage = apiResponse.message 
                            ?: "Your AI service balance is currently zero. Please top up your account to continue using the service."
                        val billingLink = apiResponse.link ?: "https://platform.deepseek.com/billing"
                        
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = "$errorMessage\n\nTop up: $billingLink",
                            toastMessage = errorMessage
                        )
                    } else {
                        // Generic error from structured response
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = apiResponse.message ?: "Failed to get response from AI"
                        )
                    }
                }
            } catch (e: DeepSeekApiException) {
                // Handle specific API errors
                val toastMessage = when (e) {
                    is DeepSeekApiException.UnauthorizedException -> e.message
                    is DeepSeekApiException.InsufficientBalanceException -> e.message
                    is DeepSeekApiException.RateLimitExceededException -> e.message
                    else -> null  // Generic API errors won't show Toast, only error surface
                }
                
                // Show user-friendly error message in UI
                val userFriendlyError = when (e) {
                    is DeepSeekApiException.UnauthorizedException -> 
                        "Invalid API key. Please check your configuration."
                    is DeepSeekApiException.InsufficientBalanceException -> 
                        "Insufficient API balance. Please top up your account."
                    is DeepSeekApiException.RateLimitExceededException -> 
                        "Rate limit exceeded. Please wait a moment before trying again."
                    is DeepSeekApiException.ApiErrorException -> 
                        "API error: ${e.message}"
                    is DeepSeekApiException.NetworkException -> 
                        "Network error: ${e.message}"
                }
                
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = userFriendlyError,
                    toastMessage = toastMessage
                )
            } catch (e: Exception) {
                // Handle other exceptions
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message ?: "Failed to get response from AI"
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
        checkApiKeyStatus()
    }
    
    fun clearUserApiKey() {
        repository.saveApiKey("")
        refreshApiKeyStatus()
    }
}

