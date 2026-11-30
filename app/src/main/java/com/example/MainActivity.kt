package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.GeminiCoachService
import com.example.data.PracticeMode
import com.example.data.PracticeSession
import com.example.data.SpeakMateRepository
import com.example.data.SpeechController
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UserProfile
import com.example.data.authStateFlow
import com.example.data.configureAppCheck
import com.example.data.signOutFromApp
import com.example.ui.components.MainTab
import com.example.ui.components.SpeakMateBottomBar
import com.example.ui.components.SpeakMateTopBar
import com.example.ui.components.SurfaceCard
import com.example.ui.screens.AiConversationScreen
import com.example.ui.screens.AiFeedbackResultsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IeltsCueCardScreen
import com.example.ui.screens.IeltsSpeakingScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.theme.SpeakMateTheme
import com.example.ui.viewmodel.SpeakMateViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private const val ROUTE_AI_CONVERSATION = "ai_conversation"
private const val ROUTE_IELTS_CUE_CARD = "ielts_cue_card"
private const val ROUTE_AI_FEEDBACK_RESULTS = "ai_feedback_results"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Initialize Firebase App Check before any Firebase SDK or Compose usage
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            SpeakMateRootApp()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }
}

@Composable
private fun SpeakMateRootApp() {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val themePreferences = remember(appContext) { ThemePreferences(appContext) }
    val persistedTheme by themePreferences.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.LIGHT)

    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    SpeakMateTheme(themeMode = persistedTheme) {
        val user = currentUser
        if (user == null) {
            OnboardingScreen(onAuthSuccess = { /* authStateFlow updates automatically */ })
        } else {
            key(user.uid) {
                SpeakMateAuthenticatedShell(
                    user = user,
                    themeMode = persistedTheme,
                    themePreferences = themePreferences
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeakMateAuthenticatedShell(
    user: FirebaseUser,
    themeMode: ThemeMode,
    themePreferences: ThemePreferences
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val speechController = remember(appContext) { SpeechController(appContext) }
    DisposableEffect(speechController) {
        onDispose { speechController.release() }
    }

    val viewModel: SpeakMateViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                SpeakMateViewModel(
                    repository = SpeakMateRepository(appContext),
                    geminiService = GeminiCoachService(),
                    themePreferences = themePreferences,
                    currentUserId = user.uid
                )
            }
        }
    )

    LaunchedEffect(user.uid) {
        viewModel.ensureProfileInitialized(
            displayName = user.displayName ?: "Learner",
            email = user.email ?: "",
            photoUrl = user.photoUrl?.toString()
        )
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val wordIndex by viewModel.wordIndex.collectAsStateWithLifecycle()
    val conversationState by viewModel.conversationState.collectAsStateWithLifecycle()
    val cueCardState by viewModel.cueCardState.collectAsStateWithLifecycle()
    val selectedFeedbackSession by viewModel.selectedFeedbackSession.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val speechState by speechController.state.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val fallbackProfile = remember(user) {
        UserProfile(
            id = user.uid,
            userId = user.uid,
            displayName = user.displayName ?: "Learner",
            email = user.email ?: "",
            photoUrl = user.photoUrl?.toString()
        )
    }
    val activeProfile = (profileState as? UiState.Success)?.data ?: fallbackProfile
    val activeSessions = (sessionsState as? UiState.Success)?.data ?: emptyList()

    var showNotificationsSheet by remember { mutableStateOf(false) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: MainTab.HOME.route
    val currentTab = MainTab.entries.firstOrNull { it.route == currentRoute }
    val isTopLevelRoute = currentTab != null

    fun navigateToTab(tab: MainTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun launchConversation(mode: PracticeMode, topic: String = "Daily Life") {
        viewModel.startConversation(mode, topic)
        navController.navigate(ROUTE_AI_CONVERSATION) {
            launchSingleTop = true
        }
    }

    fun launchCueCard(prompt: com.example.data.CueCardPrompt = com.example.data.CuratedContent.cueCards.first()) {
        viewModel.openCueCard(prompt)
        navController.navigate(ROUTE_IELTS_CUE_CARD) {
            launchSingleTop = true
        }
    }

    fun openFeedbackResults(session: PracticeSession) {
        viewModel.selectSessionForResults(session)
        navController.navigate(ROUTE_AI_FEEDBACK_RESULTS) {
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedWidth = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isExpandedWidth && isTopLevelRoute) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    MainTab.entries.forEach { tab ->
                        val selected = tab == currentTab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.filledIcon else tab.outlinedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    if (isTopLevelRoute && currentTab != null) {
                        val barTitle = when (currentTab) {
                            MainTab.HOME -> "Dashboard"
                            MainTab.PRACTICE -> "IELTS Speaking"
                            MainTab.PROGRESS -> "Progress"
                            MainTab.PROFILE -> "Profile & Settings"
                        }
                        SpeakMateTopBar(
                            title = barTitle,
                            themeMode = themeMode,
                            avatarUrl = activeProfile.photoUrl,
                            onToggleTheme = { viewModel.cycleThemeMode(themeMode) },
                            onNotificationsClick = { showNotificationsSheet = true },
                            onAvatarClick = { navigateToTab(MainTab.PROFILE) }
                        )
                    }
                },
                bottomBar = {
                    if (!isExpandedWidth && isTopLevelRoute && currentTab != null) {
                        SpeakMateBottomBar(
                            currentTab = currentTab,
                            onTabSelected = { navigateToTab(it) }
                        )
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = MainTab.HOME.route,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(MainTab.HOME.route) {
                        if (profileState is UiState.Error) {
                            ErrorStateBox(
                                message = (profileState as UiState.Error).message,
                                onRetry = {
                                    viewModel.ensureProfileInitialized(
                                        displayName = user.displayName ?: "Learner",
                                        email = user.email ?: "",
                                        photoUrl = user.photoUrl?.toString()
                                    )
                                }
                            )
                        } else {
                            HomeScreen(
                                profile = activeProfile,
                                sessions = activeSessions,
                                wordIndex = wordIndex,
                                isSpeakingVocab = speechState.isSpeakingTts && speechState.speakingId == "word_of_day",
                                onStartFeaturedSession = {
                                    launchConversation(PracticeMode.CONVERSATION, "Daily Life")
                                },
                                onStartQuickMode = { mode ->
                                    when (mode) {
                                        PracticeMode.IELTS_PART_2 -> launchCueCard()
                                        else -> launchConversation(mode, "Daily Life")
                                    }
                                },
                                onOpenIeltsTab = { navigateToTab(MainTab.PRACTICE) },
                                onPlayVocabAudio = { vocab ->
                                    speechController.speak(
                                        text = "${vocab.word}. ${vocab.definition}",
                                        utteranceId = "word_of_day",
                                        accent = activeProfile.resolvedAccent
                                    )
                                },
                                onNextWord = { viewModel.nextWordOfDay() },
                                onViewAllSessions = { navigateToTab(MainTab.PROGRESS) },
                                onOpenSessionResult = { session -> openFeedbackResults(session) }
                            )
                        }
                    }

                    composable(MainTab.PRACTICE.route) {
                        IeltsSpeakingScreen(
                            profile = activeProfile,
                            onStartPart1 = { launchConversation(PracticeMode.IELTS_PART_1, "Daily Life") },
                            onStartPart2CueCard = { prompt -> launchCueCard(prompt) },
                            onStartPart3 = { launchConversation(PracticeMode.IELTS_PART_3, "Technology") },
                            onStartFullMock = { launchConversation(PracticeMode.IELTS_FULL, "Work & Careers") },
                            onOpenAiCoach = { mode, topic -> launchConversation(mode, topic) }
                        )
                    }

                    composable(MainTab.PROGRESS.route) {
                        ProgressScreen(
                            profile = activeProfile,
                            sessions = activeSessions,
                            onStartPracticeNow = { launchConversation(PracticeMode.CONVERSATION, "Daily Life") },
                            onOpenSession = { session -> openFeedbackResults(session) },
                            onDeleteSession = { sessionId -> viewModel.deleteSession(sessionId) }
                        )
                    }

                    composable(MainTab.PROFILE.route) {
                        ProfileScreen(
                            profile = activeProfile,
                            themeMode = themeMode,
                            onSelectThemeMode = { viewModel.setThemeMode(it) },
                            onSelectAccent = { viewModel.updateAccent(it) },
                            onUpdateDailyGoal = { viewModel.updateDailyGoal(it) },
                            onSelectStrictness = { viewModel.updateStrictness(it) },
                            onSelectPrimaryPurpose = { viewModel.updatePrimaryPurpose(it) },
                            onToggleReminder = { field, enabled -> viewModel.updateReminderToggle(field, enabled) },
                            onSelectAudioQuality = { viewModel.updateAudioQuality(it) },
                            onUpdateProfileDetails = { name, photo ->
                                viewModel.updateProfileDetails(displayName = name, photoUrl = photo)
                            },
                            onSignOut = {
                                speechController.stopListening()
                                speechController.stopSpeaking()
                                signOutFromApp(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }

                    composable(ROUTE_AI_CONVERSATION) {
                        AiConversationScreen(
                            profile = activeProfile,
                            state = conversationState,
                            speechController = speechController,
                            onBack = { navController.popBackStack() },
                            onSelectTopic = { topic -> viewModel.selectConversationTopic(topic) },
                            onTickSecond = { viewModel.incrementConversationTimer() },
                            onCycleSpeed = { viewModel.cycleTtsSpeed() },
                            onSendTurn = { text ->
                                viewModel.sendConversationTurn(text) { aiReply ->
                                    speechController.speak(
                                        text = aiReply,
                                        utteranceId = "ai_auto_${System.currentTimeMillis()}",
                                        accent = activeProfile.resolvedAccent,
                                        speechRate = conversationState.ttsSpeed
                                    )
                                }
                            },
                            onEndAndEvaluate = {
                                viewModel.finishConversationAndEvaluate { evaluated ->
                                    navController.navigate(ROUTE_AI_FEEDBACK_RESULTS) {
                                        popUpTo(ROUTE_AI_CONVERSATION) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            }
                        )
                    }

                    composable(ROUTE_IELTS_CUE_CARD) {
                        IeltsCueCardScreen(
                            profile = activeProfile,
                            state = cueCardState,
                            speechController = speechController,
                            onBack = { navController.popBackStack() },
                            onShuffleCard = { viewModel.shuffleCueCard() },
                            onGenerateAiCard = { viewModel.generateAiCueCard() },
                            onTickTimer = { viewModel.tickCueCardTimer() },
                            onSkipPrep = { viewModel.skipPrepAndStartSpeaking() },
                            onToggleRecordingPhase = { viewModel.toggleCueCardRecording() },
                            onAppendTranscript = { segment -> viewModel.appendCueCardTranscript(segment) },
                            onUpdateTranscript = { text -> viewModel.updateCueCardTranscript(text) },
                            onUpdateScratchpad = { notes -> viewModel.updateScratchpadNotes(notes) },
                            onFinishAndAnalyze = {
                                viewModel.finishCueCardAndEvaluate { _ ->
                                    navController.navigate(ROUTE_AI_FEEDBACK_RESULTS) {
                                        popUpTo(ROUTE_IELTS_CUE_CARD) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            }
                        )
                    }

                    composable(ROUTE_AI_FEEDBACK_RESULTS) {
                        val sessionToShow = selectedFeedbackSession ?: activeSessions.firstOrNull()
                        if (sessionToShow != null) {
                            AiFeedbackResultsScreen(
                                profile = activeProfile,
                                session = sessionToShow,
                                speechController = speechController,
                                onBack = { navController.popBackStack() },
                                onPracticeAgain = {
                                    if (sessionToShow.resolvedMode == PracticeMode.IELTS_PART_2) {
                                        navController.popBackStack()
                                        launchCueCard()
                                    } else {
                                        navController.popBackStack()
                                        launchConversation(sessionToShow.resolvedMode, sessionToShow.topic)
                                    }
                                }
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Coaching Notifications",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                SurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Daily Goal Reminder",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val remaining = (activeProfile.dailyGoalMinutes - activeProfile.todayMinutes).coerceAtLeast(0L)
                        Text(
                            text = if (remaining > 0) {
                                "Speak for $remaining more minutes today to keep your ${activeProfile.streakDays}-day streak alive!"
                            } else {
                                "Daily speaking goal achieved! Great work staying consistent."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                SurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "New IELTS Part 2 Topic Ready",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Try today's featured environmental cue card for Band 7.5+ vocabulary practice.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = { showNotificationsSheet = false },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Close")
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ErrorStateBox(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        SurfaceCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Unable to sync your profile",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onRetry, shape = RoundedCornerShape(12.dp)) {
                    Text("Retry")
                }
            }
        }
    }
}
