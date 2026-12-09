package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.security.SecurityIntegrityReport
import com.example.ui.theme.BullionGold
import com.example.ui.theme.BullionGoldDeep
import com.example.ui.theme.CrimsonSell
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnBullionGold
import com.example.ui.theme.SpaceGroteskFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 1.5-second luxury obsidian & gold Launch Splash Screen using hardware-accelerated GPU transforms
 * (scaleX/scaleY, alpha, metallic shimmer sweep, and 2dp gold progress hairline).
 * Strictly branded as "XAUT SIGNAL" & "HYAKKI D4R4" with zero Telegram handle leakage.
 */
@Composable
fun LaunchSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emblemScale = remember { Animatable(0.85f) }
    val emblemAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val shimmerProgress = remember { Animatable(-0.6f) }
    val barProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            emblemScale.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
            )
        }
        launch {
            emblemAlpha.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(180L)
            titleAlpha.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(120L)
            shimmerProgress.animateTo(
                targetValue = 1.6f,
                animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing)
            )
        }
        launch {
            barProgress.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 1480, easing = LinearEasing)
            )
        }
        delay(1500L)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("launch_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle radial gold ambient glow behind centerpiece
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.44f)
            val radius = size.minDimension * 0.56f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BullionGold.copy(alpha = 0.24f),
                        BullionGoldDeep.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Centerpiece 122dp Gold & Emerald Shield Emblem with GPU scale & metallic shimmer sweep
            Box(
                modifier = Modifier
                    .size(122.dp)
                    .graphicsLayer {
                        scaleX = emblemScale.value
                        scaleY = emblemScale.value
                        alpha = emblemAlpha.value
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(BullionGold, BullionGoldDeep)))
                    .padding(2.5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(25.5.dp))
                        .background(Color(0xFF090D16))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_xaut_emblem),
                        contentDescription = "Xaut Signal Shield Emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // 1.1s Metallic Gold Shimmer Sweep Overlay
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sweepX = size.width * shimmerProgress.value
                        val bandW = size.width * 0.42f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFFFFF2B2).copy(alpha = 0.42f),
                                    BullionGold.copy(alpha = 0.25f),
                                    Color.Transparent
                                ),
                                start = Offset(sweepX - bandW, 0f),
                                end = Offset(sweepX + bandW, size.height)
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Crisp Title + Gold Creator Badge (Zero @Ai_Xauusdtbot)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = (1f - titleAlpha.value) * 14f
                }
            ) {
                Text(
                    text = "XAUT SIGNAL",
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp,
                    letterSpacing = 3.2.sp,
                    color = Color(0xFFF4F6FA),
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.horizontalGradient(listOf(BullionGold, BullionGoldDeep)))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "ENGINEERED BY HYAKKI D4R4",
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.4.sp,
                        color = OnBullionGold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Sleek 2dp animated gold progress hairline bar (0% -> 100% over 1.5s)
                Box(
                    modifier = Modifier
                        .width(176.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF1F283A))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(barProgress.value.coerceIn(0f, 1f))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(BullionGoldDeep, BullionGold, Color(0xFFFFF2B2))
                                )
                            )
                    )
                }
            }
        }
    }
}

/**
 * Hardened bilingual security lockout screen shown if anti-tamper, debugger, hooking,
 * or repackaged APK integrity checks fail.
 */
@Composable
fun SecurityAlertLockScreen(
    report: SecurityIntegrityReport,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .padding(24.dp)
            .testTag("security_lockout_screen"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            color = Color(0xFF121723),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.2.dp, CrimsonSell.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CrimsonSell.copy(alpha = 0.16f))
                        .border(1.dp, CrimsonSell.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GppBad,
                        contentDescription = "Security Alert",
                        tint = CrimsonSell,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = "Security Alert: Tampered or Unauthorized Environment",
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFFF4F6FA),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "ប្រព័ន្ធសុវត្ថិភាពបានផ្អាកដំណើរការ",
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = CrimsonSell,
                    textAlign = TextAlign.Center
                )
                if (report.reasonEn.isNotBlank()) {
                    Text(
                        text = report.reasonEn,
                        fontFamily = SpaceGroteskFamily,
                        fontSize = 12.5.sp,
                        color = Color(0xFF9AA7BD),
                        textAlign = TextAlign.Center
                    )
                }
                if (report.reasonKm.isNotBlank()) {
                    Text(
                        text = report.reasonKm,
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 12.sp,
                        color = Color(0xFF9AA7BD),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
