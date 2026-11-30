package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.roundToInt

private const val TAG = "GeminiCoachService"
private const val MODEL_NAME = "gemini-3.8-flash"

data class CoachTurnResponse(
    val reply: String,
    val pronunciationPercent: Int,
    val intonationNote: String,
    val suggestionTitle: String,
    val suggestionPhrase: String
)

class GeminiCoachService {

    private val coachTurnSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(description = "Natural, warm conversational coach reply (2-3 sentences max) with one engaging follow-up question."),
            "pronunciationPercent" to Schema.integer(description = "Estimated clarity/fluency score from 65 to 99 based on natural phrasing."),
            "intonationNote" to Schema.string(description = "Very short 1-2 word tone feedback like Smooth, Expressive, Natural, Steady, or Clear."),
            "suggestionTitle" to Schema.string(description = "Short coaching tip title like Expand your response or Use a linking phrase."),
            "suggestionPhrase" to Schema.string(description = "Concrete sentence starter in quotes the learner can use in their next reply.")
        )
    )

    private val evaluationSchema = Schema.obj(
        properties = mapOf(
            "overallBand" to Schema.double(description = "IELTS overall speaking band score from 4.0 to 9.0 in 0.5 increments."),
            "cefrLabel" to Schema.string(description = "CEFR label such as B1 Intermediate, B2 Upper-Intermediate, or C1 Advanced."),
            "fluencyBand" to Schema.double(description = "Fluency & Coherence band score from 4.0 to 9.0 in 0.5 increments."),
            "fluencyNote" to Schema.string(description = "Concise 8-14 word feedback on pacing and cohesion."),
            "lexicalBand" to Schema.double(description = "Lexical Resource band score from 4.0 to 9.0 in 0.5 increments."),
            "lexicalNote" to Schema.string(description = "Concise 8-14 word feedback on vocabulary variety and collocations."),
            "grammarBand" to Schema.double(description = "Grammatical Range & Accuracy band score from 4.0 to 9.0 in 0.5 increments."),
            "grammarNote" to Schema.string(description = "Concise 8-14 word feedback on tense control and syntax."),
            "pronunciationBand" to Schema.double(description = "Pronunciation band score from 4.0 to 9.0 in 0.5 increments."),
            "pronunciationNote" to Schema.string(description = "Concise 8-14 word feedback on clarity and stress."),
            "grammarOriginal" to Schema.string(description = "One real sentence or clause from the learner's transcript that can be improved."),
            "grammarCorrected" to Schema.string(description = "Band 8.0 natural reconstruction of that sentence."),
            "grammarExplanation" to Schema.string(description = "Clear 1-sentence explanation of why the reconstruction is stronger."),
            "vocabUpgrades" to Schema.array(
                items = Schema.string(description = "Pipe-delimited format: 'UsedWord|CategoryLabel|Alt1,Alt2' e.g. 'Good|Native Alternatives|Exemplary,Profound'"),
                description = "2 to 3 high-band vocabulary upgrade pairs."
            ),
            "strategyTips" to Schema.array(
                items = Schema.string(description = "Pipe-delimited format: 'Short Tip Title|One actionable sentence drill'"),
                description = "Exactly 3 examiner strategy tips for the next session."
            )
        )
    )

    private val cueCardSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Official IELTS Part 2 cue card prompt starting with 'Describe ...'"),
            "subtitle" to Schema.string(description = "One-line summary of what to cover."),
            "topicTag" to Schema.string(description = "1-2 word category tag like Culture, Career, Environment, or Childhood."),
            "bullets" to Schema.array(
                items = Schema.string(),
                description = "Exactly 4 'You should say:' bullet points."
            )
        )
    )

    private val aiBackend by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    private val turnModel by lazy {
        aiBackend.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = coachTurnSchema
                temperature = 0.7f
            }
        )
    }

    private val evaluationModel by lazy {
        aiBackend.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = evaluationSchema
                temperature = 0.4f
            }
        )
    }

    private val cueCardModel by lazy {
        aiBackend.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = cueCardSchema
                temperature = 0.85f
            }
        )
    }

    private fun parseJsonObject(raw: String): JSONObject {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) {
            return JSONObject(trimmed)
        }
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return JSONObject(trimmed.substring(start, end + 1))
        }
        throw IllegalStateException("Malformed JSON returned by AI service.")
    }

    private fun JSONObject.optNonBlank(key: String, fallback: String): String {
        if (!has(key) || isNull(key)) return fallback
        return optString(key, "").trim().ifBlank { fallback }
    }

    private fun safeHalfBand(json: JSONObject, key: String, fallback: Double = 6.5): Double {
        val raw = if (json.has(key) && !json.isNull(key)) json.optDouble(key, fallback) else fallback
        if (raw.isNaN() || raw.isInfinite()) return fallback
        return ((raw * 2.0).roundToInt() / 2.0).coerceIn(4.0, 9.0)
    }

    suspend fun generateCoachReply(
        mode: PracticeMode,
        topic: String,
        strictness: CorrectionStrictness,
        accent: AccentFocus,
        history: List<ChatMessage>,
        userMessage: String
    ): Result<CoachTurnResponse> {
        return try {
            val transcriptBlock = history.takeLast(8).joinToString("\n") { msg ->
                val speaker = if (msg.isFromAi) "Emma (Coach)" else "Learner"
                "$speaker: ${msg.text}"
            }
            val prompt = """
                You are Emma, a warm, encouraging AI English speaking coach inside SpeakMate AI.
                Practice Mode: ${mode.displayName}
                Topic: $topic
                Target Accent: ${accent.displayName} English
                Correction Strictness: ${strictness.title} (${strictness.subtitle})

                Recent conversation:
                $transcriptBlock
                Learner: $userMessage

                Respond naturally as Emma in 2-3 concise sentences, gently acknowledging what the learner said and asking one engaging follow-up question tailored to the mode ($mode) and topic ($topic).
                Also provide realistic speech/phrasing telemetry and one actionable sentence-framing suggestion for the learner's next turn.
            """.trimIndent()

            val response = withTimeout(60_000L) {
                turnModel.generateContent(prompt)
            }
            val rawJson = response.text
                ?: return Result.failure(IllegalStateException("Gemini returned an empty response."))

            val json = parseJsonObject(rawJson)
            Result.success(
                CoachTurnResponse(
                    reply = json.optNonBlank(
                        "reply",
                        "That's really interesting! Could you tell me a bit more about what made that stand out to you?"
                    ),
                    pronunciationPercent = json.optInt("pronunciationPercent", 88).coerceIn(60, 99),
                    intonationNote = json.optNonBlank("intonationNote", "Smooth").take(24),
                    suggestionTitle = json.optNonBlank("suggestionTitle", "Expand your response").take(60),
                    suggestionPhrase = json.optNonBlank(
                        "suggestionPhrase",
                        "\"What I found particularly memorable was...\""
                    ).take(140)
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Coach turn timed out", e)
            Result.failure(Exception("AI Coach timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Coach turn failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to connect to AI Coach."))
        }
    }

    suspend fun evaluateSpeakingSession(
        userId: String,
        mode: PracticeMode,
        topic: String,
        title: String,
        transcript: String,
        durationSeconds: Long,
        strictness: CorrectionStrictness
    ): Result<PracticeSession> {
        return try {
            val safeTranscript = transcript.trim().ifBlank {
                "The learner practiced briefly on the topic: $topic."
            }
            val prompt = """
                You are an official certified IELTS Speaking Examiner. Evaluate the learner's English speaking transcript strictly against IELTS Public Band Descriptors.
                Mode: ${mode.displayName}
                Topic / Cue Card: $title ($topic)
                Duration Spoken: ${durationSeconds} seconds
                Evaluation Strictness: ${strictness.title}

                Learner Transcript:
                "$safeTranscript"

                Produce accurate IELTS Band scores (0.5 increments between 4.5 and 9.0), realistic feedback notes, one before-and-after Grammar Upgrade referencing the learner's actual transcript, 2-3 Vocabulary Booster upgrades in 'UsedWord|Label|Alt1,Alt2' pipe format, and 3 Examiner Strategy Tips in 'Title|Actionable drill' pipe format.
            """.trimIndent()

            val response = withTimeout(60_000L) {
                evaluationModel.generateContent(prompt)
            }
            val rawJson = response.text
                ?: return Result.failure(IllegalStateException("Gemini returned an empty evaluation."))

            val json = parseJsonObject(rawJson)

            val vocabArray = json.optJSONArray("vocabUpgrades")
            val vocabList = buildList {
                if (vocabArray != null) {
                    for (i in 0 until vocabArray.length().coerceAtMost(6)) {
                        val item = vocabArray.optString(i).trim()
                        if (item.isNotEmpty()) add(item.take(240))
                    }
                }
            }

            val tipsArray = json.optJSONArray("strategyTips")
            val tipsList = buildList {
                if (tipsArray != null) {
                    for (i in 0 until tipsArray.length().coerceAtMost(5)) {
                        val item = tipsArray.optString(i).trim()
                        if (item.isNotEmpty()) add(item.take(320))
                    }
                }
            }

            val session = PracticeSession(
                userId = userId,
                title = title.take(120),
                mode = mode.name,
                topic = topic.take(80),
                durationSeconds = durationSeconds.coerceIn(5L, 7200L),
                transcript = safeTranscript.take(15000),
                overallBand = safeHalfBand(json, "overallBand", 6.5),
                cefrLabel = json.optNonBlank("cefrLabel", "B2 Upper-Intermediate").take(60),
                fluencyBand = safeHalfBand(json, "fluencyBand", 6.5),
                fluencyNote = json.optNonBlank("fluencyNote", "Steady pacing with natural transitions.").take(300),
                lexicalBand = safeHalfBand(json, "lexicalBand", 7.0),
                lexicalNote = json.optNonBlank("lexicalNote", "Good topic vocabulary and natural phrasing.").take(300),
                grammarBand = safeHalfBand(json, "grammarBand", 6.5),
                grammarNote = json.optNonBlank("grammarNote", "Clear sentence structures with minor tense slips.").take(300),
                pronunciationBand = safeHalfBand(json, "pronunciationBand", 6.5),
                pronunciationNote = json.optNonBlank("pronunciationNote", "Clear articulation and understandable stress patterns.").take(300),
                grammarOriginal = json.optString("grammarOriginal", "").trim().take(500),
                grammarCorrected = json.optString("grammarCorrected", "").trim().take(500),
                grammarExplanation = json.optString("grammarExplanation", "").trim().take(600),
                vocabUpgrades = vocabList,
                strategyTips = tipsList
            )
            Result.success(session)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Evaluation timed out", e)
            Result.failure(Exception("AI Evaluation timed out after 60 seconds. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Evaluation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to analyze speaking session."))
        }
    }

    suspend fun generateFreshCueCard(): Result<CueCardPrompt> {
        return try {
            val prompt = "Generate one authentic, engaging IELTS Speaking Part 2 Candidate Task Card with a title starting with 'Describe ...', a concise subtitle, a short 1-2 word topicTag, and exactly 4 'You should say:' bullet points."
            val response = withTimeout(45_000L) {
                cueCardModel.generateContent(prompt)
            }
            val rawJson = response.text
                ?: return Result.failure(IllegalStateException("Empty cue card response."))
            val json = parseJsonObject(rawJson)
            val bulletsArray = json.optJSONArray("bullets")
            val bullets = buildList {
                if (bulletsArray != null) {
                    for (i in 0 until bulletsArray.length().coerceAtMost(4)) {
                        val b = bulletsArray.optString(i).trim()
                        if (b.isNotEmpty()) add(b)
                    }
                }
            }
            Result.success(
                CueCardPrompt(
                    id = "ai_${System.currentTimeMillis()}",
                    title = json.optNonBlank("title", "Describe a skill you recently learned."),
                    subtitle = json.optNonBlank("subtitle", "Share how you learned it and why it matters to you."),
                    bullets = if (bullets.size >= 3) bullets else CuratedContent.cueCards.first().bullets,
                    topicTag = json.optNonBlank("topicTag", "Personal Growth")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Cue card generation timed out", e)
            Result.failure(Exception("Cue card generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cue card generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to generate cue card."))
        }
    }
}
