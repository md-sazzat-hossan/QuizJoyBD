package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdConfig
import com.example.ads.UnityAdsManager
import com.example.data.DateUtils.toBengaliDigits
import com.example.ui.auth.findActivity
import kotlinx.coroutines.delay

/**
 * Attempts to show a real preloaded Unity Ads interstitial.
 * Falls back to [AdInterstitialDialog] only when the SDK has no ad ready (e.g., offline,
 * no fill, account/app pending review, or mismatched Ad Unit ID).
 */
@Composable
fun QuizInterstitialAdHost(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val adState by UnityAdsManager.state.collectAsStateWithLifecycle()
    var showFallbackDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val activity = context.findActivity()
        val launched = if (activity != null) {
            UnityAdsManager.showInterstitialIfReady(
                activity = activity,
                onAdFinished = onDismiss
            )
        } else {
            false
        }
        if (!launched) {
            showFallbackDialog = true
        }
    }

    if (showFallbackDialog) {
        val statusText = when {
            !adState.isInitialized && adState.isInitializing ->
                "Unity Ads চালু হচ্ছে (Game ID: ${AdConfig.UNITY_GAME_ID})..."
            adState.isLoading ->
                "Unity Ads বিজ্ঞাপন লোড হচ্ছে (Ad Unit: ${AdConfig.UNITY_INTERSTITIAL_PLACEMENT})..."
            !adState.lastError.isNullOrBlank() ->
                "বিজ্ঞাপন লোড হয়নি: ${adState.lastError}"
            else ->
                "এই মুহূর্তে কোনো লাইভ বিজ্ঞাপন পাওয়া যায়নি (Game ID: ${AdConfig.UNITY_GAME_ID}, Ad Unit: ${AdConfig.UNITY_INTERSTITIAL_PLACEMENT})।"
        }
        AdInterstitialDialog(
            onDismiss = onDismiss,
            statusMessage = statusText
        )
    }
}

@Composable
fun AdInterstitialDialog(
    onDismiss: () -> Unit,
    statusMessage: String? = null
) {
    var secondsLeft by remember { androidx.compose.runtime.mutableIntStateOf(AdConfig.SKIP_DELAY_SECONDS) }
    val canSkip = secondsLeft <= 0

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
    }

    Dialog(
        onDismissRequest = { if (canSkip) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = canSkip,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Header strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "বিজ্ঞাপন • Unity Ads (${AdConfig.UNITY_INTERSTITIAL_PLACEMENT})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (canSkip) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (canSkip) Icons.Filled.Close else Icons.Filled.Timer,
                                contentDescription = null,
                                tint = if (canSkip) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (canSkip) "স্কিপ রেডি" else "${secondsLeft.toBengaliDigits()} সে.",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (canSkip) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Countdown progress bar
                LinearProgressIndicator(
                    progress = {
                        ((AdConfig.SKIP_DELAY_SECONDS - secondsLeft).toFloat() / AdConfig.SKIP_DELAY_SECONDS)
                            .coerceIn(0f, 1f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = MaterialTheme.colorScheme.secondary
                )

                // Sponsored ad creative area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF074A35),
                                    Color(0xFF0E7490)
                                )
                            )
                        )
                        .padding(horizontal = 24.dp, vertical = 34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "স্পনসর্ড বিজ্ঞাপন",
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "৫টি কুইজ সম্পন্ন হয়েছে!",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = statusMessage
                                ?: "এই মুহূর্তে কোনো Unity Ads বিজ্ঞাপন পাওয়া যায়নি। ইন্টারনেট সংযোগ ও Unity Dashboard-এর Ad Unit ID (${AdConfig.UNITY_INTERSTITIAL_PLACEMENT}) যাচাই করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Game ID: ${AdConfig.UNITY_GAME_ID} • Ad Unit: ${AdConfig.UNITY_INTERSTITIAL_PLACEMENT}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Bottom action
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        enabled = canSkip,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("skip_ad_button")
                    ) {
                        Text(
                            text = if (canSkip) {
                                "বিজ্ঞাপন স্কিপ করুন ও খেলা চালান"
                            } else {
                                "${secondsLeft.toBengaliDigits()} সেকেন্ড পর স্কিপ করা যাবে..."
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}
