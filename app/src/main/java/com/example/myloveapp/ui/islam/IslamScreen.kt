package com.example.myloveapp.ui.islam

import android.media.MediaPlayer
import android.util.Log
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myloveapp.services.QuranService
import com.example.myloveapp.ui.islam.IslamViewModel
import com.example.myloveapp.ui.theme.IslamicBlue
import com.example.myloveapp.ui.theme.IslamicGold
import com.example.myloveapp.ui.theme.IslamicGoldDark
import kotlinx.coroutines.*
import java.io.IOException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslamScreen(
    viewModel: IslamViewModel,
    onBack: () -> Unit = {},
    onQuranClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Islam", color = IslamicBlue) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←", fontSize = 20.sp)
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
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White,
                            Color(0xFFF5F5F5),
                            Color(0xFFE8F4F8)
                        )
                    )
                )
                .verticalScroll(rememberScrollState())
        ) {
        // Header with gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            IslamicGold.copy(alpha = 0.3f),
                            IslamicBlue.copy(alpha = 0.2f)
                        )
                    )
                )
                .padding(24.dp)
        ) {
            Column {
                Text(
                    text = "Islam",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = IslamicBlue
                )
                Text(
                    text = "A source of guidance and peace",
                    fontSize = 14.sp,
                    color = IslamicBlue.copy(alpha = 0.7f)
                )
            }
        }
        
                  // Quran Reader Button
                  Card(
                      modifier = Modifier
                          .fillMaxWidth()
                          .padding(horizontal = 16.dp),
                      onClick = onQuranClick,
                      colors = CardDefaults.cardColors(
                          containerColor = IslamicBlue.copy(alpha = 0.1f)
                      ),
                      shape = RoundedCornerShape(16.dp)
                  ) {
                      Row(
                          modifier = Modifier
                              .fillMaxWidth()
                              .padding(20.dp),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically
                      ) {
                          Column {
                              Text(
                                  text = "📖 Complete Quran",
                                  fontSize = 18.sp,
                                  fontWeight = FontWeight.Bold,
                                  color = IslamicBlue
                              )
                              Text(
                                  text = "Read all 114 Surahs",
                                  fontSize = 14.sp,
                                  color = IslamicBlue.copy(alpha = 0.7f),
                                  modifier = Modifier.padding(top = 4.dp)
                              )
                          }
                          Text("→", fontSize = 24.sp, color = IslamicBlue)
                      }
                  }
                  
                  Spacer(modifier = Modifier.height(16.dp))
                  
                  // Daily Verse Section
                  DailyVerseSection(
                      verse = uiState.dailyVerse,
                      isLoading = uiState.isLoadingVerse,
                      onRefresh = { viewModel.refreshDailyVerse() },
                      quranService = remember { QuranService() },
                      context = context,
                      displayedTranslation = uiState.displayedTranslation,
                      translationLanguage = uiState.translationLanguage,
                      onToggleTranslation = { viewModel.toggleTranslationLanguage() }
                  )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Prayer Times Section
        PrayerTimesSection(
            prayerTimes = uiState.prayerTimes,
            isLoading = uiState.isLoadingPrayers,
            city = uiState.prayerCity,
            country = uiState.prayerCountry,
            error = uiState.prayerError,
            onLocationSave = { city, country -> viewModel.setLocation(city, country) },
            onRefresh = { viewModel.loadPrayerTimes() }
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Spacer(modifier = Modifier.height(16.dp))

        DailyDuaTasbihSection()

        Spacer(modifier = Modifier.height(16.dp))

        // Bedtime Verse Feature
        BedtimeVerseSection(
            quranService = remember { QuranService() },
            context = context
        )
        
        // Error message
        uiState.error?.let { error ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.clearError() }) {
                        Text("Dismiss")
                    }
                }
            }
        }  // closes let lambda
    }  // closes Column content
    }  // closes Scaffold content lambda
}  // closes IslamScreen function

