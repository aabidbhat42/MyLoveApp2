package com.example.myloveapp.services

/**
 * Custom exception for DeepSeek API errors with specific error types
 */
sealed class DeepSeekApiException(
    message: String,
    val httpCode: Int? = null
) : Exception(message) {
    
    /**
     * HTTP 401 - Unauthorized: Invalid or missing API key
     */
    class UnauthorizedException(message: String = "Invalid API key. Please check your configuration.")
        : DeepSeekApiException(message, 401)
    
    /**
     * HTTP 402 - Payment Required: Insufficient balance
     */
    class InsufficientBalanceException(message: String = "Your DeepSeek API balance is empty. Please top up your account.")
        : DeepSeekApiException(message, 402)
    
    /**
     * HTTP 429 - Too Many Requests: Rate limit exceeded
     */
    class RateLimitExceededException(message: String = "Too many requests. Please wait a moment.")
        : DeepSeekApiException(message, 429)
    
    /**
     * Other API errors (4xx, 5xx)
     */
    class ApiErrorException(
        message: String,
        httpCode: Int
    ) : DeepSeekApiException(message, httpCode)
    
    /**
     * Network or connection errors
     */
    class NetworkException(message: String = "Network error. Please check your connection.")
        : DeepSeekApiException(message)
}

