package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class SpeakMateRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeSessions(userId: String): Flow<List<PracticeSession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$userId/sessions"
        emitAll(
            db.collection("users").document(userId).collection("sessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PracticeSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        email: String,
        photoUrl: String?
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile initialization." }
            val docRef = db.collection("users").document(userId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().take(60).ifBlank { "Priya Sharma" }
                val safeEmail = email.trim().take(120)
                val initialProfile = UserProfile(
                    userId = uid,
                    displayName = safeName,
                    email = safeEmail,
                    photoUrl = photoUrl?.take(500)
                )
                docRef.set(initialProfile.toCreateMap()).await()

                // Seed two starter benchmark sessions so the learner sees example results immediately
                seedStarterSessions(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun seedStarterSessions(uid: String) {
        val sessionsRef = db.collection("users").document(uid).collection("sessions")
        val starter1 = PracticeSession(
            userId = uid,
            title = "Coffee Shop Roleplay",
            mode = PracticeMode.CONVERSATION.name,
            topic = "Daily Life",
            durationSeconds = 480L,
            transcript = "Good morning! Could I please get a medium oat milk latte with less ice? I'm meeting a colleague before my afternoon lecture, so I'd love to grab a table near the window if possible.",
            overallBand = 7.0,
            cefrLabel = "B2+ Upper-Intermediate",
            fluencyBand = 7.5,
            fluencyNote = "Natural conversational flow and polite hedging phrases (Fluency 88%).",
            lexicalBand = 7.0,
            lexicalNote = "Appropriate everyday collocations for ordering and social context.",
            grammarBand = 6.5,
            grammarNote = "Clean polite modals; try varying complex clauses in follow-ups.",
            pronunciationBand = 7.0,
            pronunciationNote = "Warm rising intonation on requests and clear consonant endings.",
            grammarOriginal = "I want to take a coffee and sit next the window.",
            grammarCorrected = "Could I grab a latte and take a seat by the window?",
            grammarExplanation = "Using polite modal 'Could I' and preposition 'by the window' sounds much more natural in casual conversation.",
            vocabUpgrades = listOf(
                "Want|Polite Request|Could I get,I'd love to have",
                "Next to|Natural Collocation|By the window"
            ),
            strategyTips = listOf(
                "Use Softeners|Lead requests with 'Could I possibly' or 'Would you mind'.",
                "Extend Follow-Ups|Add a quick detail about your day to sustain two-way dialogue.",
                "Vary Connectors|Bridge ideas using 'actually', 'by the way', and 'speaking of which'."
            )
        )
        val starter2 = PracticeSession(
            userId = uid,
            title = "IELTS Part 1 Intro",
            mode = PracticeMode.IELTS_PART_1.name,
            topic = "Education",
            durationSeconds = 300L,
            transcript = "My high school biology teacher, Dr. Aris, was someone who profoundly shaped my passion for science. She was a teacher who made everyone genuinely enthusiastic about research.",
            overallBand = 6.5,
            cefrLabel = "B2 Upper-Intermediate",
            fluencyBand = 6.5,
            fluencyNote = "Good pacing, steady flow with minor pauses.",
            lexicalBand = 7.0,
            lexicalNote = "Natural phrases, appropriate idiomatic collocations.",
            grammarBand = 6.0,
            grammarNote = "Minor tense consistency lapses in past narration.",
            pronunciationBand = 6.5,
            pronunciationNote = "Clear pitch intonation, mild vowel reductions.",
            grammarOriginal = "She was teacher which make everyone excited.",
            grammarCorrected = "She was a teacher who made everyone genuinely enthusiastic.",
            grammarExplanation = "Use relative pronoun 'who' for human subjects and maintain past tense consistency ('made') in narrative speech.",
            vocabUpgrades = listOf(
                "Good|Native Alternatives|Exemplary,Profound",
                "Helped me|High-Band Idiom|Steered my aspirations"
            ),
            strategyTips = listOf(
                "Maintain Past Tense Consistency|Anchor narrative descriptions in the simple past or continuous without shifting into the habitual present.",
                "Embed Discourse Signposts|Inject sophisticated cohesive devices such as 'Consequently', 'In retrospect', and 'Equally pivotal'.",
                "Extend Sustained Cadence|Practice speaking uninterrupted for the complete 120-second target to maximize fluency scoring."
            )
        )
        sessionsRef.document("starter_ielts_part1").set(starter2.toCreateMap()).await()
        sessionsRef.document("starter_coffee_shop").set(starter1.toCreateMap()).await()
    }

    suspend fun updatePreferences(
        userId: String,
        updates: Map<String, Any?>
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user preference update." }
            val allowedKeys = setOf(
                "displayName", "photoUrl", "targetAccent", "dailyGoalMinutes",
                "correctionStrictness", "primaryPurpose", "dailyReminderEnabled",
                "streakFreezeEnabled", "vocabWordAlertEnabled", "themeMode",
                "audioQuality", "targetBand"
            )
            val filtered = mutableMapOf<String, Any>()
            updates.forEach { (key, value) ->
                if (key in allowedKeys && value != null) {
                    filtered[key] = value
                }
            }
            if (filtered.isEmpty()) return Result.success(Unit)
            val docRef = db.collection("users").document(userId)
            if (!docRef.get().await().exists()) {
                val user = auth.currentUser
                ensureUserProfile(
                    userId = uid,
                    displayName = user?.displayName ?: "Learner",
                    email = user?.email ?: "",
                    photoUrl = user?.photoUrl?.toString()
                )
            }
            filtered["updatedAt"] = FieldValue.serverTimestamp()
            docRef.update(filtered).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSessionAndUpdateStats(
        userId: String,
        currentProfile: UserProfile,
        session: PracticeSession
    ): Result<PracticeSession> {
        var docPath = "users/$userId/sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user session write." }

            val sessionDoc = db.collection("users").document(uid).collection("sessions").document()
            docPath = sessionDoc.path
            val preparedSession = session.copy(userId = uid)
            sessionDoc.set(preparedSession.toCreateMap()).await()

            // Action 2: Update user aggregate analytics
            val addedMinutes = ((session.durationSeconds + 30L) / 60L).coerceAtLeast(1L)
            val newTodayMinutes = (currentProfile.todayMinutes + addedMinutes).coerceAtMost(600L)
            val newTotalMinutes = (currentProfile.totalPracticeMinutes + addedMinutes).coerceAtMost(100000L)
            val newSessionsCount = (currentProfile.sessionsCompleted + 1L).coerceAtMost(100000L)
            val newVocabCount = (currentProfile.vocabMastered + session.vocabUpgrades.size.toLong()).coerceAtMost(50000L)

            val updatedWeekly = if (currentProfile.weeklyMinutes.size == 7) {
                currentProfile.weeklyMinutes.toMutableList().apply {
                    this[6] = (this[6] + addedMinutes).coerceAtMost(600L)
                }
            } else {
                listOf(18L, 25L, 22L, 15L, 30L, 24L, newTodayMinutes)
            }

            val updatedBandHistory = (currentProfile.bandHistory + session.overallBand).takeLast(6)
            val hitGoalNow = currentProfile.todayMinutes < currentProfile.dailyGoalMinutes &&
                newTodayMinutes >= currentProfile.dailyGoalMinutes
            val newStreak = if (hitGoalNow) {
                (currentProfile.streakDays + 1L).coerceAtMost(3650L)
            } else {
                currentProfile.streakDays.coerceAtLeast(1L)
            }
            val newBestStreak = maxOf(currentProfile.bestStreakDays, newStreak)

            val newCefr = when {
                session.overallBand >= 8.5 -> "C2"
                session.overallBand >= 7.0 -> "C1"
                session.overallBand >= 5.5 -> "B2"
                session.overallBand >= 4.0 -> "B1"
                else -> "A2"
            }

            fun bandToPercent(band: Double): Long = ((band / 9.0) * 100.0).roundToInt().toLong().coerceIn(0L, 100L)
            val newPronun = ((currentProfile.pronunciationScore + bandToPercent(session.pronunciationBand)) / 2L).coerceIn(0L, 100L)
            val newGrammar = ((currentProfile.grammarScore + bandToPercent(session.grammarBand)) / 2L).coerceIn(0L, 100L)
            val newVocab = ((currentProfile.vocabularyScore + bandToPercent(session.lexicalBand)) / 2L).coerceIn(0L, 100L)
            val newFluency = ((currentProfile.fluencyScore + bandToPercent(session.fluencyBand)) / 2L).coerceIn(0L, 100L)

            val statsUpdate = mapOf<String, Any>(
                "currentBand" to session.overallBand.coerceIn(0.0, 9.0),
                "cefrLevel" to newCefr,
                "todayMinutes" to newTodayMinutes,
                "streakDays" to newStreak,
                "bestStreakDays" to newBestStreak,
                "totalPracticeMinutes" to newTotalMinutes,
                "sessionsCompleted" to newSessionsCount,
                "vocabMastered" to newVocabCount,
                "weeklyMinutes" to updatedWeekly,
                "bandHistory" to updatedBandHistory,
                "pronunciationScore" to newPronun,
                "grammarScore" to newGrammar,
                "vocabularyScore" to newVocab,
                "fluencyScore" to newFluency,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docPath = "users/$uid"
            val userDocRef = db.collection("users").document(uid)
            if (!userDocRef.get().await().exists()) {
                val user = auth.currentUser
                ensureUserProfile(
                    userId = uid,
                    displayName = user?.displayName ?: "Learner",
                    email = user?.email ?: "",
                    photoUrl = user?.photoUrl?.toString()
                )
            }
            userDocRef.update(statsUpdate).await()

            Result.success(preparedSession.copy(id = sessionDoc.id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(userId: String, sessionId: String): Result<Unit> {
        val docPath = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user delete." }
            require(sessionId.isNotBlank()) { "Session ID must not be blank." }
            db.collection("users").document(uid).collection("sessions").document(sessionId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
