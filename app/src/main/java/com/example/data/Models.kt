package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    OLED("OLED");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: LIGHT
    }
}

enum class AccentFocus(val displayName: String, val flag: String, val bcp47: String) {
    BRITISH("British", "\uD83C\uDDEC\uD83C\uDDE7", "en-GB"),
    AMERICAN("American", "\uD83C\uDDFA\uD83C\uDDF8", "en-US"),
    AUSTRALIAN("Australian", "\uD83C\uDDE6\uD83C\uDDFA", "en-AU");

    companion object {
        fun fromRaw(raw: String?): AccentFocus =
            entries.firstOrNull { it.name == raw } ?: AMERICAN
    }
}

enum class CorrectionStrictness(val title: String, val subtitle: String) {
    GENTLE("Gentle Coaching", "Prioritizes conversational flow over grammar"),
    BALANCED("Balanced (Default)", "Pinpoints recurring syntax and phoneme slips"),
    STRICT("Strict IELTS Examiner", "Real-time scrutiny on lexical richness & pauses");

    companion object {
        fun fromRaw(raw: String?): CorrectionStrictness =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

enum class AudioQualityPreset(val title: String, val subtitle: String) {
    STUDIO_HD("Studio HD Voice", "Enhanced noise-canceling & crystal TTS"),
    STANDARD("Standard Adaptive", "Balanced bandwidth for mobile data"),
    OFFLINE_LOW("Data Saver", "Compact speech processing for weak networks");

    companion object {
        fun fromRaw(raw: String?): AudioQualityPreset =
            entries.firstOrNull { it.name == raw } ?: STUDIO_HD
    }
}

enum class PracticeMode(val displayName: String) {
    CONVERSATION("AI Conversation"),
    IELTS_PART_1("IELTS Part 1 Interview"),
    IELTS_PART_2("IELTS Part 2 Cue Card"),
    IELTS_PART_3("IELTS Part 3 Discussion"),
    IELTS_FULL("IELTS Full Mock Test"),
    PRONUNCIATION("Pronunciation Coach"),
    GRAMMAR("Grammar Coach");

    companion object {
        fun fromRaw(raw: String?): PracticeMode =
            entries.firstOrNull { it.name == raw } ?: CONVERSATION
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Learner",
    val email: String = "",
    val photoUrl: String? = null,
    val cefrLevel: String = "B2",
    val targetBand: Double = 7.5,
    val currentBand: Double = 6.5,
    val targetAccent: String = AccentFocus.AMERICAN.name,
    val dailyGoalMinutes: Long = 20L,
    val todayMinutes: Long = 15L,
    val correctionStrictness: String = CorrectionStrictness.BALANCED.name,
    val primaryPurpose: String = "IELTS Academic Preparation",
    val dailyReminderEnabled: Boolean = true,
    val streakFreezeEnabled: Boolean = true,
    val vocabWordAlertEnabled: Boolean = true,
    val themeMode: String = ThemeMode.LIGHT.name,
    val audioQuality: String = AudioQualityPreset.STUDIO_HD.name,
    val streakDays: Long = 6L,
    val bestStreakDays: Long = 14L,
    val totalPracticeMinutes: Long = 870L,
    val sessionsCompleted: Long = 48L,
    val vocabMastered: Long = 184L,
    val weeklyMinutes: List<Long> = listOf(18L, 25L, 22L, 15L, 30L, 24L, 15L),
    val bandHistory: List<Double> = listOf(5.5, 5.5, 6.0, 6.0, 6.5, 6.5),
    val pronunciationScore: Long = 78L,
    val grammarScore: Long = 68L,
    val vocabularyScore: Long = 84L,
    val fluencyScore: Long = 74L,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    val firstName: String
        get() = displayName.trim().substringBefore(" ").ifBlank { "Learner" }

    val resolvedThemeMode: ThemeMode
        get() = ThemeMode.fromRaw(themeMode)

    val resolvedAccent: AccentFocus
        get() = AccentFocus.fromRaw(targetAccent)

    val resolvedStrictness: CorrectionStrictness
        get() = CorrectionStrictness.fromRaw(correctionStrictness)

    val resolvedAudioQuality: AudioQualityPreset
        get() = AudioQualityPreset.fromRaw(audioQuality)

    val dailyProgressFraction: Float
        get() = if (dailyGoalMinutes <= 0L) 0f
        else (todayMinutes.toFloat() / dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)

    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to userId,
            "displayName" to displayName.trim().take(60).ifBlank { "Learner" },
            "email" to email.trim().take(120),
            "photoUrl" to photoUrl?.takeIf { it.isNotBlank() }?.take(500),
            "cefrLevel" to cefrLevel,
            "targetBand" to targetBand.coerceIn(5.0, 9.0),
            "currentBand" to currentBand.coerceIn(0.0, 9.0),
            "targetAccent" to AccentFocus.fromRaw(targetAccent).name,
            "dailyGoalMinutes" to dailyGoalMinutes.coerceIn(5L, 60L),
            "todayMinutes" to todayMinutes.coerceIn(0L, 600L),
            "correctionStrictness" to CorrectionStrictness.fromRaw(correctionStrictness).name,
            "primaryPurpose" to primaryPurpose.trim().take(80).ifBlank { "IELTS Academic Preparation" },
            "dailyReminderEnabled" to dailyReminderEnabled,
            "streakFreezeEnabled" to streakFreezeEnabled,
            "vocabWordAlertEnabled" to vocabWordAlertEnabled,
            "themeMode" to ThemeMode.fromRaw(themeMode).name,
            "audioQuality" to AudioQualityPreset.fromRaw(audioQuality).name,
            "streakDays" to streakDays.coerceIn(0L, 3650L),
            "bestStreakDays" to bestStreakDays.coerceIn(0L, 3650L),
            "totalPracticeMinutes" to totalPracticeMinutes.coerceIn(0L, 100000L),
            "sessionsCompleted" to sessionsCompleted.coerceIn(0L, 100000L),
            "vocabMastered" to vocabMastered.coerceIn(0L, 50000L),
            "weeklyMinutes" to (if (weeklyMinutes.size == 7) weeklyMinutes else listOf(18L, 25L, 22L, 15L, 30L, 24L, 15L)),
            "bandHistory" to bandHistory.takeLast(12),
            "pronunciationScore" to pronunciationScore.coerceIn(0L, 100L),
            "grammarScore" to grammarScore.coerceIn(0L, 100L),
            "vocabularyScore" to vocabularyScore.coerceIn(0L, 100L),
            "fluencyScore" to fluencyScore.coerceIn(0L, 100L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

data class VocabUpgradeItem(
    val usedWord: String,
    val label: String,
    val alternatives: List<String>
)

data class StrategyTipItem(
    val title: String,
    val detail: String
)

@Keep
@IgnoreExtraProperties
data class PracticeSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val mode: String = PracticeMode.CONVERSATION.name,
    val topic: String = "Daily Life",
    val durationSeconds: Long = 0L,
    val transcript: String = "",
    val overallBand: Double = 6.5,
    val cefrLabel: String = "B2 Upper-Intermediate",
    val fluencyBand: Double = 6.5,
    val fluencyNote: String = "Good pacing, steady flow with minor pauses.",
    val lexicalBand: Double = 7.0,
    val lexicalNote: String = "Natural phrases, appropriate idiomatic collocations.",
    val grammarBand: Double = 6.0,
    val grammarNote: String = "Minor tense consistency lapses in past narration.",
    val pronunciationBand: Double = 6.5,
    val pronunciationNote: String = "Clear pitch intonation, mild vowel reductions.",
    val grammarOriginal: String = "",
    val grammarCorrected: String = "",
    val grammarExplanation: String = "",
    val vocabUpgrades: List<String> = emptyList(),
    val strategyTips: List<String> = emptyList(),
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null
) {
    val resolvedMode: PracticeMode
        get() = PracticeMode.fromRaw(mode)

    val formattedDuration: String
        get() {
            val mins = durationSeconds / 60
            val secs = durationSeconds % 60
            return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
        }

    val shortMinutesLabel: String
        get() {
            val mins = ((durationSeconds + 30) / 60).coerceAtLeast(1)
            return "$mins mins"
        }

    fun parsedVocabUpgrades(): List<VocabUpgradeItem> = vocabUpgrades.mapNotNull { entry ->
        val parts = entry.split("|")
        if (parts.size >= 3) {
            VocabUpgradeItem(
                usedWord = parts[0].trim(),
                label = parts[1].trim(),
                alternatives = parts[2].split(",").map { it.trim() }.filter { it.isNotEmpty() }
            )
        } else null
    }

    fun parsedStrategyTips(): List<StrategyTipItem> = strategyTips.mapNotNull { entry ->
        val parts = entry.split("|")
        if (parts.size >= 2) {
            StrategyTipItem(title = parts[0].trim(), detail = parts[1].trim())
        } else if (entry.isNotBlank()) {
            StrategyTipItem(title = "Examiner Focus", detail = entry.trim())
        } else null
    }

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.trim().take(120).ifBlank { "Speaking Practice" },
        "mode" to PracticeMode.fromRaw(mode).name,
        "topic" to topic.trim().take(80).ifBlank { "General" },
        "durationSeconds" to durationSeconds.coerceIn(0L, 7200L),
        "transcript" to transcript.take(15000),
        "overallBand" to overallBand.coerceIn(0.0, 9.0),
        "cefrLabel" to cefrLabel.trim().take(60).ifBlank { "B2 Upper-Intermediate" },
        "fluencyBand" to fluencyBand.coerceIn(0.0, 9.0),
        "fluencyNote" to fluencyNote.take(300),
        "lexicalBand" to lexicalBand.coerceIn(0.0, 9.0),
        "lexicalNote" to lexicalNote.take(300),
        "grammarBand" to grammarBand.coerceIn(0.0, 9.0),
        "grammarNote" to grammarNote.take(300),
        "pronunciationBand" to pronunciationBand.coerceIn(0.0, 9.0),
        "pronunciationNote" to pronunciationNote.take(300),
        "grammarOriginal" to grammarOriginal.take(500),
        "grammarCorrected" to grammarCorrected.take(500),
        "grammarExplanation" to grammarExplanation.take(600),
        "vocabUpgrades" to vocabUpgrades.take(6).map { it.take(240) },
        "strategyTips" to strategyTips.take(5).map { it.take(320) },
        "createdAt" to FieldValue.serverTimestamp()
    )
}

data class ChatMessage(
    val id: String,
    val isFromAi: Boolean,
    val text: String,
    val timestampLabel: String,
    val audioDurationLabel: String = "0:05",
    val pronunciationPercent: Int? = null,
    val intonationNote: String? = null
)

data class CueCardPrompt(
    val id: String,
    val title: String,
    val subtitle: String,
    val bullets: List<String>,
    val topicTag: String,
    val imageUrl: String? = null
)

data class WordOfTheDay(
    val word: String,
    val phonetic: String,
    val partOfSpeech: String,
    val definition: String,
    val exampleBefore: String,
    val exampleHighlight: String,
    val exampleAfter: String
)

object DesignAssets {
    // Hotlinked directly from Stitch HTML artifacts per design/prompt.txt
    const val LOGO_URL =
        "https://lh3.googleusercontent.com/aida-public/AB6AXuBY4GoH3zmEt7t1iYUjI_17lsi1vcH3Sy8KF_pJELrzfx13zMEViOGSzQSIDXA3BOWKiyHO8Pa7Gvuh0JC8yNIPPQZK_VPU1MaIdZ9NmylF-7UGxsz-sRDEq9NSLO_yktK_2zQIZ7ef2b34EhzH8cfr1zCf1XAsNB52ioxDLqedvhyGpWvNMdrDhitQ0qUbzr8QFjjfuiMNQR6EZvYKpWsZ3FtzscrV8MSdoaWq9Bc"
    const val DEFAULT_AVATAR_URL =
        "https://lh3.googleusercontent.com/aida-public/AB6AXuD-1XB_rYwF-19SjHY_N-zWi58LLIj_FPMY6xHoaY-mV1M4pTln-TDZPhKnPbjnGQ084S6amHuxf3Vdm7b0frdNAQEF5hU3Mm-4KQ0NTVieSuvMcoR7qyPY8G-Xv3ADyB5irHlHR-26kuBqR5LJE-4aaONjXUbHxbsAGK3aC5q4qG2eEW-3onNEdLD6SxmfcOz5hqLh52BJz5zmWxVxZT70193FWec3AymK0gpCwFQ"
    const val PROFILE_PORTRAIT_URL =
        "https://lh3.googleusercontent.com/aida-public/AB6AXuAikYkCS71BJlB_tnK6b_j31nEq48NJ1dbVPpt4oHEIGh_chdL29MtRPAwi6aHH7gj_p5Bl6gLdZLfUWtewfh9NjwNtpLL44On0iuDA1g5UlP7W1CKowr_c88plzpW2qQjzT9FEOaH3meFRQJJMAWkgn5YHFCEz6RsBMy47Q7zYP9V_OoZAWl1y9uS2Be_D7Wx5omEdUjCBJgK7Px4LEaLtJwyT1JqX9tTg8-u8soY"
    const val COACH_EMMA_URL =
        "https://lh3.googleusercontent.com/aida-public/AB6AXuDgm6In3AxXfLtAZevOUolZ5cBF_m6WeY4O1sVRtge-D8xC1J8V_vJ_8Zh4mvuC9c7Dpw6ZixmxqAOiKZiJyfnfA4fusoZdhUSjnt-fVWq2VybSg1tJBeoBxFFvDAa5DK2pcswVWLJ4J6j58yjl_ljDGla_o9ZJQ-PyNi5r_XXy_Cd0eMNeZ2HF_V2x9AhKGyT8wMstAsEbCPIUuQrAWwIVub60oWkiuXQQq-ye97U"
    const val FEATURED_CUE_CITY_URL =
        "https://lh3.googleusercontent.com/aida-public/AB6AXuA54Cgr4tVDVvfD5zFDGAJgdXUVq3B6RH8Es9aesqsy0_zydgAgErFB2m_KaKZAy7CPRH1O1yINbZeQFlLTp0J47VKD55hIC5bdCxdTnkBw9AzH8TZvSpTpIJdBFrYmW6ZC27kqS7kzzKDk-IOGWKIFkeSGNLu9HfzUHCALWgyfseQ6kvJHd5JjF0_-koATNZS75tfKRIwWzEC9LHm9oGalkFmDkDy-eQeBlvhU_40"
}

object CuratedContent {
    val wordsOfTheDay = listOf(
        WordOfTheDay(
            word = "Eloquent",
            phonetic = "/\u02C8el.\u0259.kw\u0259nt/",
            partOfSpeech = "adj.",
            definition = "Fluent or persuasive in speaking or writing.",
            exampleBefore = "\"Her ",
            exampleHighlight = "eloquent",
            exampleAfter = " speech impressed the IELTS examiners.\""
        ),
        WordOfTheDay(
            word = "Articulate",
            phonetic = "/\u0251\u02D0r\u02C8t\u026A.kj\u0259.l\u0259t/",
            partOfSpeech = "adj.",
            definition = "Able to express thoughts and ideas clearly and effectively.",
            exampleBefore = "\"She remained calm and ",
            exampleHighlight = "articulate",
            exampleAfter = " throughout the behavioral interview.\""
        ),
        WordOfTheDay(
            word = "Resilient",
            phonetic = "/r\u026A\u02C8z\u026Al.j\u0259nt/",
            partOfSpeech = "adj.",
            definition = "Able to withstand or recover quickly from difficult conditions.",
            exampleBefore = "\"Building ",
            exampleHighlight = "resilient",
            exampleAfter = " coastal cities requires long-term urban planning.\""
        ),
        WordOfTheDay(
            word = "Pivotal",
            phonetic = "/\u02C8p\u026Av.\u0259.t\u0259l/",
            partOfSpeech = "adj.",
            definition = "Of crucial importance in relation to the development or success of something.",
            exampleBefore = "\"My mentor played a ",
            exampleHighlight = "pivotal",
            exampleAfter = " role in shaping my academic ambitions.\""
        )
    )

    val cueCards = listOf(
        CueCardPrompt(
            id = "inspiring_person",
            title = "Describe a person who inspired you.",
            subtitle = "Share who they are, their qualities, and how they shaped your path.",
            bullets = listOf(
                "Who this person is and how you know them",
                "What special qualities or achievements they have",
                "How they influenced your life or decisions",
                "And explain why you consider them such an inspirational figure."
            ),
            topicTag = "Inspiring Person"
        ),
        CueCardPrompt(
            id = "environmental_issue",
            title = "Describe an environmental issue in your city.",
            subtitle = "Explain causes, long-term impacts, and actionable civic solutions you would recommend.",
            bullets = listOf(
                "What the environmental problem is and where it occurs",
                "What the main causes of this issue are",
                "How it affects local residents and daily life",
                "And explain what steps citizens or leaders should take to address it."
            ),
            topicTag = "Environment",
            imageUrl = DesignAssets.FEATURED_CUE_CITY_URL
        ),
        CueCardPrompt(
            id = "memorable_journey",
            title = "Describe a memorable journey that did not go as planned.",
            subtitle = "Walk through the unexpected turn and how you adapted.",
            bullets = listOf(
                "Where you were going and who you travelled with",
                "What unexpected event happened during the trip",
                "How you resolved the situation",
                "And explain why this journey still stands out in your memory."
            ),
            topicTag = "Travel"
        ),
        CueCardPrompt(
            id = "useful_technology",
            title = "Describe a piece of technology you find indispensable.",
            subtitle = "Explain how it improves productivity and any drawbacks.",
            bullets = listOf(
                "What the technology is and when you started using it",
                "How frequently you rely on it in daily life",
                "What specific tasks it helps you accomplish",
                "And explain how your routine would change without it."
            ),
            topicTag = "Technology"
        )
    )

    val conversationTopics = listOf(
        "Daily Life",
        "Travel",
        "Work & Careers",
        "Education",
        "Technology",
        "Culture"
    )

    val primaryPurposeOptions = listOf(
        "IELTS Academic Preparation",
        "IELTS General Training",
        "Job Interview Preparation",
        "Business Communication",
        "Everyday Conversational Fluency"
    )
}
