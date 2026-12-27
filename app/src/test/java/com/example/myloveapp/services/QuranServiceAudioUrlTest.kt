package com.example.myloveapp.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuranServiceAudioUrlTest {
    private val service = QuranService()

    @Test
    fun mapsSurahAndAyahToGlobalRecitationNumber() {
        assertEquals(
            "https://cdn.islamic.network/quran/audio/128/ar.alafasy/262.mp3",
            service.getAudioUrl(surah = 2, ayah = 255)
        )
    }

    @Test
    fun mapsTheLastAyahToTheLastGlobalRecitationNumber() {
        assertEquals(
            "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6236.mp3",
            service.getAudioUrl(surah = 114, ayah = 6)
        )
    }

    @Test
    fun rejectsInvalidSurahOrAyahNumbers() {
        assertNull(service.getAudioUrl(surah = 0, ayah = 1))
        assertNull(service.getAudioUrl(surah = 1, ayah = 8))
        assertNull(service.getAudioUrl(surah = 115, ayah = 1))
    }
}
