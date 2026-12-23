package com.example.myloveapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import com.example.myloveapp.ui.theme.MyLoveAppTheme
import com.example.myloveapp.data.repository.DeepSeekRepository
import com.example.myloveapp.ui.chat.DeepSeekChatScreen
import com.example.myloveapp.ui.chat.DeepSeekChatViewModel
import com.example.myloveapp.ui.settings.ApiKeySettingsScreen
import com.example.myloveapp.ui.notifications.NotificationSettingsScreen
import com.example.myloveapp.ui.notifications.NotificationSettingsViewModel
import com.example.myloveapp.ui.islam.IslamScreen
import com.example.myloveapp.repository.NotificationRepository
import com.example.myloveapp.services.NotificationScheduler
import com.example.myloveapp.services.PrayerTimeService
import android.widget.Toast
import com.example.myloveapp.data.database.CycleDatabase
import com.example.myloveapp.menstrual.LegacyMenstrualDataImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.myloveapp.repository.CycleRepository
import com.example.myloveapp.repository.CycleProfileRepository
import com.example.myloveapp.services.CycleTrackerService
import com.example.myloveapp.services.MoodPredictionService
import com.example.myloveapp.services.MessageGeneratorService
import com.example.myloveapp.ui.cycle.CycleTrackerViewModel
import com.example.myloveapp.ui.cycle.MoodMonitorViewModel
import com.example.myloveapp.ui.cycle.CycleTrackerScreen
import com.example.myloveapp.repository.SleepRepository
import com.example.myloveapp.services.SleepService
import com.example.myloveapp.services.SleepHabitLearner
import com.example.myloveapp.services.SleepTimerService
import com.example.myloveapp.ui.sleep.SleepTrackerViewModel
import com.example.myloveapp.ui.sleep.SleepTrackerScreen
import com.example.myloveapp.repository.PhotoRepository
import com.example.myloveapp.services.PhotoStorageService
import com.example.myloveapp.services.EncryptedLocalBackupService
import com.example.myloveapp.services.MemoryNotificationService
import com.example.myloveapp.ui.photos.PhotoMemoriesViewModel
import com.example.myloveapp.ui.photos.PhotoGalleryScreen
import com.example.myloveapp.repository.SpecialDateRepository
import com.example.myloveapp.services.SpecialDateService
import com.example.myloveapp.ui.specialdates.SpecialDateViewModel
import com.example.myloveapp.ui.specialdates.SpecialDateCelebrationScreen
import com.example.myloveapp.ui.navigation.BottomNavigationBar
import com.example.myloveapp.ui.home.HomeScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyLoveAppTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val repository = remember { DeepSeekRepository(context) }
    val viewModel = remember { DeepSeekChatViewModel(repository) }
    
    // Notification services
    val notificationRepository = remember { NotificationRepository(context) }
    val notificationScheduler = remember { NotificationScheduler(context) }
    val prayerTimeService = remember { PrayerTimeService() }
    val notificationViewModel = remember { 
        NotificationSettingsViewModel(
            notificationRepository,
            notificationScheduler,
            prayerTimeService
        )
    }
    
    var showWelcome by remember { mutableStateOf(true) }
    var startupReady by remember { mutableStateOf(false) }
    var startupError by remember { mutableStateOf<String?>(null) }
    var startupRetryKey by remember { mutableStateOf(0) }
    var currentScreen by remember { mutableStateOf("home") } // "home", "islam", "mood", "photos", "settings"
    var selectedSurah by remember { mutableStateOf<com.example.myloveapp.models.QuranSurah?>(null) }
    // Sub-navigation states (screens that don't show bottom nav)
    var subScreen by remember { mutableStateOf<String?>(null) } // "chat", "quran_list", "quran_reader", "cycle", "sleep", "notifications"
    
    // Cycle tracker services
    val cycleDatabase = remember { CycleDatabase.getDatabase(context) }

    // Recover an interrupted encrypted restore before importing legacy data
    // or exposing any database-backed screen.
    LaunchedEffect(cycleDatabase, startupRetryKey) {
        startupReady = false
        startupError = null
        try {
            withContext(Dispatchers.IO) {
                val photoStorage = PhotoStorageService(context)
                EncryptedLocalBackupService(context, cycleDatabase, photoStorage)
                    .recoverPendingRestore()
            }
        } catch (error: Exception) {
            startupError = error.message
                ?: "Private data could not be prepared safely. Your existing files have been preserved."
            Toast.makeText(context, startupError.orEmpty(), Toast.LENGTH_LONG).show()
            return@LaunchedEffect
        }

        try {
            withContext(Dispatchers.IO) {
                LegacyMenstrualDataImporter(context, cycleDatabase).importExistingRecords()
            }
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "Previous cycle records could not be imported. Original data remains intact.",
                Toast.LENGTH_LONG
            ).show()
        }
        startupReady = true
    }
    val cycleRepository = remember {
        CycleRepository(
            cycleDatabase.cycleDao(),
            cycleDatabase.moodDao(),
            cycleDatabase.symptomDao()
        )
    }
    val cycleProfileRepository = remember { CycleProfileRepository(context) }
    val cycleTrackerService = remember { CycleTrackerService() }
    val moodPredictionService = remember { MoodPredictionService() }
    val messageGenerator = remember { MessageGeneratorService() }
    val cycleTrackerViewModel = remember {
        CycleTrackerViewModel(
            cycleRepository,
            cycleTrackerService,
            moodPredictionService,
            messageGenerator,
            cycleProfileRepository
        )
    }
    val moodMonitorViewModel = remember {
        MoodMonitorViewModel(cycleRepository)
    }
    
    // Sleep tracker services
    val sleepRepository = remember {
        SleepRepository(cycleDatabase.sleepDao())
    }
    val sleepService = remember { SleepService(context) }
    val habitLearner = remember { SleepHabitLearner() }
    val sleepTimerService = remember { SleepTimerService(context) }
    val sleepTrackerViewModel = remember {
        SleepTrackerViewModel(
            sleepRepository,
            sleepService,
            habitLearner,
            sleepTimerService
        )
    }
    
    // Photo memories services
    val photoRepository = remember {
        PhotoRepository(cycleDatabase.photoDao())
    }
    val photoStorageService = remember { PhotoStorageService(context) }
    val memoryNotificationService = remember { MemoryNotificationService(context) }
    val photoMemoriesViewModel = remember {
        PhotoMemoriesViewModel(
            photoRepository,
            photoStorageService,
            memoryNotificationService
        )
    }
    
          // Islam services
          val quranService = remember { com.example.myloveapp.services.QuranService() }
          val verseCache = remember { com.example.myloveapp.services.QuranVerseCache(context) }
          val romanUrduService = remember { com.example.myloveapp.services.RomanUrduTranslationService(context) }
          val translationPreference = remember { com.example.myloveapp.services.TranslationPreferenceRepository(context) }
          val islamViewModel = remember {
              com.example.myloveapp.ui.islam.IslamViewModel(
                  quranService,
                  prayerTimeService,
                  verseCache,
                  romanUrduService,
                  translationPreference,
                  notificationRepository
              )
          }
          
          // Quran reader services
          val quranDataLoader = remember { com.example.myloveapp.services.QuranDataLoaderService(context) }
          val quranViewModel = remember {
              com.example.myloveapp.ui.quran.QuranViewModel(
                  quranDataLoader,
                  romanUrduService,
                  translationPreference
              )
          }
    
    // Special dates services
    val specialDateRepository = remember {
        SpecialDateRepository(cycleDatabase.specialDateDao())
    }
    val specialDateService = remember { 
        SpecialDateService(context, specialDateRepository)
    }
    val specialDateViewModel = remember {
        SpecialDateViewModel(specialDateRepository, specialDateService)
    }
    
    // Observe special date celebration
    val showCelebration by specialDateViewModel.showCelebration.collectAsState()
    val todaySpecialDate by specialDateViewModel.todaySpecialDate.collectAsState()
    
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            // Show bottom nav only on main screens, not on welcome or sub-screens
            if (!showWelcome && subScreen == null) {
                BottomNavigationBar(
                    currentRoute = currentScreen,
                    onNavigate = { route ->
                        currentScreen = route
                        subScreen = null
                    }
                )
            }
        }
    ) { innerPadding ->
        // Wait for the one-time legacy import before exposing database-backed screens.
        if (!startupReady) {
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (startupError == null) {
                    androidx.compose.material3.CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Preparing your private data…")
                } else {
                    Text("Your private data needs attention before the app can continue.")
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(startupError.orEmpty())
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { startupRetryKey++ }) {
                        Text("Retry recovery")
                    }
                }
            }
            return@Scaffold
        }

        // Welcome screen
        if (showWelcome) {
            WelcomeScreen(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize(),
                onGetStarted = { 
                    showWelcome = false
                    currentScreen = "home"
                }
            )
            return@Scaffold
        }
        
        // Sub-screens (full screen without bottom nav)
        when (subScreen) {
            "chat" -> {
                DeepSeekChatScreen(
                    viewModel = viewModel,
                    onSettingsClick = { 
                        currentScreen = "settings"
                        subScreen = null
                    },
                    onNotificationsClick = { 
                        subScreen = "notifications"
                    },
                    onIslamClick = { 
                        currentScreen = "islam"
                        subScreen = null
                    },
                    onCycleClick = { 
                        subScreen = "cycle"
                    },
                    onSleepClick = { 
                        subScreen = "sleep"
                    },
                    onPhotosClick = { 
                        currentScreen = "photos"
                        subScreen = null
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            "cycle" -> {
                CycleTrackerScreen(
                    cycleViewModel = cycleTrackerViewModel,
                    moodViewModel = moodMonitorViewModel,
                    onBack = { subScreen = null },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            "sleep" -> {
                SleepTrackerScreen(
                    viewModel = sleepTrackerViewModel,
                    onBack = { subScreen = null },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            "notifications" -> {
                NotificationSettingsScreen(
                    viewModel = notificationViewModel,
                    onBack = { subScreen = null },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            "api_key" -> {
                ApiKeySettingsScreen(
                    repository = repository,
                    onBack = { subScreen = null },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            "quran_list" -> {
                com.example.myloveapp.ui.quran.SurahListScreen(
                    viewModel = quranViewModel,
                    onSurahClick = { surah: com.example.myloveapp.models.QuranSurah ->
                        selectedSurah = surah
                        quranViewModel.loadSurah(surah.number)
                        subScreen = "quran_reader"
                    },
                    onBack = { subScreen = null },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            "quran_reader" -> {
                val uiState by quranViewModel.uiState.collectAsState()
                val surah: com.example.myloveapp.models.QuranSurah? = selectedSurah ?: uiState.selectedSurah
                surah?.let { selectedSurahItem ->
                    com.example.myloveapp.ui.quran.VerseReaderScreen(
                        surah = selectedSurahItem,
                        isLoading = uiState.isLoadingVerses,
                        translationLanguage = uiState.translationLanguage,
                        romanUrduService = romanUrduService,
                        onBack = {
                            selectedSurah = null
                            quranViewModel.clearSelectedSurah()
                            subScreen = "quran_list"
                        },
                        onToggleTranslation = { quranViewModel.toggleTranslationLanguage() },
                        modifier = Modifier.padding(innerPadding)
                    )
                } ?: run {
                    // Fallback to surah list if no surah selected
                    subScreen = "quran_list"
                }
            }
            else -> {
                // Main bottom navigation screens
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(300)) + 
                        slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = tween(300, easing = FastOutSlowInEasing)
                        ) togetherWith
                        fadeOut(animationSpec = tween(300)) + 
                        slideOutHorizontally(
                            targetOffsetX = { -it },
                            animationSpec = tween(300)
                        )
                    },
                    label = "screen_transition"
                ) { screen ->
                    when (screen) {
                        "home" -> {
                            HomeScreen(
                                onNavigateToChat = { subScreen = "chat" },
                                onNavigateToIslam = { 
                                    currentScreen = "islam"
                                    subScreen = null
                                },
                                onNavigateToMood = { 
                                    currentScreen = "mood"
                                    subScreen = null
                                },
                                onNavigateToPhotos = { 
                                    currentScreen = "photos"
                                    subScreen = null
                                },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        "islam" -> {
                            IslamScreen(
                                viewModel = islamViewModel,
                                onBack = { currentScreen = "home" },
                                onQuranClick = { subScreen = "quran_list" },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        "mood" -> {
                            CycleTrackerScreen(
                                cycleViewModel = cycleTrackerViewModel,
                                moodViewModel = moodMonitorViewModel,
                                onBack = { currentScreen = "home" },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        "menstrual" -> {
                            CycleTrackerScreen(
                                cycleViewModel = cycleTrackerViewModel,
                                moodViewModel = moodMonitorViewModel,
                                onBack = { currentScreen = "home" },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        "photos" -> {
                            PhotoGalleryScreen(
                                viewModel = photoMemoriesViewModel,
                                onBack = { currentScreen = "home" },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        "settings" -> {
                            com.example.myloveapp.ui.settings.SettingsHubScreen(
                                onNotificationsClick = { subScreen = "notifications" },
                                onSleepClick = { subScreen = "sleep" },
                                onApiKeyClick = { subScreen = "api_key" },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                    }
                }
            }
        }
        
        // Special date celebration dialog (shown on top of everything)
        if (showCelebration && todaySpecialDate != null) {
            SpecialDateCelebrationScreen(
                specialDate = todaySpecialDate!!,
                onDismiss = { specialDateViewModel.dismissCelebration() },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun WelcomeScreen(modifier: Modifier = Modifier, onGetStarted: () -> Unit = {}) {
    val context = LocalContext.current
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    )
    {
        Text(
            text = "Welcome Abid",
            fontSize = 32.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "A gentle space of faith and affection",
            fontSize = 16.sp
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = {
            Toast.makeText(context, "Welcome, my love \uD83D\uDC96", Toast.LENGTH_SHORT).show()
            onGetStarted()
        }) {
            Text("Get Started")
        }
    }
}

@Composable
fun MainUi(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "Welcome Home, Aayat",
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(text = "• Prayer times\n• Mood check-in\n• Memories\n• Settings")
    }
}

@Preview(showBackground = true)
@Composable
fun WelcomePreview() {
    MyLoveAppTheme {
        WelcomeScreen()
    }
}
