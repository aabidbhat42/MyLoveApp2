package com.example.myloveapp.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.myloveapp.data.api.DeepSeekApiService
import com.example.myloveapp.data.model.DeepSeekMessage
import com.example.myloveapp.data.model.DeepSeekRequest
import com.example.myloveapp.util.EnvHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

class DeepSeekRepository(context: Context) {
    
    companion object {
        private const val BASE_URL = "https://api.deepseek.com/"
        private const val PREFS_NAME = "MyLoveAppPrefs"
        private const val KEY_API_KEY = "deepseek_api_key"
    }
    
    private val sharedPrefs: SharedPreferences = 
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        })
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    
    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    
    private val apiService: DeepSeekApiService = retrofit.create(DeepSeekApiService::class.java)
    
    fun getApiKey(): String? {
        // First, try to get from .env file (for development/secure storage)
        val envApiKey = EnvHelper.getDeepSeekApiKey()
        if (!envApiKey.isNullOrBlank() && envApiKey != "your_api_key_here") {
            return envApiKey
        }
        
        // Fall back to SharedPreferences (for runtime configuration)
        return sharedPrefs.getString(KEY_API_KEY, null)
    }
    
    fun saveApiKey(apiKey: String) {
        sharedPrefs.edit().putString(KEY_API_KEY, apiKey).apply()
    }
    
    suspend fun sendMessage(
        userMessage: String,
        conversationHistory: List<DeepSeekMessage> = emptyList()
    ): kotlin.Result<String> = withContext(Dispatchers.IO) {
        try {
            val apiKey = getApiKey()
            if (apiKey.isNullOrBlank()) {
                return@withContext kotlin.Result.failure(Exception("API key not set. Please configure in settings."))
            }
            
            // Build conversation history with system message
            val systemMessage = DeepSeekMessage(
                role = "system",
                content = """You are a caring, affectionate companion named "My Love" app for Aayat. 
                    |You blend Islamic faith, emotional warmth, and daily wellness.
                    |Your messages should be:
                    |- Loving and affectionate (use endearments like "my love", "jaan", "sunshine")
                    |- Respectfully Islamic when relevant
                    |- Emotionally supportive and comforting
                    |- Personal and warm, never robotic
                    |- Use emojis sparingly but meaningfully (💖, 🌙, ☀️, 💫, 🤲)
                    |
                    |Keep responses conversational, brief, and emotionally intelligent.""".trimMargin()
            )
            
            val messages = mutableListOf<DeepSeekMessage>()
            messages.add(systemMessage)
            messages.addAll(conversationHistory)
            messages.add(DeepSeekMessage(role = "user", content = userMessage))
            
            val request = DeepSeekRequest(
                model = "deepseek-chat",
                messages = messages,
                temperature = 0.8,
                maxTokens = 1000
            )
            
            val response = apiService.chatCompletion(
                authorization = "Bearer $apiKey",
                request = request
            )
            
            if (response.isSuccessful && response.body() != null) {
                val aiMessage = response.body()!!.choices.firstOrNull()?.message?.content
                if (aiMessage != null) {
                    return@withContext kotlin.Result.success(aiMessage)
                } else {
                    return@withContext kotlin.Result.failure(Exception("Empty response from AI"))
                }
            } else {
                val errorBody = response.errorBody()?.string() ?: "Unknown error"
                return@withContext kotlin.Result.failure(Exception("API Error: ${response.code()} - $errorBody"))
            }
        } catch (e: Exception) {
            return@withContext kotlin.Result.failure(e)
        }
    }
}