@Composable
fun DailyVerseSection(
    verse: QuranService.QuranVerse?,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    quranService: QuranService,
    context: android.content.Context,
    displayedTranslation: String = "", // The translation text to display (English or Roman Urdu)
    translationLanguage: String = "english", // Current translation language preference
    onToggleTranslation: () -> Unit = {} // Callback to toggle translation language
) {
    var isPlaying by remember { mutableStateOf(false) }
    var mediaPlayer: MediaPlayer? by remember { mutableStateOf(null) }
    val coroutineScope = rememberCoroutineScope()
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Daily Verse",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = IslamicBlue
                )
                TextButton(onClick = onRefresh) {
                    Text("🔄 Refresh")
                }
            }
            
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(48.dp),
                    color = IslamicGold
                )
            } else if (verse != null) {
                // Display Surah name and Ayah number prominently
                Text(
                    text = "${verse.surahNameEnglish} (${verse.surahName})",
                    fontSize = 16.sp,
                    color = IslamicBlue.copy(alpha = 0.8f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                
                Text(
                    text = "Ayah ${verse.ayahNumber}",
                    fontSize = 14.sp,
                    color = IslamicBlue.copy(alpha = 0.6f),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                
                Divider(color = IslamicGold.copy(alpha = 0.3f), modifier = Modifier.padding(vertical = 8.dp))
                
                // Arabic text
                Text(
                    text = verse.arabicText,
                    fontSize = 24.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = IslamicBlue,
                    fontWeight = FontWeight.Normal
                )
                
                // Transliteration
                if (verse.transliteration.isNotEmpty()) {
                    Text(
                        text = verse.transliteration,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = IslamicBlue.copy(alpha = 0.8f),
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                    )
                }
                
                // Translation toggle and display section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Translation language toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Translation:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = IslamicBlue.copy(alpha = 0.6f)
                        )
                        
                        // Toggle between English and Roman Urdu
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "English",
                                fontSize = 12.sp,
                                color = if (translationLanguage == "english") 
                                    IslamicBlue else 
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                fontWeight = if (translationLanguage == "english") 
                                    FontWeight.Bold else 
                                    FontWeight.Normal
                            )
                            Switch(
                                checked = translationLanguage == "roman_urdu",
                                onCheckedChange = { onToggleTranslation() },
                                modifier = Modifier.height(24.dp)
                            )
                            Text(
                                text = "Roman Urdu",
                                fontSize = 12.sp,
                                color = if (translationLanguage == "roman_urdu") 
                                    IslamicBlue else 
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                fontWeight = if (translationLanguage == "roman_urdu") 
                                    FontWeight.Bold else 
                                    FontWeight.Normal
                            )
                        }
                    }
                    
                    if (translationLanguage == "roman_urdu") {
                        Text(
                            text = "Roman Urdu coverage is limited; English is shown when a local meaning is unavailable.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Display translation text
                    if (displayedTranslation.isNotEmpty()) {
                        Text(
                            text = displayedTranslation,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Black.copy(alpha = 0.8f),
                            lineHeight = 22.sp,
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .padding(top = 4.dp)
                        )
                    } else {
                        // Show message if translation is not available
                        Text(
                            text = "Translation not available",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                
                // Audio playback button - uses audio URL from API if available
                if (verse.audioUrl != null || verse.surahNumber > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (isPlaying) {
                                    mediaPlayer?.release()
                                    mediaPlayer = null
                                    isPlaying = false
                                } else {
                                    try {
                                        // Use audio URL from API if available, otherwise use fallback
                                        val audioUrl = verse.audioUrl?.takeIf { it.isNotBlank() }
                                            ?: requireNotNull(quranService.getAudioUrl(verse.surahNumber, verse.ayahNumber))
                                        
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
                                        isPlaying = false
                                    }
                                }
                            }
                        ) {
                            Text(
                                text = if (isPlaying) "⏸️ Pause" else "▶️ Listen",
                                fontSize = 16.sp
                            )
                        }
                    }
                }
                
                // Cleanup on dispose
                DisposableEffect(Unit) {
                    onDispose {
                        mediaPlayer?.release()
                        mediaPlayer = null
                    }
                }
            } else {
                // Show "No verse available" message with retry option
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "No verse available",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 16.sp
                    )
                    TextButton(onClick = onRefresh) {
                        Text("Retry")
                    }
                }
            }
        }
    }
}

