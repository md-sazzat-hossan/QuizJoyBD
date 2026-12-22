package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.QuizRepository
import com.example.data.UiState
import com.example.ui.QuizViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.components.AdInterstitialDialog
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.ProfileReferralScreen
import com.example.ui.screens.QuizHomeScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.theme.QuizJoyTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    QUIZ("quiz", "কুইজ", Icons.Filled.Quiz, Icons.Outlined.Quiz),
    LEADERBOARD("leaderboard", "র‍্যাঙ্ক", Icons.Filled.Leaderboard, Icons.Outlined.Leaderboard),
    REWARDS("rewards", "পুরস্কার", Icons.Filled.CardGiftcard, Icons.Outlined.CardGiftcard),
    PROFILE("profile", "রেফারেল", Icons.Filled.Person, Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QuizJoyTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    val auth = remember { FirebaseAuth.getInstance() }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        val uid = user.uid
        val displayName = user.displayName ?: "কুইজ খেলোয়াড়"
        key(uid) {
            QuizMainShell(
                currentUserId = uid,
                initialDisplayName = displayName
            )
        }
    }
}

@Composable
private fun QuizMainShell(
    currentUserId: String,
    initialDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: QuizViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                QuizViewModel(
                    repository = QuizRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName
                )
            }
        }
    )

    val session by viewModel.session.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val myScoreState by viewModel.myMonthlyScoreState.collectAsStateWithLifecycle()
    val referralsState by viewModel.referralsState.collectAsStateWithLifecycle()
    val rewardsState by viewModel.rewardsState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val myMonthlyScore = (myScoreState as? UiState.Success)?.data
    val leaderboardList = (leaderboardState as? UiState.Success)?.data.orEmpty()
    val referralsList = (referralsState as? UiState.Success)?.data.orEmpty()
    val rewardsList = (rewardsState as? UiState.Success)?.data.orEmpty()
    val historyList = (historyState as? UiState.Success)?.data.orEmpty()

    val myRank = leaderboardList.indexOfFirst { it.userId == currentUserId }.takeIf { it >= 0 }?.plus(1)
    val participantCount = maxOf(session.exactParticipantCount, leaderboardList.size.toLong())

    var activeTab by remember { mutableStateOf(AppTab.QUIZ) }

    if (activeTab != AppTab.QUIZ) {
        BackHandler { activeTab = AppTab.QUIZ }
    }

    LaunchedEffect(session.feedbackMessage) {
        session.feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeFeedback()
        }
    }

    val showCopiedMessage: () -> Unit = {
        scope.launch {
            snackbarHostState.showSnackbar("কোড ক্লিপবোর্ডে কপি করা হয়েছে!")
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                when (activeTab) {
                    AppTab.QUIZ -> QuizHomeScreen(
                        session = session,
                        profile = profile,
                        monthlyScore = myMonthlyScore,
                        onSelectCategory = viewModel::selectCategory,
                        onSelectOption = viewModel::submitAnswer,
                        onNextQuestion = viewModel::moveToNextQuestion
                    )

                    AppTab.LEADERBOARD -> LeaderboardScreen(
                        currentUserId = currentUserId,
                        myMonthlyScore = myMonthlyScore,
                        leaderboardState = leaderboardState,
                        exactParticipantCount = participantCount,
                        onRefreshCount = viewModel::refreshParticipantCount
                    )

                    AppTab.REWARDS -> RewardsScreen(
                        monthKey = viewModel.monthKey,
                        myRank = myRank,
                        participantCount = participantCount,
                        referralCount = referralsList.size.toLong(),
                        rewards = rewardsList,
                        demoSpinResult = session.demoSpinResult,
                        demoScratched = session.demoScratched,
                        isClaiming = session.isClaimingReward,
                        onClaimRealReward = viewModel::claimMonthlyReward,
                        onMarkRealScratched = viewModel::markRewardScratched,
                        onDemoSpin = viewModel::setDemoSpinResult,
                        onMarkDemoScratched = viewModel::markDemoScratched,
                        onClearDemo = viewModel::clearDemoResult,
                        onCodeCopied = {
                            showCopiedMessage()
                        }
                    )

                    AppTab.PROFILE -> ProfileReferralScreen(
                        userId = currentUserId,
                        profile = profile,
                        referralCount = referralsList.size.toLong(),
                        history = historyList,
                        isRedeemingReferral = session.isRedeemingReferral,
                        onRedeemReferral = viewModel::redeemReferral,
                        onUpdateDisplayName = viewModel::updateDisplayName,
                        onCodeCopied = {
                            showCopiedMessage()
                        },
                        onSignOut = {
                            signOutFromGoogle(
                                credentialManager = credentialManager,
                                scope = scope
                            )
                        }
                    )
                }
            }
        }
    }

    if (session.showAdInterstitial) {
        AdInterstitialDialog(
            onDismiss = viewModel::dismissAdInterstitial
        )
    }
}
