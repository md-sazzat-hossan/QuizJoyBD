package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.ads.UnityAdsManager
import com.example.data.QuizRepository
import com.example.data.UiState
import com.example.ui.QuizViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.components.QuizInterstitialAdHost
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.PracticeQuizHost
import com.example.ui.screens.ProfileReferralScreen
import com.example.ui.screens.QuizHomeScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.theme.QuizJoyTheme
import com.google.firebase.FirebaseApp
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
        UnityAdsManager.initialize(this)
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
    val context = LocalContext.current
    val isFirebaseReady = remember(context) {
        try {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        } catch (_: Exception) {
            false
        }
    }

    var showPracticeMode by remember { mutableStateOf(false) }

    if (!isFirebaseReady) {
        if (showPracticeMode) {
            PracticeQuizHost(
                onExitToAuth = { showPracticeMode = false },
                isFirebaseMissing = true
            )
        } else {
            FirebaseConfigMissingScreen(
                onPlayPracticeMode = { showPracticeMode = true }
            )
        }
        return
    }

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
        if (showPracticeMode) {
            PracticeQuizHost(
                onExitToAuth = { showPracticeMode = false },
                isFirebaseMissing = false
            )
        } else {
            AuthScreen(
                onAuthSuccess = {
                    showPracticeMode = false
                    currentUser = auth.currentUser
                },
                onPlayPracticeMode = { showPracticeMode = true }
            )
        }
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
private fun FirebaseConfigMissingScreen(
    onPlayPracticeMode: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = "Firebase কনফিগারেশন নেই",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = "Firebase কনফিগারেশন পাওয়া যায়নি",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "এই APK ফাইলটি app/google-services.json ছাড়াই তৈরি হয়েছে, তাই Google Sign-In ও লাইভ লিডারবোর্ড চালু হতে পারেনি।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "সমাধান:\n১. GitHub রিপোজিটরিতে যান → Settings → Secrets and variables → Actions\n২. নতুন Secret তৈরি করুন: নাম GOOGLE_SERVICES_JSON\n৩. আপনার app/google-services.json ফাইলের সম্পূর্ণ লেখা পেস্ট করে সেভ করুন\n৪. আবার Build Android APK রান করে নতুন APK ইনস্টল করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Button(
                    onClick = onPlayPracticeMode,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("missing_config_practice_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = " সাইন-ইন ছাড়াই কুইজ খেলুন (প্র্যাকটিস মোড)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "অথবা AI Studio-এর Settings মেনু থেকে সরাসরি APK ডাউনলোড করুন।",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }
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
        QuizInterstitialAdHost(
            onDismiss = viewModel::dismissAdInterstitial
        )
    }
}
