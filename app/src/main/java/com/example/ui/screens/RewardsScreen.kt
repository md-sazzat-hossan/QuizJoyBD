package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DateUtils
import com.example.data.DateUtils.toBengaliDigits
import com.example.data.DemoSpinResult
import com.example.data.PrizeType
import com.example.data.RewardClaim
import com.example.ui.components.InteractiveScratchCard
import com.example.ui.components.PrizeSpinWheel
import com.example.ui.theme.SuccessGreen

@Composable
fun RewardsScreen(
    monthKey: String,
    myRank: Int?,
    participantCount: Long,
    referralCount: Long,
    rewards: List<RewardClaim>,
    demoSpinResult: DemoSpinResult?,
    demoScratched: Boolean,
    isClaiming: Boolean,
    onClaimRealReward: (PrizeType, Long, Long, Long) -> Unit,
    onMarkRealScratched: (String) -> Unit,
    onDemoSpin: (PrizeType) -> Unit,
    onMarkDemoScratched: () -> Unit,
    onClearDemo: () -> Unit,
    onCodeCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLastDay = DateUtils.isLastDayOfMonth()
    val daysLeft = DateUtils.daysLeftInMonth()
    val hasPool = participantCount >= 100L
    val isTop3 = myRank != null && myRank in 1..3
    val hasReferrals = referralCount >= 5L
    val thisMonthClaim = rewards.firstOrNull { it.monthKey == monthKey }
    val alreadyClaimed = thisMonthClaim != null
    val isFullyEligible = hasPool && isLastDay && isTop3 && hasReferrals && !alreadyClaimed && !isClaiming
    var showDemoPanel by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Festive Banner
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.height(160.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_reward_banner_1797951971384),
                            contentDescription = "মাসিক পুরস্কার ব্যানার",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0x66063C2B), Color(0xE6063C2B))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp)
                        ) {
                            Text(
                                text = "মাসিক হুইল স্পিন ও স্ক্র্যাচ কার্ড",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = "টপ ১, ২, ৩ বিজয়ীদের জন্য রিচার্জ, মিনিট বা ডাটা কার্ড",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFDE68A)
                            )
                        }
                    }
                }
            }

            // Eligibility Checklist Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "পুরস্কার পাওয়ার শর্তাবলী",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        EligibilityItem(
                            met = hasPool,
                            text = "কমপক্ষে ১০০ জন অংশগ্রহণকারী (${participantCount.toBengaliDigits()}/১০০)"
                        )
                        EligibilityItem(
                            met = isTop3,
                            text = "লিডারবোর্ডে টপ ১, ২ বা ৩ অবস্থান (${myRank?.let { "#${it.toBengaliDigits()}" } ?: "গণনা হচ্ছে"})"
                        )
                        EligibilityItem(
                            met = hasReferrals,
                            text = "অন্তত ৫ জনকে সফল রেফার (${referralCount.toBengaliDigits()}/৫)"
                        )
                        EligibilityItem(
                            met = isLastDay,
                            text = if (isLastDay) "আজ মাসের শেষ তারিখ — স্পিন খোলা!" else "মাসের শেষ তারিখ (বাকি ${daysLeft.toBengaliDigits()} দিন)"
                        )
                        EligibilityItem(
                            met = !alreadyClaimed,
                            text = if (alreadyClaimed) "এই মাসের পুরস্কার দাবি সম্পন্ন হয়েছে" else "প্রতি মাসে একবার দাবিযোগ্য"
                        )
                    }
                }
            }

            // Real Claimed Scratch Card (if claimed this month)
            if (thisMonthClaim != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "আপনার ${DateUtils.currentMonthLabelBn()} পুরস্কার কার্ড",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            InteractiveScratchCard(
                                prizeType = PrizeType.fromRaw(thisMonthClaim.prizeType),
                                code = thisMonthClaim.claimCode,
                                isDemo = false,
                                initiallyScratched = thisMonthClaim.scratched,
                                onRevealed = { onMarkRealScratched(thisMonthClaim.monthKey) },
                                onCopied = onCodeCopied
                            )
                        }
                    }
                }
            } else {
                // Spin Wheel Card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isFullyEligible) "আপনি স্পিন করার জন্য যোগ্য!" else "শর্ত পূরণ হলে আসল স্পিন আনলক হবে",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isFullyEligible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            PrizeSpinWheel(
                                enabled = isFullyEligible,
                                buttonText = if (isFullyEligible) "এখনই স্পিন করুন" else "লক করা আছে (শর্ত বাকি)",
                                onResult = { wonPrize ->
                                    onClaimRealReward(
                                        wonPrize,
                                        (myRank ?: 1).toLong(),
                                        referralCount,
                                        participantCount
                                    )
                                }
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { showDemoPanel = !showDemoPanel },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("toggle_demo_spin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (showDemoPanel) "ডেমো প্রিভিউ লুকান" else "ডেমো স্পিন ও স্ক্র্যাচ কার্ড প্রিভিউ দেখুন"
                                )
                            }
                        }
                    }
                }
            }

            // Clearly Labeled Demo Preview Panel (never touches Firestore!)
            if (showDemoPanel) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "ডেমো প্রিভিউ মোড (কোনো আসল পুরস্কার নয়)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            if (demoSpinResult == null) {
                                PrizeSpinWheel(
                                    enabled = true,
                                    buttonText = "ডেমো হুইল স্পিন করুন",
                                    onResult = onDemoSpin
                                )
                            } else {
                                InteractiveScratchCard(
                                    prizeType = demoSpinResult.prizeType,
                                    code = demoSpinResult.previewCode,
                                    isDemo = true,
                                    initiallyScratched = demoScratched,
                                    onRevealed = onMarkDemoScratched,
                                    onCopied = onCodeCopied
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onClearDemo,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("আবার ডেমো স্পিন করুন")
                                }
                            }
                        }
                    }
                }
            }

            // Past Rewards History
            if (rewards.isNotEmpty()) {
                item {
                    Text(
                        text = "পূর্ববর্তী পুরস্কারের তালিকা",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(rewards, key = { it.monthKey }) { claim ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CardGiftcard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${claim.prizeLabel} • র‍্যাঙ্ক #${claim.rank.toBengaliDigits()}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${claim.monthKey} • কোড: ${claim.claimCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun EligibilityItem(met: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (met) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = if (met) "সম্পন্ন" else "অসম্পূর্ণ",
            tint = if (met) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (met) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
