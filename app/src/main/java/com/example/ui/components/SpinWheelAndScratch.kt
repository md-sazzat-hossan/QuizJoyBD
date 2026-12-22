package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PrizeType
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class WheelSegment(
    val type: PrizeType,
    val label: String,
    val color: Color
)

private val wheelSegments = listOf(
    WheelSegment(PrizeType.RECHARGE, "রিচার্জ", Color(0xFF0B6E4F)),
    WheelSegment(PrizeType.MINUTES, "মিনিট", Color(0xFFD97706)),
    WheelSegment(PrizeType.DATA, "ডাটা", Color(0xFF0E7490)),
    WheelSegment(PrizeType.RECHARGE, "রিচার্জ", Color(0xFF059669)),
    WheelSegment(PrizeType.MINUTES, "মিনিট", Color(0xFFF59E0B)),
    WheelSegment(PrizeType.DATA, "ডাটা", Color(0xFF0284C7))
)

@Composable
fun PrizeSpinWheel(
    enabled: Boolean,
    buttonText: String,
    onResult: (PrizeType) -> Unit
) {
    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    var isSpinning by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier.size(268.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier.size(252.dp)
            ) {
                val diameter = size.minDimension
                val radius = diameter / 2f
                val sweep = 360f / wheelSegments.size

                rotate(degrees = rotation.value, pivot = center) {
                    wheelSegments.forEachIndexed { index, segment ->
                        val startAngle = index * sweep - 90f
                        drawArc(
                            color = segment.color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = true,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(diameter, diameter)
                        )
                        drawArc(
                            color = Color.White.copy(alpha = 0.7f),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = true,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(diameter, diameter),
                            style = Stroke(width = 3f)
                        )

                        // Small gold bead along outer rim
                        val midRad = ((startAngle + sweep / 2f) * PI / 180.0)
                        val dotX = center.x + (radius * 0.72f) * cos(midRad).toFloat()
                        val dotY = center.y + (radius * 0.72f) * sin(midRad).toFloat()
                        drawCircle(
                            color = Color(0xFFFDE68A),
                            radius = 7f,
                            center = Offset(dotX, dotY)
                        )
                    }
                    // Outer gold ring
                    drawCircle(
                        color = Color(0xFFFBBF24),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 14f)
                    )
                }

                // Center hub
                drawCircle(
                    color = Color.White,
                    radius = 30f,
                    center = center
                )
                drawCircle(
                    color = Color(0xFFF59E0B),
                    radius = 22f,
                    center = center
                )
            }

            // Top pointer arrow
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(34.dp)
            ) {
                val path = Path().apply {
                    moveTo(size.width / 2f, size.height)
                    lineTo(0f, 0f)
                    lineTo(size.width, 0f)
                    close()
                }
                drawPath(path, color = Color(0xFFDC2626))
                drawPath(path, color = Color.White, style = Stroke(width = 3f))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Color legend
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(Color(0xFF0B6E4F), "রিচার্জ")
            LegendDot(Color(0xFFD97706), "মিনিট")
            LegendDot(Color(0xFF0E7490), "ডাটা")
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = {
                if (!isSpinning && enabled) {
                    isSpinning = true
                    val targetIdx = Random.nextInt(wheelSegments.size)
                    val sweep = 360f / wheelSegments.size
                    val targetSegmentCenter = targetIdx * sweep + sweep / 2f
                    val desiredMod = (360f - targetSegmentCenter) % 360f
                    val extraTurns = 360f * 5f
                    val currentMod = rotation.value % 360f
                    val delta = extraTurns + ((desiredMod - currentMod + 360f) % 360f)
                    scope.launch {
                        rotation.animateTo(
                            targetValue = rotation.value + delta,
                            animationSpec = tween(
                                durationMillis = 2800,
                                easing = FastOutSlowInEasing
                            )
                        )
                        isSpinning = false
                        onResult(wheelSegments[targetIdx].type)
                    }
                }
            },
            enabled = enabled && !isSpinning,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("spin_wheel_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Casino,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isSpinning) "হুইল ঘুরছে..." else buttonText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun InteractiveScratchCard(
    prizeType: PrizeType,
    code: String,
    isDemo: Boolean,
    initiallyScratched: Boolean,
    onRevealed: () -> Unit,
    onCopied: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var revealed by remember(code, initiallyScratched) { mutableStateOf(initiallyScratched) }
    val scratchPoints = remember(code) { mutableStateListOf<Offset>() }

    val prizeIcon = when (prizeType) {
        PrizeType.RECHARGE -> Icons.Filled.PhoneAndroid
        PrizeType.MINUTES -> Icons.Filled.Call
        PrizeType.DATA -> Icons.Filled.Wifi
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(
                    width = 2.dp,
                    color = MaterialTheme.colorScheme.secondary,
                    shape = RoundedCornerShape(22.dp)
                )
        ) {
            // Revealed card underneath
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFFEF3C7), Color(0xFFD0F0E3))
                        )
                    )
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = prizeIcon,
                        contentDescription = prizeType.bnLabel,
                        tint = Color(0xFF0B6E4F),
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isDemo) "ডেমো: ${prizeType.bnLabel}" else prizeType.bnLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF074A35),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        tonalElevation = 2.dp
                    ) {
                        Text(
                            text = code,
                            fontFamily = OutfitFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            color = Color(0xFF0F241D),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isDemo) {
                            "এটি শুধুমাত্র প্রিভিউ কোড — আসল রিচার্জ পিন নয়"
                        } else {
                            "এই রেফারেন্স কোডটি কপি করে যাচাইয়ের জন্য সংরক্ষণ করুন"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF405950),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Scratch-off foil layer
            if (!revealed) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .pointerInput(code) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                scratchPoints.add(change.position)
                                if (scratchPoints.size >= 28 && !revealed) {
                                    revealed = true
                                    onRevealed()
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF94A3B8), Color(0xFFCBD5E1), Color(0xFF64748B))
                            )
                        )
                        scratchPoints.forEach { pt ->
                            drawCircle(
                                color = Color.Transparent,
                                radius = 44f,
                                center = pt,
                                blendMode = BlendMode.Clear
                            )
                        }
                    }
                    if (scratchPoints.size < 8) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CardGiftcard,
                                contentDescription = "স্ক্র্যাচ করুন",
                                tint = Color(0xFF0F241D),
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "আঙুল দিয়ে ঘষে স্ক্র্যাচ করুন",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF0F241D)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!revealed) {
                OutlinedButton(
                    onClick = {
                        revealed = true
                        onRevealed()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reveal_scratch_button")
                ) {
                    Text("সম্পূর্ণ খুলুন")
                }
            } else {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        onCopied()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_reward_code_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("কোড কপি করুন")
                }
            }
        }
    }
}
