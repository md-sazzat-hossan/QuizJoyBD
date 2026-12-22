package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ads.AdConfig
import com.example.ads.QuizAdController
import com.example.data.BengaliQuizBank
import com.example.data.DateUtils
import com.example.data.DemoSpinResult
import com.example.data.MonthlyScore
import com.example.data.PrizeType
import com.example.data.QuizHistoryEntry
import com.example.data.QuizQuestion
import com.example.data.QuizRepository
import com.example.data.ReferralRecord
import com.example.data.RewardClaim
import com.example.data.UiState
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

data class QuizSessionState(
    val selectedCategory: String = "সবগুলো",
    val questionPool: List<QuizQuestion> = BengaliQuizBank.questions.shuffled(),
    val currentIndex: Int = 0,
    val selectedOption: Int? = null,
    val answeredCorrectly: Boolean? = null,
    val isSubmittingAnswer: Boolean = false,
    val answeredInAdCycle: Int = 0,
    val showAdInterstitial: Boolean = false,
    val sessionAnswered: Int = 0,
    val sessionCorrect: Int = 0,
    val exactParticipantCount: Long = 0L,
    val feedbackMessage: String? = null,
    val isClaimingReward: Boolean = false,
    val isRedeemingReferral: Boolean = false,
    val demoSpinResult: DemoSpinResult? = null,
    val demoScratched: Boolean = false
) {
    val currentQuestion: QuizQuestion
        get() = questionPool[currentIndex % questionPool.size]
}

