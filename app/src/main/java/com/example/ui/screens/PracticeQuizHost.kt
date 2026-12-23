package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ads.QuizAdController
import com.example.data.BengaliQuizBank
import com.example.data.DateUtils
import com.example.data.MonthlyScore
import com.example.ui.QuizSessionState
import com.example.ui.components.QuizInterstitialAdHost

/**
 * Local in-memory quiz experience that requires zero Firebase / network access.
 * All Firestore reads, writes, leaderboards, referrals, and reward claims remain
 * strictly gated behind Google Sign-In in the authenticated shell.
 */
@Composable
fun PracticeQuizHost(
    onExitToAuth: () -> Unit,
    isFirebaseMissing: Boolean = false
) {
    BackHandler { onExitToAuth() }

    val adController = remember { QuizAdController() }
    val monthKey = remember { DateUtils.currentMonthKey() }
    var session by remember { mutableStateOf(QuizSessionState()) }
    var practiceScore by remember { mutableLongStateOf(0L) }
    var correctCount by remember { mutableLongStateOf(0L) }
    var wrongCount by remember { mutableLongStateOf(0L) }
    var answeredCount by remember { mutableLongStateOf(0L) }

    val localMonthlyScore = remember(monthKey, practiceScore, correctCount, wrongCount, answeredCount) {
        MonthlyScore(
            monthKey = monthKey,
            userId = "practice_local",
            displayName = "প্র্যাকটিস খেলোয়াড়",
            score = practiceScore,
            correctCount = correctCount,
            wrongCount = wrongCount,
            answeredCount = answeredCount
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onExitToAuth,
                        modifier = Modifier.testTag("practice_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "ফিরে যান",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WifiOff,
                                contentDescription = "প্র্যাকটিস মোড",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "প্র্যাকটিস মোড (অফলাইন স্কোর)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = if (isFirebaseMissing) {
                                    "Firebase কনফিগার ছাড়াই খেলুন"
                                } else {
                                    "লাইভ র‍্যাঙ্ক ও পুরস্কারের জন্য সাইন-ইন করুন"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }

                    TextButton(
                        onClick = onExitToAuth,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("practice_sign_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Login,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isFirebaseMissing) "তথ্য" else "সাইন-ইন",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            QuizHomeScreen(
                session = session,
                profile = null,
                monthlyScore = localMonthlyScore,
                onSelectCategory = { category ->
                    val pool = BengaliQuizBank.questionsForCategory(category).shuffled()
                    session = session.copy(
                        selectedCategory = category,
                        questionPool = pool.ifEmpty { BengaliQuizBank.questions.shuffled() },
                        currentIndex = 0,
                        selectedOption = null,
                        answeredCorrectly = null
                    )
                },
                onSelectOption = { optionIndex ->
                    if (session.selectedOption != null) return@QuizHomeScreen
                    val question = session.currentQuestion
                    val isCorrect = optionIndex == question.correctIndex
                    if (isCorrect) {
                        practiceScore += 2L
                        correctCount += 1L
                    } else {
                        practiceScore = (practiceScore - 1L).coerceAtLeast(0L)
                        wrongCount += 1L
                    }
                    answeredCount += 1L

                    session = session.copy(
                        selectedOption = optionIndex,
                        answeredCorrectly = isCorrect,
                        sessionAnswered = session.sessionAnswered + 1,
                        sessionCorrect = session.sessionCorrect + if (isCorrect) 1 else 0
                    )
                },
                onNextQuestion = {
                    val newCycleCount = session.answeredInAdCycle + 1
                    val shouldShowAd = adController.shouldShowAd(newCycleCount)
                    val nextIdx = session.currentIndex + 1
                    val nextPool = if (nextIdx >= session.questionPool.size) {
                        BengaliQuizBank.questionsForCategory(session.selectedCategory).shuffled()
                    } else {
                        session.questionPool
                    }

                    session = session.copy(
                        questionPool = nextPool,
                        currentIndex = if (nextIdx >= session.questionPool.size) 0 else nextIdx,
                        selectedOption = null,
                        answeredCorrectly = null,
                        answeredInAdCycle = adController.nextCycleCount(newCycleCount),
                        showAdInterstitial = shouldShowAd
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (session.showAdInterstitial) {
        QuizInterstitialAdHost(
            onDismiss = { session = session.copy(showAdInterstitial = false) }
        )
    }
}
