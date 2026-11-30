package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ChatMessage
import com.example.data.CuratedContent
import com.example.data.DesignAssets
import com.example.data.SpeechController
import com.example.data.UserProfile
import com.example.ui.components.AnimatedWaveformBars
import com.example.ui.components.SpeakMateStackTopBar
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.SpeakMateThemeExtras
import com.example.ui.viewmodel.ConversationUiState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun AiConversationScreen(
    profile: UserProfile,
    state: ConversationUiState,
    speechController: SpeechController,
    onBack: () -> Unit,
    onSelectTopic: (String) -> Unit,
    onTickSecond: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSendTurn: (String) -> Unit,
    onEndAndEvaluate: () -> Unit
) {
    val context = LocalContext.current
    val extras = SpeakMateThemeExtras.colors
    val speechState by speechController.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    var showKeyboardInput by remember { mutableStateOf(false) }
    var typedInput by remember { mutableStateOf("") }
    var showHelpDialog by remember { mutableStateOf(false) }
    var micPermissionError by remember { mutableStateOf<String?>(null) }

    val startVoiceCapture = remember(profile.resolvedAccent, onSendTurn) {
        {
            speechController.startListening(accent = profile.resolvedAccent) { spoken ->
                if (spoken.isNotBlank()) {
                    onSendTurn(spoken)
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionError = null
            startVoiceCapture()
        } else {
            micPermissionError = "Microphone permission denied. You can still practice using the keyboard button."
            showKeyboardInput = true
        }
    }

    BackHandler {
        speechController.stopListening()
        speechController.stopSpeaking()
        onBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            speechController.stopListening()
            speechController.stopSpeaking()
        }
    }

    // Session elapsed timer
    LaunchedEffect(state.isEvaluating) {
        while (!state.isEvaluating) {
            delay(1000L)
            onTickSecond()
        }
    }

    // Auto-scroll to latest message
    LaunchedEffect(state.messages.size, state.isAiResponding) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size)
        }
    }

    val minutes = state.elapsedSeconds / 60
    val seconds = state.elapsedSeconds % 60
    val timerLabel = String.format(Locale.US, "%02d:%02d", minutes, seconds)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SpeakMateStackTopBar(
                title = state.mode.displayName,
                avatarUrl = profile.photoUrl,
                onBackClick = {
                    speechController.stopListening()
                    speechController.stopSpeaking()
                    onBack()
                },
                onHelpClick = { showHelpDialog = true }
            )

            // Subheader: Coach Online Bar + End Session CTA
            Surface(
                color = extras.cardSurface,
                border = BorderStroke(0.5.dp, extras.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box {
                            AsyncImage(
                                model = DesignAssets.COACH_EMMA_URL,
                                contentDescription = stringResource(R.string.cd_coach_avatar),
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary)
                                    .border(2.dp, extras.cardSurface, CircleShape)
                            )
                        }
                        Column {
                            Text(
                                text = "Coach Emma \u2022 Online",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${profile.resolvedAccent.displayName} \u2022 $timerLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            speechController.stopListening()
                            speechController.stopSpeaking()
                            onEndAndEvaluate()
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("end_session_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "End & Score",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Topic Filter Chips Row
            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CuratedContent.conversationTopics.forEach { topic ->
                    val selected = topic == state.selectedTopic
                    Surface(
                        onClick = { if (!selected) onSelectTopic(topic) },
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else extras.cardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else extras.cardBorder
                        ),
                        modifier = Modifier.testTag("topic_chip_${topic.lowercase().replace(" ", "_")}")
                    ) {
                        Text(
                            text = topic,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Conversation Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(state.messages, key = { it.id }) { msg ->
                    ChatMessageBubble(
                        message = msg,
                        ttsSpeed = state.ttsSpeed,
                        isPlayingThis = speechState.isSpeakingTts && speechState.speakingId == msg.id,
                        onPlayToggle = {
                            if (speechState.isSpeakingTts && speechState.speakingId == msg.id) {
                                speechController.stopSpeaking()
                            } else {
                                speechController.speak(
                                    text = msg.text,
                                    utteranceId = msg.id,
                                    accent = profile.resolvedAccent,
                                    speechRate = state.ttsSpeed
                                )
                            }
                        },
                        onCycleSpeed = onCycleSpeed
                    )
                }

                // Live partial voice transcript bubble
                if (speechState.isListening && speechState.partialTranscript.isNotBlank()) {
                    item(key = "live_partial") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                            ) {
                                Text(
                                    text = "${speechState.partialTranscript}...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                // AI thinking indicator
                if (state.isAiResponding) {
                    item(key = "ai_thinking") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = DesignAssets.COACH_EMMA_URL,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = extras.cardSurface,
                                border = BorderStroke(1.dp, extras.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "Emma is preparing feedback...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Pedagogical Suggestion Card
                item(key = "pedagogical_suggestion") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = extras.primaryFixed.copy(alpha = if (extras.isDark) 0.55f else 0.75f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showKeyboardInput = true
                                typedInput = state.suggestionPhrase.trim('"')
                            }
                            .testTag("suggestion_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lightbulb,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = state.suggestionTitle,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = extras.onPrimaryFixed
                                )
                                Text(
                                    text = state.suggestionPhrase,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap to load starter into input",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Inline Error or Speech Notice
            val activeNotice = state.errorMessage ?: micPermissionError ?: speechState.statusNotice
            AnimatedVisibility(visible = !activeNotice.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = activeNotice.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Optional Keyboard Text Input Bar
            AnimatedVisibility(visible = showKeyboardInput) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = typedInput,
                        onValueChange = { typedInput = it },
                        placeholder = { Text("Type your English response...") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (typedInput.isNotBlank() && !state.isAiResponding) {
                                    onSendTurn(typedInput)
                                    typedInput = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("conversation_text_input")
                    )
                    Surface(
                        onClick = {
                            if (typedInput.isNotBlank() && !state.isAiResponding) {
                                onSendTurn(typedInput)
                                typedInput = ""
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("conversation_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.cd_send_message),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Audio Waveform Visualizer & Hero Mic Deck
            Surface(
                color = extras.cardSurface,
                shadowElevation = 10.dp,
                border = BorderStroke(0.5.dp, extras.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedWaveformBars(
                        isActive = speechState.isListening || speechState.isSpeakingTts,
                        rmsLevel = if (speechState.isListening) speechState.rmsNormalized else 0.55f,
                        barCount = 22,
                        maxHeight = 30.dp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        // Keyboard toggle
                        Surface(
                            onClick = { showKeyboardInput = !showKeyboardInput },
                            shape = CircleShape,
                            color = if (showKeyboardInput) extras.primaryFixed else extras.surfaceLow,
                            border = BorderStroke(1.dp, extras.cardBorder),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("toggle_keyboard_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Keyboard,
                                    contentDescription = stringResource(R.string.cd_toggle_keyboard),
                                    tint = if (showKeyboardInput) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // Hero 72dp Mic Button
                        Surface(
                            onClick = {
                                if (speechState.isListening) {
                                    speechController.stopListening()
                                } else {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        startVoiceCapture()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            shape = CircleShape,
                            shadowElevation = 8.dp,
                            color = if (speechState.isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(72.dp)
                                .testTag("conversation_mic_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        if (speechState.isListening) {
                                            Brush.linearGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.error,
                                                    MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                                                )
                                            )
                                        } else {
                                            Brush.linearGradient(
                                                listOf(
                                                    extras.heroGradientStart,
                                                    extras.heroGradientEnd
                                                )
                                            )
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (speechState.isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                    contentDescription = stringResource(R.string.cd_record_voice),
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        // Replay / Pause latest AI message
                        val lastAiMessage = state.messages.lastOrNull { it.isFromAi }
                        Surface(
                            onClick = {
                                if (speechState.isSpeakingTts) {
                                    speechController.stopSpeaking()
                                } else if (lastAiMessage != null) {
                                    speechController.speak(
                                        text = lastAiMessage.text,
                                        utteranceId = lastAiMessage.id,
                                        accent = profile.resolvedAccent,
                                        speechRate = state.ttsSpeed
                                    )
                                }
                            },
                            shape = CircleShape,
                            color = extras.surfaceLow,
                            border = BorderStroke(1.dp, extras.cardBorder),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("replay_coach_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (speechState.isSpeakingTts) Icons.Filled.Pause else Icons.Filled.Replay,
                                    contentDescription = stringResource(R.string.cd_replay_coach),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = when {
                            speechState.isListening -> "Listening... speak naturally, tap Stop when done"
                            state.isAiResponding -> "Coach Emma is replying..."
                            else -> "Tap the microphone to speak or switch to keyboard"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Full-screen Evaluating Overlay
        if (state.isEvaluating) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                SurfaceCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Scoring Your Speaking Session",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Analyzing IELTS band criteria, grammar upgrades & vocabulary...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("How AI Coach Works") },
            text = {
                Text(
                    "Speak naturally using the microphone button or toggle the keyboard icon to type. " +
                        "Coach Emma adapts to your chosen ${profile.resolvedStrictness.title} setting and ${profile.resolvedAccent.displayName} accent. " +
                        "Tap 'End & Score' after 1 or more turns for a complete IELTS Band report."
                )
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Got it")
                }
            }
        )
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    ttsSpeed: Float,
    isPlayingThis: Boolean,
    onPlayToggle: () -> Unit,
    onCycleSpeed: () -> Unit
) {
    val extras = SpeakMateThemeExtras.colors
    if (message.isFromAi) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            AsyncImage(
                model = DesignAssets.COACH_EMMA_URL,
                contentDescription = stringResource(R.string.cd_coach_avatar),
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(32.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = message.timestampLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp),
                    color = extras.cardSurface,
                    border = BorderStroke(1.dp, extras.cardBorder),
                    shadowElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = onPlayToggle,
                                shape = CircleShape,
                                color = extras.primaryFixed
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingThis) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = stringResource(R.string.cd_play_pronunciation),
                                        tint = extras.onPrimaryFixed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isPlayingThis) "Playing" else message.audioDurationLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = extras.onPrimaryFixed
                                    )
                                }
                            }

                            Surface(
                                onClick = onCycleSpeed,
                                shape = CircleShape,
                                color = extras.surfaceLow,
                                border = BorderStroke(1.dp, extras.cardBorder)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.1fx", ttsSpeed),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = message.timestampLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(18.dp, 4.dp, 18.dp, 18.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }

            if (message.pronunciationPercent != null || !message.intonationNote.isNullOrBlank()) {
                Surface(
                    shape = CircleShape,
                    color = extras.secondaryFixed,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        val scorePart = message.pronunciationPercent?.let { "Pronunciation $it%" } ?: ""
                        val notePart = message.intonationNote?.takeIf { it.isNotBlank() } ?: ""
                        Text(
                            text = listOf(scorePart, notePart).filter { it.isNotBlank() }.joinToString(" \u2022 "),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = extras.onSecondaryFixed
                        )
                    }
                }
            }
        }
    }
}
