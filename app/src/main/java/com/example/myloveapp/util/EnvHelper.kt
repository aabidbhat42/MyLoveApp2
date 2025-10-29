package com.example.myloveapp.util

import java.io.File

object EnvHelper {
    /**
     * Simple .env file parser for Android development.
     * In production, .env files are excluded from APK.
     * On user devices, .env will not exist, so this safely returns null.
     */
    private val envMap by lazy {
        try {
            // Try to find .env file in the project root
            val envFile = File(".env")
            val fileToRead = if (envFile.exists()) {
                envFile
            } else {
                // Try parent directory (project root from app module)
                File("../.env").takeIf { it.exists() }
            }
            
            fileToRead?.let { file ->
                val map = mutableMapOf<String, String>()
                file.readLines().forEach { line ->
                    val trimmed = line.trim()
                    // Skip comments and empty lines
                    if (trimmed.isNotBlank() && !trimmed.startsWith("#")) {
                        val equalIndex = trimmed.indexOf('=')
                        if (equalIndex > 0) {
                            val key = trimmed.substring(0, equalIndex).trim()
                            val value = trimmed.substring(equalIndex + 1).trim()
                                .removeSurrounding("\"")
                                .removeSurrounding("'")
                            map[key] = value
                        }
                    }
                }
                map
            } ?: emptyMap<String, String>()
        } catch (e: Exception) {
            // Silently fail if .env doesn't exist (normal in production)
            emptyMap<String, String>()
        }
    }
    
    fun getDeepSeekApiKey(): String? {
        return envMap["DEEPSEEK_API_KEY"]?.takeIf { 
            it.isNotBlank() && it != "your_api_key_here" && it != "<I will paste my real API key here later>"
        }
    }
}

