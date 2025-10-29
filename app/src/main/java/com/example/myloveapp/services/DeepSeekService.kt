package com.example.myloveapp.services

import android.util.Log
import com.example.myloveapp.BuildConfig
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

/**
 * DeepSeek API Service
 * 
 * Sends POST requests to the DeepSeek API endpoint for chat completions.
 * Uses DEEPSEEK_API_KEY from BuildConfig (loaded from local.properties).
 * 
 * API Endpoint: https://api.deepseek.com/v1/chat/completions
 */
class DeepSeekService() {
    
    companion object {
        private const val API_URL = "https://api.deepseek.com/v1/chat/completions"
        private const val API_KEY_HEADER = "Authorization"
        private const val CONTENT_TYPE = "application/json"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
    
    private val gson = Gson()
    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        })
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    
    /**
     * Data class for the request body matching OpenAI's API format
     */
    data class ChatMessage(
        val role: String, // "user", "assistant", or "system"
        val content: String
    )
    
    data class ChatRequest(
        val model: String = "deepseek-chat",
        val messages: List<ChatMessage>,
        val temperature: Double = 0.7,
        val max_tokens: Int = 2000
    )
    
    /**
     * Response data classes
     */
    data class ChatResponse(
        val id: String,
        val choices: List<Choice>,
        val usage: Usage?
    )
    
    data class Choice(
        val message: ChatMessage,
        val finish_reason: String?
    )
    
    data class Usage(
        val prompt_tokens: Int,
        val completion_tokens: Int,
        val total_tokens: Int
    )
    
    /**
     * Error response data class
     */
    data class ErrorResponse(
        val error: ErrorDetail?
    )
    
    data class ErrorDetail(
        val message: String?,
        val type: String?,
        val code: String?
    )
    
    /**
     * Standardized API response wrapper for frontend
     */
    data class ApiResponse(
        val success: Boolean,
        val data: String? = null,
        val errorType: String? = null,
        val message: String? = null,
        val link: String? = null
    )
    
    /**
     * Sends a POST request to DeepSeek API and returns a standardized response
     * 
     * @param messages List of chat messages in conversation
     * @param model Model name (default: "deepseek-chat")
     * @param temperature Temperature for response randomness (default: 0.7)
     * @param apiKeyProvider Optional function to provide API key (for user-provided keys)
     * @return ApiResponse with success status and data or error information
     */
    suspend fun sendChatCompletion(
        messages: List<ChatMessage>,
        model: String = "deepseek-chat",
        temperature: Double = 0.7,
        apiKeyProvider: (() -> String?)? = null
    ): ApiResponse {
        return withContext(Dispatchers.IO) {
            try {
                // Get API key: priority: user-provided > BuildConfig (default)
                val apiKey = apiKeyProvider?.invoke()?.takeIf { it.isNotBlank() }
                    ?: BuildConfig.DEEPSEEK_API_KEY.takeIf { it.isNotBlank() }
                
                if (apiKey.isNullOrBlank()) {
                    throw Exception("DEEPSEEK_API_KEY not configured. Please set it in settings or local.properties file.")
                }
                
                // Prepare request body
                // Convert ChatMessage list to JSON format
                val messagesJson = messages.map { msg ->
                    mapOf("role" to msg.role, "content" to msg.content)
                }
                
                val requestBody = mapOf(
                    "model" to model,
                    "messages" to messagesJson,
                    "temperature" to temperature
                )
                val jsonBody = gson.toJson(requestBody)
                
                // Create HTTP request
                val request = Request.Builder()
                    .url(API_URL)
                    .addHeader(API_KEY_HEADER, "Bearer $apiKey")
                    .addHeader("Content-Type", CONTENT_TYPE)
                    .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                
                // Execute request
                val response = okHttpClient.newCall(request).execute()
                val responseBody = response.body?.string()
                
                // Handle HTTP 402 (Insufficient Balance) with structured JSON response
                if (response.code == 402) {
                    return@withContext ApiResponse(
                        success = false,
                        errorType = "InsufficientBalance",
                        message = "Your AI service balance is currently zero. Please top up your account to continue using the service.",
                        link = "https://platform.deepseek.com/billing"
                    )
                }
                
                // Handle other HTTP errors (log them and throw exceptions)
                if (!response.isSuccessful) {
                    // Log error for debugging (except 402 which is handled above)
                    Log.e("DeepSeekService", "API Error: HTTP ${response.code} - $responseBody")
                    handleApiError(response.code, responseBody)
                }
                
                if (responseBody == null) {
                    throw DeepSeekApiException.NetworkException("No response body received from API")
                }
                
                // Parse response
                val chatResponse = gson.fromJson(responseBody, ChatResponse::class.java)
                    ?: throw DeepSeekApiException.NetworkException("Failed to parse API response")
                
                // Extract AI's text output and return success response
                val aiResponse = chatResponse.choices.firstOrNull()?.message?.content ?: "No response"
                ApiResponse(
                    success = true,
                    data = aiResponse
                )
                
            } catch (e: DeepSeekApiException) {
                // Log and re-throw API exceptions as-is
                Log.e("DeepSeekService", "API Exception: ${e.javaClass.simpleName} - ${e.message}")
                throw e
            } catch (e: Exception) {
                // Log and wrap other exceptions
                Log.e("DeepSeekService", "Unexpected error: ${e.message}", e)
                throw DeepSeekApiException.NetworkException(
                    "Failed to get response from DeepSeek API: ${e.message ?: "Unknown error"}"
                )
            }
        }
    }
    
    /**
     * Handles API error responses and throws appropriate exceptions
     */
    private fun handleApiError(httpCode: Int, errorBody: String?) {
        // Try to parse error response for more details
        val errorMessage = try {
            if (!errorBody.isNullOrBlank()) {
                val errorResponse = gson.fromJson(errorBody, ErrorResponse::class.java)
                errorResponse?.error?.message ?: errorBody
            } else {
                "Unknown error"
            }
        } catch (e: Exception) {
            errorBody ?: "Unknown error"
        }
        
        // Throw specific exception based on HTTP status code
        when (httpCode) {
            401 -> throw DeepSeekApiException.UnauthorizedException(
                "Invalid API key. Please check your configuration. $errorMessage"
            )
            402 -> throw DeepSeekApiException.InsufficientBalanceException(
                "Your DeepSeek API balance is empty. Please top up your account."
            )
            429 -> throw DeepSeekApiException.RateLimitExceededException(
                "Too many requests. Please wait a moment."
            )
            in 400..499 -> throw DeepSeekApiException.ApiErrorException(
                "API error: $errorMessage",
                httpCode
            )
            in 500..599 -> throw DeepSeekApiException.ApiErrorException(
                "Server error: $errorMessage",
                httpCode
            )
            else -> throw DeepSeekApiException.ApiErrorException(
                "Unexpected error (HTTP $httpCode): $errorMessage",
                httpCode
            )
        }
    }
    
    /**
     * Convenience method to send a simple user message and get AI response
     * 
     * @param userMessage The user's message text
     * @param systemPrompt Optional system prompt (default: null)
     * @param conversationHistory Optional previous messages in conversation
     * @param apiKeyProvider Optional function to provide API key (for user-provided keys)
     * @return ApiResponse with success status and data or error information
     */
    suspend fun sendMessage(
        userMessage: String,
        systemPrompt: String? = null,
        conversationHistory: List<ChatMessage> = emptyList(),
        temperature: Double = 0.7,
        apiKeyProvider: (() -> String?)? = null
    ): ApiResponse {
        val messages = mutableListOf<ChatMessage>()
        
        // Add system prompt if provided
        if (!systemPrompt.isNullOrBlank()) {
            messages.add(ChatMessage(role = "system", content = systemPrompt))
        }
        
        // Add conversation history
        messages.addAll(conversationHistory)
        
        // Add user message
        messages.add(ChatMessage(role = "user", content = userMessage))
        
        return sendChatCompletion(messages, temperature = temperature, apiKeyProvider = apiKeyProvider)
    }
}