@Composable
fun PrayerTimesSection(
    prayerTimes: List<com.example.myloveapp.services.PrayerTimeService.PrayerTime>,
    isLoading: Boolean,
    city: String,
    country: String,
    error: String?,
    onLocationSave: (String, String) -> Unit,
    onRefresh: () -> Unit
) {
    var showLocationEditor by remember { mutableStateOf(false) }
    var cityInput by remember(city) { mutableStateOf(city) }
    var countryInput by remember(country) { mutableStateOf(country) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Prayer Times",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = IslamicBlue
                )
                TextButton(onClick = onRefresh, enabled = !isLoading) {
                    Text("Refresh")
                }
            }

            Text(
                text = "Location: $city, $country",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = {
                cityInput = city
                countryInput = country
                showLocationEditor = !showLocationEditor
            }) {
                Text(if (showLocationEditor) "Cancel location change" else "Change location")
            }

            if (showLocationEditor) {
                OutlinedTextField(
                    value = cityInput,
                    onValueChange = { cityInput = it },
                    label = { Text("City") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = countryInput,
                    onValueChange = { countryInput = it },
                    label = { Text("Country") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onLocationSave(cityInput.trim(), countryInput.trim())
                        showLocationEditor = false
                    },
                    enabled = cityInput.isNotBlank() && countryInput.isNotBlank() && !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save location and update prayer times")
                }
                Text(
                    text = "Times are calculated for the selected city using the Karachi method and Hanafi Asr.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        color = IslamicGold
                    )
                }
            } else if (prayerTimes.isNotEmpty()) {
                prayerTimes.forEach { prayer -> PrayerTimeRow(prayer = prayer) }
            } else {
                Text(
                    text = error ?: "Prayer times are unavailable. Check the city and country, then refresh.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = onRefresh) { Text("Try again") }
            }
        }
    }
}

@Composable
fun PrayerTimeRow(
    prayer: com.example.myloveapp.services.PrayerTimeService.PrayerTime
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(IslamicGold.copy(alpha = 0.1f))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = prayer.name,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = IslamicBlue
        )
        Text(
            text = prayer.timeString,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = IslamicGoldDark
        )
    }
}

@Composable
fun BedtimeVerseSection(
    quranService: QuranService,
    context: android.content.Context
) {
    var showBedtimeVerse by remember { mutableStateOf(false) }
    var bedtimeVerse by remember { mutableStateOf<QuranService.QuranVerse?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var mediaPlayer: MediaPlayer? by remember { mutableStateOf(null) }
    val coroutineScope = rememberCoroutineScope()
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = IslamicGold.copy(alpha = 0.2f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "🌙 Bedtime Verse",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = IslamicBlue
            )
            
            Text(
                text = "Listen to a comforting verse before sleep",
                fontSize = 12.sp,
                color = IslamicBlue.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
            
            if (!showBedtimeVerse) {
                Button(
                    onClick = {
                        showBedtimeVerse = true
                        coroutineScope.launch {
                            bedtimeVerse = quranService.getRandomVerse()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IslamicGold
                    )
                ) {
                    Text("Get Bedtime Verse", color = Color.White)
                }
            } else if (bedtimeVerse != null) {
                Text(
                    text = "${bedtimeVerse!!.surahNameEnglish} - ${bedtimeVerse!!.surahName}",
                    fontSize = 12.sp,
                    color = IslamicBlue.copy(alpha = 0.7f)
                )
                
                Text(
                    text = bedtimeVerse!!.arabicText,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = IslamicBlue
                )
                
                if (bedtimeVerse!!.transliteration.isNotEmpty()) {
                    Text(
                        text = bedtimeVerse!!.transliteration,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        color = IslamicBlue.copy(alpha = 0.8f)
                    )
                }
                
                if (bedtimeVerse!!.englishTranslation.isNotEmpty()) {
                    Text(
                        text = bedtimeVerse!!.englishTranslation,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        color = Color.Black.copy(alpha = 0.7f)
                    )
                }
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (isPlaying) {
                                mediaPlayer?.release()
                                mediaPlayer = null
                                isPlaying = false
                            } else {
                                try {
                                    val verse = bedtimeVerse!!
                                    val audioUrl = verse.audioUrl?.takeIf { it.isNotBlank() }
                                        ?: requireNotNull(quranService.getAudioUrl(verse.surahNumber, verse.ayahNumber))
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
                                            Log.e("BedtimeVerse", "Error: what=$what, extra=$extra")
                                            release()
                                            mediaPlayer = null
                                            isPlaying = false
                                            true
                                        }
                                    }
                                } catch (e: Exception) {
                                    Log.e("BedtimeVerse", "Error: ${e.message}")
                                    isPlaying = false
                                }
                            }
                        }
                    ) {
                        Text(text = if (isPlaying) "⏸️" else "▶️", fontSize = 20.sp)
                    }
                    
                    TextButton(onClick = { showBedtimeVerse = false }) {
                        Text("Close")
                    }
                }
                
                DisposableEffect(Unit) {
                    onDispose {
                        mediaPlayer?.release()
                        mediaPlayer = null
                    }
                }
            }
        }
    }
}

