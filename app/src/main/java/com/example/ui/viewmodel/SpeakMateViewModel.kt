package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccentFocus
import com.example.data.AudioQualityPreset
import com.example.data.ChatMessage
import com.example.data.CorrectionStrictness
import com.example.data.CueCardPrompt
import com.example.data.CuratedContent
import com.example.data.GeminiCoachService
import com.example.data.PracticeMode
import com.example.data.PracticeSession
import com.example.data.SpeakMateRepository
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "SpeakMateVM"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ConversationUiState(
    val mode: PracticeMode = PracticeMode.CONVERSATION,
    val selectedTopic: String = "Daily Life",
    val messages: List<ChatMessage> = emptyList(),
    val suggestionTitle: String = "Suggestion: Expand your response",
    val suggestionPhrase: String = "\"I'm currently focusing on... and what surprised me most was...\"",
    val isAiResponding: Boolean = false,
    val isEvaluating: Boolean = false,
    val elapsedSeconds: Int = 0,
    val ttsSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

enum class CueCardPhase {
    PREP,
    SPEAKING,
    PAUSED
}

data class CueCardUiState(
    val prompt: CueCardPrompt = CuratedContent.cueCards.first(),
    val phase: CueCardPhase = CueCardPhase.SPEAKING,
    val prepSecondsRemaining: Int = 60,
    val speakingSecondsElapsed: Int = 0,
    val transcript: String = "",
    val scratchpadNotes: String = "",
    val pausesCount: Int = 0,
    val isGeneratingPrompt: Boolean = false,
    val isEvaluating: Boolean = false,
    val errorMessage: String? = null
) {
    val wordCount: Int
        get() = transcript.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    val estimatedWpm: Int
        get() = if (speakingSecondsElapsed >= 5 && wordCount > 0) {
            ((wordCount * 60) / speakingSecondsElapsed).coerceIn(60, 220)
        } else if (wordCount > 0) {
            132
        } else 0

    val fluencyLabel: String
        get() = when {
            wordCount < 10 -> "Warming up"
            estimatedWpm in 115..165 -> "High"
            estimatedWpm >= 95 -> "Steady"
            else -> "Building"
        }
}

class SpeakMateViewModel(
    private val repository: SpeakMateRepository,
    private val geminiService: GeminiCoachService,
    private val themePreferences: ThemePreferences,
    private val currentUserId: String
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            if (profile != null) UiState.Success(profile) else UiState.Loading
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val sessionsState: StateFlow<UiState<List<PracticeSession>>> = repository.observeSessions(currentUserId)
        .map<List<PracticeSession>, UiState<List<PracticeSession>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing sessions", root)
            emit(UiState.Error(root.message ?: "Failed to load sessions"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _wordIndex = MutableStateFlow(0)
    val wordIndex: StateFlow<Int> = _wordIndex.asStateFlow()

    private val _conversationState = MutableStateFlow(ConversationUiState())
    val conversationState: StateFlow<ConversationUiState> = _conversationState.asStateFlow()

    private val _cueCardState = MutableStateFlow(CueCardUiState())
    val cueCardState: StateFlow<CueCardUiState> = _cueCardState.asStateFlow()

    private val _selectedFeedbackSession = MutableStateFlow<PracticeSession?>(null)
    val selectedFeedbackSession: StateFlow<PracticeSession?> = _selectedFeedbackSession.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val timeFormatter = SimpleDateFormat("hh:mm a", Locale.US)

    private fun currentProfileOrDefault(): UserProfile =
        (profileState.value as? UiState.Success)?.data ?: UserProfile(userId = currentUserId)

    fun ensureProfileInitialized(displayName: String, email: String, photoUrl: String?) {
        viewModelScope.launch {
            val result = repository.ensureUserProfile(currentUserId, displayName, email, photoUrl)
            result.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Could not initialize profile."
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun nextWordOfDay() {
        _wordIndex.update { (it + 1) % CuratedContent.wordsOfTheDay.size }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.setThemeMode(mode)
            repository.updatePreferences(currentUserId, mapOf("themeMode" to mode.name))
        }
    }

    fun cycleThemeMode(currentMode: ThemeMode) {
        val next = when (currentMode) {
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.OLED
            ThemeMode.OLED -> ThemeMode.LIGHT
        }
        setThemeMode(next)
    }

    fun updateAccent(accent: AccentFocus) {
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, mapOf("targetAccent" to accent.name))
                .onFailure { _toastMessage.value = "Failed to save accent preference." }
        }
    }

    fun updateDailyGoal(minutes: Long) {
        val bounded = minutes.coerceIn(5L, 60L)
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, mapOf("dailyGoalMinutes" to bounded))
                .onFailure { _toastMessage.value = "Failed to update daily goal." }
        }
    }

    fun updateStrictness(strictness: CorrectionStrictness) {
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, mapOf("correctionStrictness" to strictness.name))
                .onFailure { _toastMessage.value = "Failed to save strictness." }
        }
    }

    fun updatePrimaryPurpose(purpose: String) {
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, mapOf("primaryPurpose" to purpose.take(80)))
                .onFailure { _toastMessage.value = "Failed to update learning goal." }
        }
    }

    fun updateTargetBand(band: Double) {
        val bounded = band.coerceIn(5.0, 9.0)
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, mapOf("targetBand" to bounded))
                .onFailure { _toastMessage.value = "Failed to update target band." }
        }
    }

    fun updateReminderToggle(field: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, mapOf(field to enabled))
                .onFailure { _toastMessage.value = "Failed to update setting." }
        }
    }

    fun updateAudioQuality(preset: AudioQualityPreset) {
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, mapOf("audioQuality" to preset.name))
                .onFailure { _toastMessage.value = "Failed to update audio quality." }
        }
    }

    fun updateProfileDetails(displayName: String? = null, photoUrl: String? = null) {
        val updates = mutableMapOf<String, Any>()
        displayName?.trim()?.take(60)?.takeIf { it.isNotBlank() }?.let {
            updates["displayName"] = it
        }
        photoUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() }?.let {
            updates["photoUrl"] = it
        }
        if (updates.isEmpty()) return
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, updates)
                .onSuccess { _toastMessage.value = "Profile updated." }
                .onFailure { _toastMessage.value = "Failed to update profile." }
        }
    }

    // --- AI CONVERSATION LOGIC ---

    fun startConversation(mode: PracticeMode = PracticeMode.CONVERSATION, topic: String = "Daily Life") {
        val firstName = currentProfileOrDefault().firstName
        val now = timeFormatter.format(Date())
        val openingText = when (mode) {
            PracticeMode.IELTS_PART_1 ->
                "Hello $firstName! Welcome to IELTS Speaking Part 1. Let's start with a familiar topic: $topic. Could you tell me a little about your daily routine or what you enjoy most about it?"
            PracticeMode.IELTS_PART_3 ->
                "Welcome to IELTS Part 3 Two-Way Discussion on $topic, $firstName. How do you think attitudes toward $topic have changed compared to twenty years ago?"
            PracticeMode.IELTS_FULL ->
                "Hello $firstName! I'm Emma, your IELTS Mock Examiner. We'll cover warm-up questions, an extended response, and follow-up analysis. To start, what do you currently do—do you work or study?"
            PracticeMode.PRONUNCIATION ->
                "Hi $firstName! Ready for Pronunciation & Intonation coaching on $topic? Try saying a full sentence about your week, focusing on clear word endings and natural rhythm."
            PracticeMode.GRAMMAR ->
                "Hi $firstName! Let's sharpen your spoken grammar around $topic. Tell me about a memorable experience you had recently using past tenses."
            else ->
                "Hi $firstName! Let's practice English on $topic. What has been the highlight of your day so far?"
        }
        val starterSuggestion = when (mode) {
            PracticeMode.IELTS_PART_3 -> "\"From my perspective, the biggest shift has been... primarily because...\""
            PracticeMode.GRAMMAR -> "\"Last week, I had been planning to... when I unexpectedly discovered...\""
            else -> "\"I'm currently focusing on... and what made it really enjoyable was...\""
        }
        _conversationState.value = ConversationUiState(
            mode = mode,
            selectedTopic = topic,
            messages = listOf(
                ChatMessage(
                    id = "ai_init_${System.currentTimeMillis()}",
                    isFromAi = true,
                    text = openingText,
                    timestampLabel = "Emma \u2022 $now",
                    audioDurationLabel = "0:06"
                )
            ),
            suggestionTitle = "Suggestion: Expand your response",
            suggestionPhrase = starterSuggestion
        )
    }

    fun selectConversationTopic(topic: String) {
        val mode = _conversationState.value.mode
        startConversation(mode, topic)
    }

    fun incrementConversationTimer() {
        _conversationState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
    }

    fun cycleTtsSpeed() {
        _conversationState.update { state ->
            val next = when {
                state.ttsSpeed < 0.9f -> 1.0f
                state.ttsSpeed < 1.1f -> 1.2f
                else -> 0.8f
            }
            state.copy(ttsSpeed = next)
        }
    }

    fun sendConversationTurn(rawUserText: String, onAiReplyReady: (String) -> Unit = {}) {
        val text = rawUserText.trim()
        if (text.isBlank() || _conversationState.value.isAiResponding) return

        val now = timeFormatter.format(Date())
        val userMsgId = "user_${System.currentTimeMillis()}"
        val userMsg = ChatMessage(
            id = userMsgId,
            isFromAi = false,
            text = text,
            timestampLabel = "You \u2022 $now"
        )
        val currentState = _conversationState.value
        val updatedMessages = currentState.messages + userMsg

        _conversationState.update {
            it.copy(
                messages = updatedMessages,
                isAiResponding = true,
                errorMessage = null
            )
        }

        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            val result = geminiService.generateCoachReply(
                mode = currentState.mode,
                topic = currentState.selectedTopic,
                strictness = profile.resolvedStrictness,
                accent = profile.resolvedAccent,
                history = currentState.messages,
                userMessage = text
            )
            result.onSuccess { turn ->
                val replyTime = timeFormatter.format(Date())
                val estDurationSec = (turn.reply.split(" ").size / 2.5).toInt().coerceIn(3, 18)
                val durationStr = String.format(Locale.US, "0:%02d", estDurationSec)
                val aiMsg = ChatMessage(
                    id = "ai_${System.currentTimeMillis()}",
                    isFromAi = true,
                    text = turn.reply,
                    timestampLabel = "Emma \u2022 $replyTime",
                    audioDurationLabel = durationStr
                )
                _conversationState.update { state ->
                    val annotated = state.messages.map { msg ->
                        if (msg.id == userMsgId) {
                            msg.copy(
                                pronunciationPercent = turn.pronunciationPercent,
                                intonationNote = turn.intonationNote
                            )
                        } else msg
                    }
                    state.copy(
                        messages = annotated + aiMsg,
                        suggestionTitle = "Suggestion: ${turn.suggestionTitle}",
                        suggestionPhrase = turn.suggestionPhrase,
                        isAiResponding = false,
                        errorMessage = null
                    )
                }
                onAiReplyReady(turn.reply)
            }.onFailure { err ->
                _conversationState.update {
                    it.copy(
                        isAiResponding = false,
                        errorMessage = err.localizedMessage ?: "AI Coach could not respond. Check connection and try again."
                    )
                }
            }
        }
    }

    fun finishConversationAndEvaluate(onEvaluated: (PracticeSession) -> Unit) {
        val state = _conversationState.value
        if (state.isEvaluating) return
        val userTranscript = state.messages
            .filter { !it.isFromAi }
            .joinToString("\n") { it.text }
            .trim()

        if (userTranscript.isBlank()) {
            _conversationState.update {
                it.copy(errorMessage = "Speak or type at least one response before ending for AI evaluation.")
            }
            return
        }

        _conversationState.update { it.copy(isEvaluating = true, errorMessage = null) }
        val profile = currentProfileOrDefault()
        val sessionTitle = "${state.mode.displayName}: ${state.selectedTopic}"
        val durationSec = state.elapsedSeconds.toLong().coerceAtLeast(30L)

        viewModelScope.launch {
            val evalResult = geminiService.evaluateSpeakingSession(
                userId = currentUserId,
                mode = state.mode,
                topic = state.selectedTopic,
                title = sessionTitle,
                transcript = userTranscript,
                durationSeconds = durationSec,
                strictness = profile.resolvedStrictness
            )
            evalResult.onSuccess { evaluatedSession ->
                val saveResult = repository.saveSessionAndUpdateStats(
                    userId = currentUserId,
                    currentProfile = profile,
                    session = evaluatedSession
                )
                saveResult.onSuccess { saved ->
                    _selectedFeedbackSession.value = saved
                    _conversationState.update { it.copy(isEvaluating = false) }
                    onEvaluated(saved)
                }.onFailure { err ->
                    _selectedFeedbackSession.value = evaluatedSession
                    _conversationState.update {
                        it.copy(
                            isEvaluating = false,
                            errorMessage = "Evaluated, but cloud save failed: ${err.localizedMessage}"
                        )
                    }
                    onEvaluated(evaluatedSession)
                }
            }.onFailure { err ->
                _conversationState.update {
                    it.copy(
                        isEvaluating = false,
                        errorMessage = err.localizedMessage ?: "AI evaluation failed. Please try again."
                    )
                }
            }
        }
    }

    // --- IELTS CUE CARD PRACTICE LOGIC ---

    fun openCueCard(prompt: CueCardPrompt = CuratedContent.cueCards.first()) {
        _cueCardState.value = CueCardUiState(
            prompt = prompt,
            phase = CueCardPhase.PREP,
            prepSecondsRemaining = 60,
            speakingSecondsElapsed = 0,
            transcript = "",
            scratchpadNotes = "",
            pausesCount = 0
        )
    }

    fun shuffleCueCard() {
        val currentId = _cueCardState.value.prompt.id
        val idx = CuratedContent.cueCards.indexOfFirst { it.id == currentId }
        val nextPrompt = CuratedContent.cueCards[(idx + 1) % CuratedContent.cueCards.size]
        openCueCard(nextPrompt)
    }

    fun generateAiCueCard() {
        if (_cueCardState.value.isGeneratingPrompt) return
        _cueCardState.update { it.copy(isGeneratingPrompt = true, errorMessage = null) }
        viewModelScope.launch {
            geminiService.generateFreshCueCard()
                .onSuccess { fresh ->
                    _cueCardState.value = CueCardUiState(
                        prompt = fresh,
                        phase = CueCardPhase.PREP,
                        prepSecondsRemaining = 60
                    )
                }
                .onFailure { err ->
                    _cueCardState.update {
                        it.copy(
                            isGeneratingPrompt = false,
                            errorMessage = err.localizedMessage ?: "Could not generate cue card."
                        )
                    }
                }
        }
    }

    fun tickCueCardTimer() {
        _cueCardState.update { state ->
            when (state.phase) {
                CueCardPhase.PREP -> {
                    if (state.prepSecondsRemaining > 1) {
                        state.copy(prepSecondsRemaining = state.prepSecondsRemaining - 1)
                    } else {
                        state.copy(prepSecondsRemaining = 0, phase = CueCardPhase.SPEAKING)
                    }
                }
                CueCardPhase.SPEAKING -> {
                    if (state.speakingSecondsElapsed < 120) {
                        state.copy(speakingSecondsElapsed = state.speakingSecondsElapsed + 1)
                    } else {
                        state.copy(phase = CueCardPhase.PAUSED)
                    }
                }
                CueCardPhase.PAUSED -> state
            }
        }
    }

    fun skipPrepAndStartSpeaking() {
        _cueCardState.update {
            it.copy(prepSecondsRemaining = 0, phase = CueCardPhase.SPEAKING)
        }
    }

    fun toggleCueCardRecording() {
        _cueCardState.update { state ->
            when (state.phase) {
                CueCardPhase.PREP -> state.copy(prepSecondsRemaining = 0, phase = CueCardPhase.SPEAKING)
                CueCardPhase.SPEAKING -> state.copy(
                    phase = CueCardPhase.PAUSED,
                    pausesCount = state.pausesCount + 1
                )
                CueCardPhase.PAUSED -> state.copy(phase = CueCardPhase.SPEAKING)
            }
        }
    }

    fun appendCueCardTranscript(spokenSegment: String) {
        val clean = spokenSegment.trim()
        if (clean.isBlank()) return
        _cueCardState.update { state ->
            val combined = if (state.transcript.isBlank()) clean else "${state.transcript} $clean"
            state.copy(transcript = combined, errorMessage = null)
        }
    }

    fun updateCueCardTranscript(newText: String) {
        _cueCardState.update { it.copy(transcript = newText, errorMessage = null) }
    }

    fun updateScratchpadNotes(notes: String) {
        _cueCardState.update { it.copy(scratchpadNotes = notes) }
    }

    fun finishCueCardAndEvaluate(onEvaluated: (PracticeSession) -> Unit) {
        val state = _cueCardState.value
        if (state.isEvaluating) return
        val fullTranscript = state.transcript.trim()
        if (fullTranscript.length < 15) {
            _cueCardState.update {
                it.copy(errorMessage = "Please record or type at least a couple of sentences before analyzing.")
            }
            return
        }

        _cueCardState.update {
            it.copy(phase = CueCardPhase.PAUSED, isEvaluating = true, errorMessage = null)
        }
        val profile = currentProfileOrDefault()
        val durationSec = state.speakingSecondsElapsed.toLong().coerceAtLeast(45L)

        viewModelScope.launch {
            val evalResult = geminiService.evaluateSpeakingSession(
                userId = currentUserId,
                mode = PracticeMode.IELTS_PART_2,
                topic = state.prompt.topicTag,
                title = state.prompt.title,
                transcript = fullTranscript,
                durationSeconds = durationSec,
                strictness = profile.resolvedStrictness
            )
            evalResult.onSuccess { evaluated ->
                val saveResult = repository.saveSessionAndUpdateStats(
                    userId = currentUserId,
                    currentProfile = profile,
                    session = evaluated
                )
                saveResult.onSuccess { saved ->
                    _selectedFeedbackSession.value = saved
                    _cueCardState.update { it.copy(isEvaluating = false) }
                    onEvaluated(saved)
                }.onFailure { err ->
                    _selectedFeedbackSession.value = evaluated
                    _cueCardState.update {
                        it.copy(
                            isEvaluating = false,
                            errorMessage = "Analyzed, but failed to save to cloud: ${err.localizedMessage}"
                        )
                    }
                    onEvaluated(evaluated)
                }
            }.onFailure { err ->
                _cueCardState.update {
                    it.copy(
                        isEvaluating = false,
                        errorMessage = err.localizedMessage ?: "AI analysis failed. Please try again."
                    )
                }
            }
        }
    }

    fun selectSessionForResults(session: PracticeSession) {
        _selectedFeedbackSession.value = session
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(currentUserId, sessionId)
                .onFailure { _toastMessage.value = "Failed to delete session." }
        }
    }
}
