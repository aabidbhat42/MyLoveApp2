package com.example.myloveapp.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity representing a photo memory
 * Stores metadata - actual photo file is stored in app's private folder
 */
@Entity(tableName = "photo_memories")
data class PhotoMemory(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val fileName: String, // Filename of the photo in private storage
    val caption: String = "", // Love note or caption
    val dateAdded: Long, // Timestamp when photo was added
    val dateTaken: Long? = null, // Original photo date (if available)
    val location: String? = null // Optional location/occasion
)

