package com.example.myloveapp.services

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoInSampleSizeTest {
    @Test
    fun downsamplesLargeLandscapeImageToRequestedMaximum() {
        assertEquals(8, calculatePhotoInSampleSize(4000, 3000, 512))
    }

    @Test
    fun downsamplesPortraitImageBasedOnItsLongestEdge() {
        assertEquals(8, calculatePhotoInSampleSize(3000, 4000, 512))
    }

    @Test
    fun keepsSmallImagesAtOriginalResolution() {
        assertEquals(1, calculatePhotoInSampleSize(400, 300, 512))
    }

    @Test
    fun usesOneSampleForInvalidDimensions() {
        assertEquals(1, calculatePhotoInSampleSize(0, 3000, 512))
        assertEquals(1, calculatePhotoInSampleSize(4000, 3000, 0))
    }

    @Test
    fun downsamplesToExactBoundary() {
        assertEquals(2, calculatePhotoInSampleSize(640, 480, 320))
    }
}
