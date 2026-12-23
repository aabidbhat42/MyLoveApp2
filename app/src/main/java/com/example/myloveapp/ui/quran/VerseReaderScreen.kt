package com.example.myloveapp.ui.quran

import android.media.MediaPlayer
import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myloveapp.models.QuranSurah
import com.example.myloveapp.models.QuranAyah
import com.example.myloveapp.services.RomanUrduTranslationService
import com.example.myloveapp.services.TranslationPreferenceRepository
import com.example.myloveapp.ui.theme.IslamicBlue
import com.example.myloveapp.ui.theme.IslamicGold

/**
 * Screen displaying all verses of a selected Surah
 * Includes Arabic text, translation toggle, and audio playback
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerseReaderScreen(
    surah: QuranSurah,
    isLoading: Boolean,
    translationLanguage: String,
    romanUrduService: RomanUrduTranslationService,
    onBack: () -> Unit,
    onToggleTranslation: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Get ayahs from surah
    val verses = surah.ayahs
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text(
                            text = surah.englishName,
                            color = IslamicBlue,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = surah.name,
                            fontSize = 14.sp,
                            color = IslamicBlue.copy(alpha = 0.7f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←", fontSize = 20.sp, color = IslamicBlue)
                    }
                },
                actions = {
                    // Translation toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = if (translationLanguage == TranslationPreferenceRepository.LANGUAGE_ENGLISH) "EN" else "UR",
                            fontSize = 12.sp,
                            color = IslamicBlue.copy(alpha = 0.7f)
                        )
                        Switch(
                            checked = translationLanguage == TranslationPreferenceRepository.LANGUAGE_ROMAN_URDU,
                            onCheckedChange = { onToggleTranslation() },
                            modifier = Modifier.size(width = 40.dp, height = 20.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
        ) {
            // Surah header info
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = IslamicGold.copy(alpha = 0.15f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "${surah.numberOfAyahs} Ayahs",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = IslamicBlue
                        )
                        Text(
                            text = "${surah.revelationType} Revelation",
                            fontSize = 12.sp,
                            color = IslamicBlue.copy(alpha = 0.7f),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    if (surah.englishNameTranslation.isNotEmpty()) {
                        Text(
                            text = surah.englishNameTranslation,
                            fontSize = 12.sp,
                            color = IslamicBlue.copy(alpha = 0.8f),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
            
            // Verses list
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = IslamicGold)
                }
            } else if (verses.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No verses available",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(verses) { index, ayah ->
                        VerseCard(
                            ayah = ayah,
                            surahNumber = surah.number,
                            surahName = surah.name,
                            surahNameEnglish = surah.englishName,
                            translationLanguage = translationLanguage,
                            romanUrduService = romanUrduService,
                            context = context
                        )
                    }
                }
            }
        }
    }
}

/**
 * Individual verse card showing Arabic text, translation, and audio button
 */
@Composable
fun VerseCard(
    ayah: QuranAyah,
    surahNumber: Int,
    surahName: String,
    surahNameEnglish: String,
    translationLanguage: String,
    romanUrduService: RomanUrduTranslationService,
    context: android.content.Context
) {
    var isPlaying by remember { mutableStateOf(false) }
    var mediaPlayer: MediaPlayer? by remember { mutableStateOf(null) }
    var displayedTranslation by remember { mutableStateOf(ayah.translation ?: "") }
    var romanUrduAvailable by remember { mutableStateOf(false) }

    // Load translation based on language preference
    LaunchedEffect(ayah, translationLanguage) {
        if (translationLanguage == TranslationPreferenceRepository.LANGUAGE_ROMAN_URDU) {
            // Fetch Roman Urdu translation (suspend function)
            val romanUrdu = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                romanUrduService.getTranslation(surahNumber, ayah.numberInSurah)
            }
            romanUrduAvailable = !romanUrdu.isNullOrBlank()
            displayedTranslation = romanUrdu ?: (ayah.translation ?: "")
        } else {
            // Use Sahih International English translation from the Quran data.
            romanUrduAvailable = false
            displayedTranslation = ayah.translation ?: ""
        }
    }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
                // Ayah number badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = IslamicGold.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "Ayah ${ayah.numberInSurah}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = IslamicBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    
                    // Audio play button
                    val audioUrl = ayah.audio
                        ?: "https://cdn.islamic.network/quran/audio/128/ar.alafasy/${ayah.number}.mp3"
                    
                    IconButton(
                        onClick = {
                            if (isPlaying) {
                                mediaPlayer?.release()
                                mediaPlayer = null
                                isPlaying = false
                            } else {
                                try {
                                    mediaPlayer = MediaPlayer().apply {
                                        setDataSource(audioUrl)
                                        prepareAsync()
                                        setOnPreparedListener {
                                            start()
                                            isPlaying = true
                                        }
                                        setOnCompletionListener {
                                            release()
                                            mediaPlayer = null
                                            isPlaying = false
                                        }
                                        setOnErrorListener { _, what, extra ->
                                            Log.e("QuranAudio", "Error: what=$what, extra=$extra")
                                            release()
                                            mediaPlayer = null
                                            isPlaying = false
                                            true
                                        }
                                    }
                                } catch (e: Exception) {
                                    Log.e("QuranAudio", "Error playing audio: ${e.message}")
                                }
                            }
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Text(
                            text = if (isPlaying) "⏸️" else "▶️",
                            fontSize = 20.sp
                        )
                    }
                }
                
                // Arabic text
                Text(
                    text = ayah.text,
                    fontSize = 22.sp,
                    textAlign = TextAlign.Right,
                    modifier = Modifier.fillMaxWidth(),
                    color = IslamicBlue,
                    lineHeight = 32.sp
                )
            
            // Translation
            if (displayedTranslation.isNotEmpty()) {
                Divider(
                    color = IslamicGold.copy(alpha = 0.3f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                Text(
                    text = when {
                        translationLanguage == TranslationPreferenceRepository.LANGUAGE_ROMAN_URDU && romanUrduAvailable -> "Roman Urdu meaning"
                        translationLanguage == TranslationPreferenceRepository.LANGUAGE_ROMAN_URDU -> "Roman Urdu not available for this ayah · showing English"
                        else -> "English translation · Sahih International"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = displayedTranslation,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Start,
                    color = Color.Black.copy(alpha = 0.8f),
                    lineHeight = 20.sp
                )
            }
            
            // Word-by-word meaning placeholder (for future expansion)
            // TODO: Integrate word-by-word analysis API (e.g., Tanzil API or similar)
            // This would show individual word meanings and root words
            // Example structure:
            // Row {
            //   for (word in verse.words) {
            //     Column {
            //       Text(word.arabic)
            //       Text(word.translation)
            //       Text(word.rootWord)
            //     }
            //   }
            // }
        }
        
        // Cleanup MediaPlayer when leaving
        DisposableEffect(Unit) {
            onDispose {
                mediaPlayer?.release()
                mediaPlayer = null
            }
        }
    }
}

