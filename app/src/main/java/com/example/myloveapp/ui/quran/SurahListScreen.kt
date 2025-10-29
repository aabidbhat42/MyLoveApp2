package com.example.myloveapp.ui.quran

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myloveapp.models.QuranSurah
import com.example.myloveapp.ui.theme.IslamicBlue
import com.example.myloveapp.ui.theme.IslamicGold

/**
 * Screen displaying list of all 114 Surahs
 * Tapping a surah opens the VerseReaderScreen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahListScreen(
    viewModel: QuranViewModel,
    onSurahClick: (QuranSurah) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        "Quran",
                        color = IslamicBlue,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←", fontSize = 20.sp, color = IslamicBlue)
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
            // Header info
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = IslamicGold.copy(alpha = 0.2f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "All Surahs",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = IslamicBlue
                        )
                        Text(
                            text = "114 Chapters",
                            fontSize = 14.sp,
                            color = IslamicBlue.copy(alpha = 0.7f)
                        )
                    }
                    if (uiState.isLoadingSurahs) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = IslamicGold
                        )
                    }
                }
            }
            
            // Surah list
            when {
                uiState.isLoadingSurahs -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = IslamicGold)
                    }
                }
                uiState.surahs.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "No surahs available",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            uiState.error?.let { error ->
                                Text(
                                    text = error,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            TextButton(onClick = { viewModel.loadSurahList() }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.surahs) { surah ->
                            SurahListItem(
                                surah = surah,
                                onClick = { onSurahClick(surah) }
                            )
                        }
                    }
                }
            }
            
            // Error message
            uiState.error?.let { error ->
                if (!uiState.isLoadingSurahs) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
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
                }
            }
        }
    }
}

/**
 * Individual Surah list item
 */
@Composable
fun SurahListItem(
    surah: QuranSurah,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Surah number badge
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = IslamicGold.copy(alpha = 0.2f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(
                        text = "${surah.number}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicBlue
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Surah info
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = surah.englishName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = IslamicBlue
                )
                Text(
                    text = surah.name,
                    fontSize = 14.sp,
                    color = IslamicBlue.copy(alpha = 0.8f)
                )
                if (surah.englishNameTranslation.isNotEmpty()) {
                    Text(
                        text = surah.englishNameTranslation,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            // Metadata
            Column(
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "${surah.numberOfAyahs} ayahs",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (surah.revelationType == "Meccan") {
                        IslamicGold.copy(alpha = 0.1f)
                    } else {
                        IslamicBlue.copy(alpha = 0.1f)
                    },
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = surah.revelationType,
                        fontSize = 10.sp,
                        color = if (surah.revelationType == "Meccan") {
                            IslamicGold
                        } else {
                            IslamicBlue
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

