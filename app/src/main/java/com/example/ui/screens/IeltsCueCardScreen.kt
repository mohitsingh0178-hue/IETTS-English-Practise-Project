package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.SpeechController
import com.example.data.UserProfile
import com.example.ui.components.AnimatedWaveformBars
import com.example.ui.components.SpeakMateStackTopBar
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.SpeakMateThemeExtras
import com.example.ui.viewmodel.CueCardPhase
import com.example.ui.viewmodel.CueCardUiState
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IeltsCueCardScreen(
    profile: UserProfile,
    state: CueCardUiState,
    speechController: SpeechController,
    onBack: () -> Unit,
    onShuffleCard: () -> Unit,
    onGenerateAiCard: () -> Unit,
    onTickTimer: () -> Unit,
    onSkipPrep: () -> Unit,
    onToggleRecordingPhase: () -> Unit,
    onAppendTranscript: (String) -> Unit,
    onUpdateTranscript: (String) -> Unit,
    onUpdateScratchpad: (String) -> Unit,
    onFinishAndAnalyze: () -> Unit
) {
    val context = LocalContext.current
    val extras = SpeakMateThemeExtras.colors
    val speechState by speechController.state.collectAsStateWithLifecycle()

    var showScratchpadSheet by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var micNotice by remember { mutableStateOf<String?>(null) }

    val startVoice = remember(profile.resolvedAccent, onAppendTranscript) {
        {
            speechController.startListening(accent = profile.resolvedAccent) { segment ->
                if (segment.isNotBlank()) {
                    onAppendTranscript(segment)
                }
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micNotice = null
            if (state.phase != CueCardPhase.SPEAKING) {
                onSkipPrep()
            }
            startVoice()
        } else {
            micNotice = "Microphone permission denied. Type or edit your monologue directly in the transcript box."
        }
    }

    BackHandler {
        speechController.stopListening()
        onBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            speechController.stopListening()
        }
    }

    // Countdown / count-up timer tick
    LaunchedEffect(state.phase, state.isEvaluating) {
        while (!state.isEvaluating && state.phase != CueCardPhase.PAUSED) {
            delay(1000L)
            onTickTimer()
        }
    }

    val prepFormatted = String.format(
        Locale.US,
        "%02d:%02d",
        state.prepSecondsRemaining / 60,
        state.prepSecondsRemaining % 60
    )
    val speakFormatted = String.format(
        Locale.US,
        "%02d:%02d",
        state.speakingSecondsElapsed / 60,
        state.speakingSecondsElapsed % 60
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SpeakMateStackTopBar(
                title = "IELTS Part 2 Cue Card",
                avatarUrl = profile.photoUrl,
                onBackClick = {
                    speechController.stopListening()
                    onBack()
                },
                onHelpClick = { showHelpDialog = true }
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Stage Subheader + Close
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = when (state.phase) {
                                    CueCardPhase.PREP -> extras.tertiaryFixed
                                    CueCardPhase.SPEAKING -> MaterialTheme.colorScheme.errorContainer
                                    CueCardPhase.PAUSED -> extras.primaryFixed
                                }
                            ) {
                                Text(
                                    text = when (state.phase) {
                                        CueCardPhase.PREP -> "PREPARATION STAGE"
                                        CueCardPhase.SPEAKING -> "SPEAKING LIVE"
                                        CueCardPhase.PAUSED -> "PAUSED"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = when (state.phase) {
                                        CueCardPhase.PREP -> extras.onTertiaryFixed
                                        CueCardPhase.SPEAKING -> MaterialTheme.colorScheme.onErrorContainer
                                        CueCardPhase.PAUSED -> extras.onPrimaryFixed
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Text(
                                text = state.prompt.topicTag,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                speechController.stopListening()
                                onBack()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_close_sheet),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Dual Timer Bar
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (state.phase == CueCardPhase.PREP) extras.tertiaryFixed else extras.cardSurface,
                            border = BorderStroke(
                                1.dp,
                                if (state.phase == CueCardPhase.PREP) MaterialTheme.colorScheme.tertiary else extras.cardBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { if (state.phase == CueCardPhase.PREP) onSkipPrep() }
                                .testTag("prep_timer_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "PREP TIME",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = prepFormatted,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (state.phase == CueCardPhase.PREP) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Skip",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.SkipNext,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (state.phase == CueCardPhase.SPEAKING) extras.primaryFixed else extras.cardSurface,
                            border = BorderStroke(
                                1.dp,
                                if (state.phase == CueCardPhase.SPEAKING) MaterialTheme.colorScheme.primary else extras.cardBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("speaking_timer_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "SPEAKING / 02:00",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = speakFormatted,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Official Candidate Task Card
                item {
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "OFFICIAL CANDIDATE TASK CARD",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        onClick = onShuffleCard,
                                        shape = CircleShape,
                                        color = extras.surfaceLow,
                                        border = BorderStroke(1.dp, extras.cardBorder),
                                        modifier = Modifier.testTag("shuffle_cue_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Shuffle,
                                                contentDescription = stringResource(R.string.cd_shuffle_prompt),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Shuffle",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = onGenerateAiCard,
                                        shape = CircleShape,
                                        color = extras.primaryFixed,
                                        modifier = Modifier.testTag("ai_prompt_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (state.isGeneratingPrompt) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(12.dp),
                                                    strokeWidth = 1.8.dp
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.AutoAwesome,
                                                    contentDescription = stringResource(R.string.cd_generate_ai_prompt),
                                                    tint = extras.onPrimaryFixed,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            Text(
                                                text = "AI Prompt",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = extras.onPrimaryFixed
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = state.prompt.title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Text(
                                text = "You should say:",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.prompt.bullets.forEach { bullet ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 7.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                        Text(
                                            text = bullet,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Speech Transcribe Card
                item {
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "LIVE SPEECH TRANSCRIBE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${state.wordCount} words",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            AnimatedWaveformBars(
                                isActive = speechState.isListening,
                                rmsLevel = speechState.rmsNormalized,
                                barCount = 26,
                                maxHeight = 32.dp,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = if (speechState.isListening && speechState.partialTranscript.isNotBlank()) {
                                    if (state.transcript.isBlank()) speechState.partialTranscript
                                    else "${state.transcript} ${speechState.partialTranscript}"
                                } else state.transcript,
                                onValueChange = { onUpdateTranscript(it) },
                                placeholder = {
                                    Text("Tap the microphone below to start speaking, or type your response here...")
                                },
                                minLines = 4,
                                maxLines = 7,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cue_card_transcript_input")
                            )

                            // Live metrics chips: Pace / Fluency / Pauses
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricChip(
                                    label = "Pace",
                                    value = if (state.estimatedWpm > 0) "${state.estimatedWpm} wpm" else "--",
                                    modifier = Modifier.weight(1f)
                                )
                                MetricChip(
                                    label = "Fluency",
                                    value = state.fluencyLabel,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricChip(
                                    label = "Pauses",
                                    value = "${state.pausesCount}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Error / notice banner
                val activeError = state.errorMessage ?: micNotice ?: speechState.statusNotice
                if (!activeError.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = activeError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(8.dp)) }
            }

            // Bottom Action Dock: Scratchpad + 64dp Hero Mic + Finish & Analyze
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
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Notes Scratchpad button
                        Surface(
                            onClick = { showScratchpadSheet = true },
                            shape = RoundedCornerShape(14.dp),
                            color = extras.surfaceLow,
                            border = BorderStroke(1.dp, extras.cardBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("scratchpad_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.NoteAdd,
                                    contentDescription = stringResource(R.string.cd_open_notes),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Notes",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // Hero 64dp Mic Button
                        Surface(
                            onClick = {
                                if (speechState.isListening) {
                                    speechController.stopListening()
                                    onToggleRecordingPhase()
                                } else {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        if (state.phase != CueCardPhase.SPEAKING) {
                                            onSkipPrep()
                                        }
                                        startVoice()
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            shape = CircleShape,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .size(64.dp)
                                .testTag("cue_card_mic_button")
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
                                    imageVector = if (speechState.isListening) Icons.Filled.Pause else Icons.Filled.Mic,
                                    contentDescription = stringResource(R.string.cd_record_voice),
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        // Finish & Analyze Button
                        Button(
                            onClick = {
                                speechController.stopListening()
                                onFinishAndAnalyze()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("finish_analyze_button")
                        ) {
                            Text(
                                text = "Finish & Analyze",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }

        // Evaluating overlay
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Evaluating Your Monologue",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Gemini IELTS Examiner is generating your band breakdown...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showScratchpadSheet) {
        ModalBottomSheet(
            onDismissRequest = { showScratchpadSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Prep Scratchpad Notes",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Jot down quick keywords for each bullet point during your 1-minute prep.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = state.scratchpadNotes,
                    onValueChange = onUpdateScratchpad,
                    placeholder = { Text("\u2022 Who/What:\n\u2022 Key qualities:\n\u2022 Personal impact:\n\u2022 Band 8 vocabulary:") },
                    minLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scratchpad_notes_input")
                )
                Button(
                    onClick = { showScratchpadSheet = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Done")
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("IELTS Part 2 Guide") },
            text = {
                Text(
                    "In IELTS Speaking Part 2, you have 1 minute to prepare notes and up to 2 minutes to speak continuously. " +
                        "Tap 'Skip' on Prep Time if you are ready early, use 'AI Prompt' to generate a brand-new topic via Gemini, " +
                        "and tap 'Finish & Analyze' for instant IELTS examiner scoring."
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
private fun MetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val extras = SpeakMateThemeExtras.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = extras.surfaceLow,
        border = BorderStroke(1.dp, extras.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
