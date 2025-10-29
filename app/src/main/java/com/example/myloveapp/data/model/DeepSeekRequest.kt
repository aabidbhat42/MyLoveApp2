package com.example.myloveapp.data.model

import com.google.gson.annotations.SerializedName

data class DeepSeekRequest(
    @SerializedName("model")
    val model: String = "deepseek-chat",
    @SerializedName("messages")
    val messages: List<DeepSeekMessage>,
    @SerializedName("temperature")
    val temperature: Double = 0.7,
    @SerializedName("max_tokens")
    val maxTokens: Int = 2000
)

data class DeepSeekMessage(
    @SerializedName("role")
    val role: String, // "user" or "assistant" or "system"
    @SerializedName("content")
    val content: String
)

data class DeepSeekResponse(
    @SerializedName("id")
    val id: String,
    @SerializedName("choices")
    val choices: List<DeepSeekChoice>,
    @SerializedName("usage")
    val usage: DeepSeekUsage?
)

data class DeepSeekChoice(
    @SerializedName("message")
    val message: DeepSeekMessage,
    @SerializedName("finish_reason")
    val finishReason: String?
)

data class DeepSeekUsage(
    @SerializedName("prompt_tokens")
    val promptTokens: Int,
    @SerializedName("completion_tokens")
    val completionTokens: Int,
    @SerializedName("total_tokens")
    val totalTokens: Int
)