class QuizViewModel(
    private val repository: QuizRepository,
    val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val adController = QuizAdController()
    val monthKey: String = DateUtils.currentMonthKey()

    private val _session = MutableStateFlow(QuizSessionState())
    val session: StateFlow<QuizSessionState> = _session.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error -> emitStreamError(error, "প্রোফাইল লোড করা যায়নি।") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val leaderboardState: StateFlow<UiState<List<MonthlyScore>>> =
        repository.observeLeaderboard(monthKey)
            .map<List<MonthlyScore>, UiState<List<MonthlyScore>>> { UiState.Success(it) }
            .catch { error -> emitStreamError(error, "লিডারবোর্ড লোড করা যায়নি।") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myMonthlyScoreState: StateFlow<UiState<MonthlyScore?>> =
        repository.observeMyMonthlyScore(currentUserId, monthKey)
            .map<MonthlyScore?, UiState<MonthlyScore?>> { UiState.Success(it) }
            .catch { error -> emitStreamError(error, "স্কোর লোড করা যায়নি।") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val referralsState: StateFlow<UiState<List<ReferralRecord>>> =
        repository.observeReferrals(currentUserId)
            .map<List<ReferralRecord>, UiState<List<ReferralRecord>>> { UiState.Success(it) }
            .catch { error -> emitStreamError(error, "রেফারেল তথ্য লোড করা যায়নি।") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val rewardsState: StateFlow<UiState<List<RewardClaim>>> =
        repository.observeRewards(currentUserId)
            .map<List<RewardClaim>, UiState<List<RewardClaim>>> { UiState.Success(it) }
            .catch { error -> emitStreamError(error, "পুরস্কারের তথ্য লোড করা যায়নি।") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val historyState: StateFlow<UiState<List<QuizHistoryEntry>>> =
        repository.observeRecentHistory(currentUserId)
            .map<List<QuizHistoryEntry>, UiState<List<QuizHistoryEntry>>> { UiState.Success(it) }
            .catch { error -> emitStreamError(error, "কুইজ ইতিহাস লোড করা যায়নি।") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized(currentUserId, initialDisplayName)
                .onFailure { err ->
                    Log.w(TAG, "Init profile warning: ${err.message}")
                    _session.update { it.copy(feedbackMessage = err.message ?: "ডাটা সিঙ্ক করতে সমস্যা হয়েছে।") }
                }
            refreshParticipantCount()
        }
    }

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<UiState<T>>.emitStreamError(
        error: Throwable,
        fallback: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream error: ${rootError.message}", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: fallback))
    }

    fun refreshParticipantCount() {
        viewModelScope.launch {
            repository.fetchParticipantCount(monthKey)
                .onSuccess { count ->
                    _session.update { it.copy(exactParticipantCount = count) }
                }
        }
    }

    fun selectCategory(category: String) {
        val pool = BengaliQuizBank.questionsForCategory(category).shuffled()
        _session.update {
            it.copy(
                selectedCategory = category,
                questionPool = pool.ifEmpty { BengaliQuizBank.questions.shuffled() },
                currentIndex = 0,
                selectedOption = null,
                answeredCorrectly = null
            )
        }
    }

    fun submitAnswer(optionIndex: Int) {
        val snapshot = _session.value
        if (snapshot.selectedOption != null || snapshot.isSubmittingAnswer) return
        val question = snapshot.currentQuestion
        val isCorrect = optionIndex == question.correctIndex

        _session.update {
            it.copy(
                selectedOption = optionIndex,
                answeredCorrectly = isCorrect,
                isSubmittingAnswer = true,
                sessionAnswered = it.sessionAnswered + 1,
                sessionCorrect = it.sessionCorrect + if (isCorrect) 1 else 0
            )
        }

        viewModelScope.launch {
            val result = repository.submitQuizAnswer(
                userId = currentUserId,
                question = question,
                selectedOption = optionIndex,
                fallbackDisplayName = initialDisplayName
            )
            result.onFailure { err ->
                _session.update {
                    it.copy(feedbackMessage = err.localizedMessage ?: "স্কোর সংরক্ষণ করা যায়নি।")
                }
            }
            _session.update { it.copy(isSubmittingAnswer = false) }
            refreshParticipantCount()
        }
    }

    fun moveToNextQuestion() {
        val current = _session.value
        val nextCount = current.answeredInAdCycle + 1
        val showAd = adController.shouldShowAd(nextCount)
        _session.update { state ->
            val nextIdx = state.currentIndex + 1
            val reshuffled = if (nextIdx >= state.questionPool.size) {
                state.questionPool.shuffled()
            } else {
                state.questionPool
            }
            state.copy(
                questionPool = reshuffled,
                currentIndex = if (nextIdx >= state.questionPool.size) 0 else nextIdx,
                selectedOption = null,
                answeredCorrectly = null,
                answeredInAdCycle = if (showAd) 0 else nextCount,
                showAdInterstitial = showAd
            )
        }
    }

    fun dismissAdInterstitial() {
        _session.update { it.copy(showAdInterstitial = false) }
    }

    fun redeemReferral(code: String) {
        if (_session.value.isRedeemingReferral) return
        _session.update { it.copy(isRedeemingReferral = true) }
        viewModelScope.launch {
            repository.redeemReferralCode(currentUserId, code)
                .onSuccess {
                    _session.update {
                        it.copy(
                            isRedeemingReferral = false,
                            feedbackMessage = "রেফারেল কোড সফলভাবে যুক্ত হয়েছে!"
                        )
                    }
                }
                .onFailure { err ->
                    _session.update {
                        it.copy(
                            isRedeemingReferral = false,
                            feedbackMessage = err.localizedMessage ?: "রেফারেল কোড যুক্ত করা যায়নি।"
                        )
                    }
                }
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            repository.updateDisplayName(currentUserId, name)
                .onSuccess {
                    _session.update { it.copy(feedbackMessage = "নাম সফলভাবে আপডেট হয়েছে।") }
                }
                .onFailure { err ->
                    _session.update { it.copy(feedbackMessage = err.localizedMessage ?: "নাম পরিবর্তন করা যায়নি।") }
                }
        }
    }

    fun claimMonthlyReward(
        prizeType: PrizeType,
        rank: Long,
        referralCount: Long,
        participantCount: Long
    ) {
        if (_session.value.isClaimingReward) return
        _session.update { it.copy(isClaimingReward = true) }
        viewModelScope.launch {
            repository.claimMonthlyReward(
                userId = currentUserId,
                monthKey = monthKey,
                prizeType = prizeType,
                rank = rank,
                referralCount = referralCount,
                participantCount = participantCount
            ).onSuccess {
                _session.update {
                    it.copy(
                        isClaimingReward = false,
                        feedbackMessage = "অভিনন্দন! আপনার স্ক্র্যাচ কার্ড তৈরি হয়েছে।"
                    )
                }
            }.onFailure { err ->
                _session.update {
                    it.copy(
                        isClaimingReward = false,
                        feedbackMessage = err.localizedMessage ?: "পুরস্কার দাবি করা যায়নি।"
                    )
                }
            }
        }
    }

    fun markRewardScratched(targetMonthKey: String) {
        viewModelScope.launch {
            repository.markRewardScratched(currentUserId, targetMonthKey)
                .onSuccess {
                    _session.update { it.copy(feedbackMessage = "স্ক্র্যাচ কার্ড আনলক হয়েছে! কোডটি কপি করুন।") }
                }
                .onFailure { err ->
                    _session.update { it.copy(feedbackMessage = err.localizedMessage ?: "আপডেট করা যায়নি।") }
                }
        }
    }

    fun setDemoSpinResult(prizeType: PrizeType) {
        _session.update {
            it.copy(
                demoSpinResult = DemoSpinResult(
                    prizeType = prizeType,
                    label = prizeType.bnLabel,
                    previewCode = "DEMO-${prizeType.name.take(3)}-2026"
                ),
                demoScratched = false
            )
        }
    }

    fun markDemoScratched() {
        _session.update { it.copy(demoScratched = true) }
    }

    fun clearDemoResult() {
        _session.update { it.copy(demoSpinResult = null, demoScratched = false) }
    }

    fun consumeFeedback() {
        _session.update { it.copy(feedbackMessage = null) }
    }

    fun quizzesLeftUntilAd(): Int {
        val left = AdConfig.QUIZZES_BEFORE_AD - _session.value.answeredInAdCycle
        return left.coerceIn(1, AdConfig.QUIZZES_BEFORE_AD)
    }

    private companion object {
        const val TAG = "QuizVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
