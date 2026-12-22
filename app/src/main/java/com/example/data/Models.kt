package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PrizeType(val bnLabel: String, val shortLabel: String, val detailBn: String) {
    RECHARGE(
        bnLabel = "মোবাইল রিচার্জ কার্ড",
        shortLabel = "রিচার্জ কার্ড",
        detailBn = "বাংলাদেশের যেকোনো অপারেটরে রিচার্জ সুবিধা"
    ),
    MINUTES(
        bnLabel = "মিনিট কার্ড",
        shortLabel = "মিনিট কার্ড",
        detailBn = "টকটাইম মিনিট বান্ডেল পুরস্কার"
    ),
    DATA(
        bnLabel = "ডাটা কার্ড",
        shortLabel = "ডাটা কার্ড",
        detailBn = "ইন্টারনেট ডাটা প্যাক পুরস্কার"
    );

    companion object {
        fun fromRaw(raw: String): PrizeType =
            entries.firstOrNull { it.name == raw } ?: RECHARGE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val referralCode: String = "",
    val referredByCode: String = "",
    val totalCorrect: Long = 0L,
    val totalWrong: Long = 0L,
    val totalAnswered: Long = 0L,
    val streakDays: Long = 0L,
    val lastPlayedDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthlyScore(
    @DocumentId val id: String = "",
    val monthKey: String = "",
    val userId: String = "",
    val displayName: String = "",
    val score: Long = 0L,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val answeredCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RewardClaim(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "",
    val prizeType: String = PrizeType.RECHARGE.name,
    val prizeLabel: String = PrizeType.RECHARGE.bnLabel,
    val claimCode: String = "",
    val rank: Long = 1L,
    val referralCount: Long = 0L,
    val participantCount: Long = 0L,
    val scratched: Boolean = false,
    val status: String = "PENDING_VERIFICATION",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val questionId: String = "",
    val category: String = "",
    val selectedOption: Long = 0L,
    val correct: Boolean = false,
    val pointsDelta: Long = 0L,
    val dateKey: String = "",
    val monthKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val id: String = "",
    val referrerId: String = "",
    val referredUserId: String = "",
    val code: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class QuizQuestion(
    val id: String,
    val category: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val fact: String
)

data class DemoSpinResult(
    val prizeType: PrizeType,
    val label: String,
    val previewCode: String
)
