package com.hstudy.app.ui.role

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import com.hstudy.app.ui.theme.RoleCardChildGradientEnd
import com.hstudy.app.ui.theme.RoleCardChildGradientStart
import com.hstudy.app.ui.theme.RoleCardParentGradientEnd
import com.hstudy.app.ui.theme.RoleCardParentGradientStart
import com.hstudy.app.ui.theme.RoleCardSubtitleText
import com.hstudy.app.ui.theme.RoleCardTitleText
import com.hstudy.app.ui.theme.WindowSizeClass
import com.hstudy.app.ui.theme.WindowWidthSizeClass
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hstudy.app.i18n.LocalStrings
import com.hstudy.app.ui.common.AmbientBackground
import com.hstudy.app.ui.common.ResponsiveContent
import com.hstudy.app.ui.common.bouncyClickable
import com.hstudy.app.ui.theme.LocalReduceMotion

@Composable
fun RoleSelectScreen(
    onParentSelected: () -> Unit,
    onChildSelected: () -> Unit,
    windowSizeClass: WindowSizeClass
) {
    val strings = LocalStrings.current.role
    val isTablet = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    val reduceMotion = LocalReduceMotion.current
    val (emblemOffset, starScale) = if (reduceMotion) {
        0f to 1f
    } else {
        val floatTransition = rememberInfiniteTransition(label = "emblem")
        val offset by floatTransition.animateFloat(
            initialValue = 0f, targetValue = 10f,
            animationSpec = infiniteRepeatable(animation = tween(1800, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
            label = "emblemFloat"
        )
        val scale by floatTransition.animateFloat(
            initialValue = 1f, targetValue = 1.2f,
            animationSpec = infiniteRepeatable(animation = tween(1200, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
            label = "starPulse"
        )
        offset to scale
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 氛围漂浮背景
        AmbientBackground()

        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            ResponsiveContent(windowSizeClass = windowSizeClass) {
                // ===== 动态徽章：书本 + 星星 =====
                Box(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "📚",
                            fontSize = 80.sp,
                            modifier = Modifier
                                .offset(y = emblemOffset.dp)
                                .clearAndSetSemantics { }
                        )
                        Canvas(
                            modifier = Modifier
                                .size(34.dp)
                                .offset(x = 52.dp, y = (-34).dp + emblemOffset.dp)
                                .scale(starScale)
                        ) {
                            val path = Path()
                            for (point in 0 until 10) {
                                val angle = -PI / 2 + point * PI / 5
                                val radius = if (point % 2 == 0) 15f else 7f
                                val x = 17f + radius * cos(angle).toFloat()
                                val y = 17f + radius * sin(angle).toFloat()
                                if (point == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            path.close()
                            drawPath(path, color = Color(0xFFFFC107))
                        }
                    }
                }

                // 标题（强字重对比）
                Text(
                    text = strings.brandTitle,
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 40.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                // ===== 角色选择卡片（双色渐变 + 按压弹性）=====
                if (isTablet) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RoleCard(
                            emoji = "👨‍👩‍👧",
                            title = strings.parentEntry,
                            subtitle = strings.parentDesc,
                            gradient = listOf(RoleCardParentGradientStart, RoleCardParentGradientEnd),
                            onClick = onParentSelected,
                            modifier = Modifier.weight(1f)
                        )
                        RoleCard(
                            emoji = "🧒",
                            title = strings.childEntry,
                            subtitle = strings.childDesc,
                            gradient = listOf(RoleCardChildGradientStart, RoleCardChildGradientEnd),
                            onClick = onChildSelected,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        RoleCard(
                            emoji = "👨‍👩‍👧",
                            title = strings.parentEntry,
                            subtitle = strings.parentDesc,
                            gradient = listOf(RoleCardParentGradientStart, RoleCardParentGradientEnd),
                            onClick = onParentSelected
                        )
                        RoleCard(
                            emoji = "🧒",
                            title = strings.childEntry,
                            subtitle = strings.childDesc,
                            gradient = listOf(RoleCardChildGradientStart, RoleCardChildGradientEnd),
                            onClick = onChildSelected
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleCard(
    emoji: String,
    title: String,
    subtitle: String,
    gradient: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(IntrinsicSize.Min)
            .bouncyClickable(onClick = onClick, pressedScale = 0.96f),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(brush = Brush.linearGradient(gradient))
                .padding(vertical = 28.dp, horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(emoji, fontSize = 56.sp)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = RoleCardTitleText
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = RoleCardSubtitleText
                )
            }
        }
    }
}
