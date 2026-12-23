package com.example.myloveapp.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.myloveapp.data.api.DeepSeekApiService
import com.example.myloveapp.data.model.DeepSeekMessage
import com.example.myloveapp.data.model.DeepSeekRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import okhttp3.OkHttpClient
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.util.concurrent.TimeUnit

class DeepSeekRepository(context: Context) {

    companion object {
        private const val BASE_URL = "https://api.deepseek.com/"
        private const val PREFS_NAME = "MyLoveAppPrefs"
        private const val LEGACY_API_KEY = "deepseek_api_key"
        private const val ENCRYPTED_API_KEY = "deepseek_api_key_ciphertext"
        private const val API_KEY_IV = "deepseek_api_key_iv"
        private const val KEY_ALIAS = "mylove_deepseek_api_key_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }

    private val sharedPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Never log request/response bodies: requests contain the bearer API token.
    private val okHttpClient = OkHttpClient.Builder()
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

    /**
     * The API key is encrypted with an AES key held by Android Keystore.
     * A one-time migration encrypts keys saved by older app versions.
     */
    @Synchronized
    fun getApiKey(): String? {
        val ciphertext = sharedPrefs.getString(ENCRYPTED_API_KEY, null)
        val encodedIv = sharedPrefs.getString(API_KEY_IV, null)
        if (!ciphertext.isNullOrBlank() && !encodedIv.isNullOrBlank()) {
            return try {
                val iv = Base64.decode(encodedIv, Base64.NO_WRAP)
                val encrypted = Base64.decode(ciphertext, Base64.NO_WRAP)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
                String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
            } catch (_: Exception) {
                null
            }
        }

        // Migrate the legacy plaintext preference once, then remove it.
        val legacyKey = sharedPrefs.getString(LEGACY_API_KEY, null)
        if (legacyKey.isNullOrBlank()) return null
        return try {
            saveEncryptedApiKey(legacyKey)
            legacyKey
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun saveApiKey(apiKey: String) {
        if (apiKey.isBlank()) {
            check(
                sharedPrefs.edit()
                    .remove(LEGACY_API_KEY)
                    .remove(ENCRYPTED_API_KEY)
                    .remove(API_KEY_IV)
                    .commit()
            ) { "Could not clear the saved API key." }
            return
        }
        saveEncryptedApiKey(apiKey)
    }

    private fun saveEncryptedApiKey(apiKey: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val encrypted = cipher.doFinal(apiKey.toByteArray(StandardCharsets.UTF_8))
        val saved = sharedPrefs.edit()
            .putString(ENCRYPTED_API_KEY, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString(API_KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .remove(LEGACY_API_KEY)
            .commit()
        check(saved) { "Could not save the encrypted API key." }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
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
