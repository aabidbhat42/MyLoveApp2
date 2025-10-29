package com.example.myloveapp.data.api

import com.example.myloveapp.data.model.DeepSeekRequest
import com.example.myloveapp.data.model.DeepSeekResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface DeepSeekApiService {
    @POST("v1/chat/completions")
    suspend fun chatCompletion(
        @Header("Authorization") authorization: String,
        @Header("Content-Type") contentType: String = "application/json",
        @Body request: DeepSeekRequest
    ): Response<DeepSeekResponse>
}

