package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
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
import kotlin.math.max

class QuizRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("কুইজ খেলতে প্রথমে Google দিয়ে সাইন-ইন করুন।")

    private fun sanitizeName(raw: String): String =
        raw.trim().take(60).ifEmpty { "কুইজ খেলোয়াড়" }

    // --- Real-time Observers ---

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeLeaderboard(monthKey: String): Flow<List<MonthlyScore>> = flow {
        val uid = requireUserId()
        val path = "months/$monthKey/scores"
        emitAll(
            db.collection("months").document(monthKey).collection("scores")
                .whereGreaterThanOrEqualTo("score", 0L)
                .orderBy("score", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MonthlyScore::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMyMonthlyScore(userId: String, monthKey: String): Flow<MonthlyScore?> = flow {
        val path = "months/$monthKey/scores/$userId"
        emitAll(
            db.collection("months").document(monthKey).collection("scores").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(MonthlyScore::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeReferrals(userId: String): Flow<List<ReferralRecord>> = flow {
        val path = "referrals"
        emitAll(
            db.collection("referrals")
                .whereEqualTo("referrerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ReferralRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeRewards(userId: String): Flow<List<RewardClaim>> = flow {
        val path = "users/$userId/rewards"
        emitAll(
            db.collection("users").document(userId).collection("rewards")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RewardClaim::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.monthKey }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeRecentHistory(userId: String): Flow<List<QuizHistoryEntry>> = flow {
        val path = "users/$userId/quiz_history"
        emitAll(
            db.collection("users").document(userId).collection("quiz_history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(QuizHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun logStreamError(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, op, path)
        }
    }

    // --- One-shot Queries & Mutations ---

    suspend fun fetchParticipantCount(monthKey: String): Result<Long> {
        val path = "months/$monthKey/scores"
        return try {
            requireUserId()
            val agg = db.collection("months").document(monthKey).collection("scores")
                .whereGreaterThanOrEqualTo("score", 0L)
                .count()
                .get(AggregateSource.SERVER)
                .await()
            Result.success(agg.count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun ensureUserInitialized(
        userId: String,
        fallbackDisplayName: String
    ): Result<Unit> {
        val monthKey = DateUtils.currentMonthKey()
        val profileRef = db.collection("users").document(userId)
        val scoreRef = db.collection("months").document(monthKey).collection("scores").document(userId)
        val safeName = sanitizeName(fallbackDisplayName)
        val referralCode = DateUtils.generateReferralCode(userId)
        val codeRef = db.collection("referral_codes").document(referralCode)

        return try {
            val uid = requireUserId()
            check(uid == userId) { "সেশন পরিবর্তিত হয়েছে।" }

            val profileSnap = profileRef.get().await()
            val activeCode: String
            val activeName: String

            if (!profileSnap.exists()) {
                activeCode = referralCode
                activeName = safeName
                profileRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to activeName,
                        "referralCode" to activeCode,
                        "totalCorrect" to 0L,
                        "totalWrong" to 0L,
                        "totalAnswered" to 0L,
                        "streakDays" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                activeCode = profileSnap.getString("referralCode")?.ifBlank { referralCode } ?: referralCode
                activeName = sanitizeName(profileSnap.getString("displayName") ?: safeName)
            }

            // Ensure shareable referral code mapping exists
            val codeSnap = try {
                codeRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (codeSnap == null || !codeSnap.exists()) {
                if (activeCode == referralCode) {
                    try {
                        codeRef.set(
                            mapOf(
                                "ownerId" to uid,
                                "code" to activeCode,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.CREATE, codeRef.path)
                    }
                }
            }

            // Ensure current month leaderboard doc exists (monthly reset bucket!)
            val scoreSnap = scoreRef.get().await()
            if (!scoreSnap.exists()) {
                scoreRef.set(
                    mapOf(
                        "monthKey" to monthKey,
                        "userId" to uid,
                        "displayName" to activeName,
                        "score" to 0L,
                        "correctCount" to 0L,
                        "wrongCount" to 0L,
                        "answeredCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profileRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(userId: String, newName: String): Result<Unit> {
        val monthKey = DateUtils.currentMonthKey()
        val safeName = sanitizeName(newName)
        if (safeName.isBlank()) return Result.failure(IllegalArgumentException("সঠিক নাম লিখুন।"))
        val profileRef = db.collection("users").document(userId)
        val scoreRef = db.collection("months").document(monthKey).collection("scores").document(userId)
        return try {
            val uid = requireUserId()
            check(uid == userId)
            profileRef.update(
                mapOf(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val scoreSnap = scoreRef.get().await()
            if (scoreSnap.exists()) {
                scoreRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, profileRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitQuizAnswer(
        userId: String,
        question: QuizQuestion,
        selectedOption: Int,
        fallbackDisplayName: String
    ): Result<Boolean> {
        val monthKey = DateUtils.currentMonthKey()
        val today = DateUtils.currentDateKey()
        val yesterday = DateUtils.previousDateKey()
        val isCorrect = selectedOption == question.correctIndex
        val delta = if (isCorrect) 2L else -1L
        val profileRef = db.collection("users").document(userId)
        val scoreRef = db.collection("months").document(monthKey).collection("scores").document(userId)
        val historyRef = db.collection("users").document(userId).collection("quiz_history").document()

        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(selectedOption in 0..3) { "অবৈধ উত্তর।" }

            val profileSnap = profileRef.get().await()
            val scoreSnap = scoreRef.get().await()

            val currentName = sanitizeName(profileSnap.getString("displayName") ?: fallbackDisplayName)
            val prevLastDate = profileSnap.getString("lastPlayedDate") ?: ""
            val prevStreak = profileSnap.getLong("streakDays") ?: 0L
            val nextStreak = when (prevLastDate) {
                today -> max(1L, prevStreak)
                yesterday -> prevStreak + 1L
                else -> 1L
            }

            if (profileSnap.exists()) {
                val totalCorrect = (profileSnap.getLong("totalCorrect") ?: 0L) + if (isCorrect) 1L else 0L
                val totalWrong = (profileSnap.getLong("totalWrong") ?: 0L) + if (isCorrect) 0L else 1L
                val totalAnswered = (profileSnap.getLong("totalAnswered") ?: 0L) + 1L
                profileRef.update(
                    mapOf(
                        "totalCorrect" to totalCorrect,
                        "totalWrong" to totalWrong,
                        "totalAnswered" to totalAnswered,
                        "streakDays" to nextStreak,
                        "lastPlayedDate" to today,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (scoreSnap.exists()) {
                val prevScore = scoreSnap.getLong("score") ?: 0L
                val newScore = max(0L, prevScore + delta)
                val newCorrect = (scoreSnap.getLong("correctCount") ?: 0L) + if (isCorrect) 1L else 0L
                val newWrong = (scoreSnap.getLong("wrongCount") ?: 0L) + if (isCorrect) 0L else 1L
                val newAnswered = (scoreSnap.getLong("answeredCount") ?: 0L) + 1L
                scoreRef.update(
                    mapOf(
                        "displayName" to currentName,
                        "score" to newScore,
                        "correctCount" to newCorrect,
                        "wrongCount" to newWrong,
                        "answeredCount" to newAnswered,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val initialScore = max(0L, delta)
                scoreRef.set(
                    mapOf(
                        "monthKey" to monthKey,
                        "userId" to uid,
                        "displayName" to currentName,
                        "score" to initialScore,
                        "correctCount" to if (isCorrect) 1L else 0L,
                        "wrongCount" to if (isCorrect) 0L else 1L,
                        "answeredCount" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            historyRef.set(
                mapOf(
                    "userId" to uid,
                    "questionId" to question.id.take(64),
                    "category" to question.category.take(40),
                    "selectedOption" to selectedOption.toLong(),
                    "correct" to isCorrect,
                    "pointsDelta" to delta,
                    "dateKey" to today,
                    "monthKey" to monthKey,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(isCorrect)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, scoreRef.path)
            Result.failure(e)
        }
    }

    suspend fun redeemReferralCode(userId: String, rawCode: String): Result<Unit> {
        val code = rawCode.trim().uppercase()
        if (!Regex("^[A-Z0-9]{6,16}$").matches(code)) {
            return Result.failure(IllegalArgumentException("সঠিক রেফারেল কোড লিখুন (৬-১৬ অক্ষর/সংখ্যা)।"))
        }
        val referralDocRef = db.collection("referrals").document(userId)
        val codeDocRef = db.collection("referral_codes").document(code)
        val profileRef = db.collection("users").document(userId)

        return try {
            val uid = requireUserId()
            check(uid == userId)

            val existingRef = referralDocRef.get().await()
            if (existingRef.exists()) {
                return Result.failure(IllegalStateException("আপনি ইতিমধ্যেই একটি রেফারেল কোড ব্যবহার করেছেন।"))
            }

            val codeSnap = codeDocRef.get().await()
            if (!codeSnap.exists()) {
                return Result.failure(IllegalArgumentException("এই রেফারেল কোডটি পাওয়া যায়নি।"))
            }
            val ownerId = codeSnap.getString("ownerId")
                ?: return Result.failure(IllegalStateException("রেফারেল কোডটি অবৈধ।"))
            if (ownerId == uid) {
                return Result.failure(IllegalArgumentException("নিজের রেফারেল কোড নিজে ব্যবহার করা যাবে না।"))
            }

            referralDocRef.set(
                mapOf(
                    "referrerId" to ownerId,
                    "referredUserId" to uid,
                    "code" to code,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            profileRef.update(
                mapOf(
                    "referredByCode" to code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, referralDocRef.path)
            Result.failure(e)
        }
    }

    suspend fun claimMonthlyReward(
        userId: String,
        monthKey: String,
        prizeType: PrizeType,
        rank: Long,
        referralCount: Long,
        participantCount: Long
    ): Result<RewardClaim> {
        val rewardRef = db.collection("users").document(userId).collection("rewards").document(monthKey)
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(rank in 1L..3L) { "শুধুমাত্র টপ ১, ২ বা ৩ স্থানধারীরা পুরস্কার পাবেন।" }
            require(referralCount >= 5L) { "পুরস্কার নিতে অন্তত ৫ জনকে রেফার করতে হবে।" }
            require(participantCount >= 100L) { "কমপক্ষে ১০০ জন অংশগ্রহণকারী থাকতে হবে।" }

            val claimCode = DateUtils.generateClaimCode(monthKey, uid)
            rewardRef.set(
                mapOf(
                    "userId" to uid,
                    "monthKey" to monthKey,
                    "prizeType" to prizeType.name,
                    "prizeLabel" to prizeType.bnLabel,
                    "claimCode" to claimCode,
                    "rank" to rank,
                    "referralCount" to referralCount,
                    "participantCount" to participantCount,
                    "scratched" to false,
                    "status" to "PENDING_VERIFICATION",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                RewardClaim(
                    id = monthKey,
                    userId = uid,
                    monthKey = monthKey,
                    prizeType = prizeType.name,
                    prizeLabel = prizeType.bnLabel,
                    claimCode = claimCode,
                    rank = rank,
                    referralCount = referralCount,
                    participantCount = participantCount,
                    scratched = false,
                    status = "PENDING_VERIFICATION"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, rewardRef.path)
            Result.failure(e)
        }
    }

    suspend fun markRewardScratched(userId: String, monthKey: String): Result<Unit> {
        val rewardRef = db.collection("users").document(userId).collection("rewards").document(monthKey)
        return try {
            val uid = requireUserId()
            check(uid == userId)
            rewardRef.update(
                mapOf(
                    "scratched" to true,
                    "status" to "SCRATCHED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, rewardRef.path)
            Result.failure(e)
        }
    }
}
