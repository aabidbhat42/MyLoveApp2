package com.example.myloveapp.repository

import com.example.myloveapp.data.dao.PhotoDao
import com.example.myloveapp.data.models.PhotoMemory
import kotlinx.coroutines.flow.Flow

/**
 * Repository for photo memories
 */
class PhotoRepository(private val photoDao: PhotoDao) {
    
    fun getAllPhotos(): Flow<List<PhotoMemory>> = photoDao.getAllPhotos()
    
    suspend fun getAllPhotosList(): List<PhotoMemory> = photoDao.getAllPhotosList()
    
    suspend fun getPhotoById(id: Long): PhotoMemory? = photoDao.getPhotoById(id)
    
    suspend fun getRandomPhoto(): PhotoMemory? = photoDao.getRandomPhoto()
    
    suspend fun getPhotosByDateRange(startDate: Long, endDate: Long): List<PhotoMemory> = 
        photoDao.getPhotosByDateRange(startDate, endDate)
    
    suspend fun insertPhoto(photo: PhotoMemory): Long = photoDao.insertPhoto(photo)
    
    suspend fun updatePhoto(photo: PhotoMemory) = photoDao.updatePhoto(photo)
    
    suspend fun deletePhoto(photo: PhotoMemory) = photoDao.deletePhoto(photo)
    
    suspend fun deleteAllPhotos() = photoDao.deleteAllPhotos()
}

