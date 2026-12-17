package io.github.vahuaer.vahqq.ui.screen.chat

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vahuaer.vahqq.R
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/** 按住说话时手指所处的操作区域（与 QQ 录音浮层一致：左滑取消、右滑转文字、中间松开发送）。 */
internal enum class VoiceHoldZone { Send, Cancel, Text }

internal enum class VoiceHapticKind { Start, Zone, Confirm }

/** 与 [VoiceRecordOverlay] 的底部布局保持一致（dp），手势区域按同一套尺寸换算。 */
internal object VoiceOverlayMetrics {
    /** 底部「松开 发送」胶囊所在行高度。 */
    const val BottomBarHeightDp = 74f
    /** 「取消 / 转文字」胶囊行高度。 */
    const val ActionRowHeightDp = 108f
    const val EdgePaddingDp = 16f
    const val PillGapDp = 16f
}

/**
 * 把屏幕坐标换算为语音操作区域：
 * 底部「松开 发送」胶囊上方的一排胶囊是「取消 / 转文字」区域，其余位置（含底部胶囊）都按发送处理。
 * [navInsetPx] 为系统导航栏底部 inset（布局里 Column 使用了 navigationBarsPadding）。
 */
internal fun voiceHoldZoneAtRoot(
    rootX: Float,
    rootY: Float,
    rootWidth: Int,
    rootHeight: Int,
    density: Density,
    navInsetPx: Float = 0f,
): VoiceHoldZone {
    if (rootWidth <= 0 || rootHeight <= 0) return VoiceHoldZone.Send
    val barPx = with(density) { VoiceOverlayMetrics.BottomBarHeightDp.dp.toPx() } + navInsetPx
    val rowPx = with(density) { VoiceOverlayMetrics.ActionRowHeightDp.dp.toPx() }
    val rowBottom = rootHeight - barPx
    val rowTop = rowBottom - rowPx
    if (rootY >= rowTop && rootY < rowBottom) {
        val margin = with(density) { VoiceOverlayMetrics.EdgePaddingDp.dp.toPx() }
        val halfGap = with(density) { VoiceOverlayMetrics.PillGapDp.dp.toPx() } / 2f
        val center = rootWidth / 2f
        return when {
            rootX >= margin && rootX <= center - halfGap -> VoiceHoldZone.Cancel
            rootX >= center + halfGap && rootX <= rootWidth - margin -> VoiceHoldZone.Text
            else -> VoiceHoldZone.Send
        }
    }
    return VoiceHoldZone.Send
}

/** 语音手势震动反馈：有 VIBRATE 权限时走 Vibrator（不同阶段力度不同），否则退回 View 触感反馈。 */
internal fun performVoiceHaptic(context: Context, view: View?, kind: VoiceHapticKind) {
    val vibrated = runCatching {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator != null && vibrator.hasVibrator()) {
            val effect = when (kind) {
                VoiceHapticKind.Start -> VibrationEffect.createOneShot(18L, 140)
                VoiceHapticKind.Confirm -> VibrationEffect.createOneShot(32L, 200)
                VoiceHapticKind.Zone -> VibrationEffect.createWaveform(
                    longArrayOf(0L, 24L, 46L, 24L),
                    intArrayOf(0, 190, 0, 190),
                    -1,
                )
            }
            vibrator.vibrate(effect)
            true
        } else {
            false
        }
    }.getOrDefault(false)
    if (!vibrated) {
        runCatching {
            view?.performHapticFeedback(
                if (kind == VoiceHapticKind.Zone) {
                    HapticFeedbackConstants.LONG_PRESS
                } else {
                    HapticFeedbackConstants.CONTEXT_CLICK
                },
            )
        }
    }
}

/**
 * 「按住 说话」手势：按下回调 onStart，拖动实时计算 [VoiceHoldZone] 并在跨区时回调 onZoneChange，
 * 松手回调 onRelease(zone)，系统取消/指针丢失回调 onCancelled。按下/跨区/松手均有震动反馈。
 */
@Composable
internal fun rememberVoiceHoldModifier(
    onStart: () -> Unit,
    onZoneChange: (VoiceHoldZone) -> Unit,
    onRelease: (VoiceHoldZone) -> Unit,
    onCancelled: () -> Unit,
): Modifier {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val navInsetPx = with(density) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx()
    }
    var nodeOrigin by remember { mutableStateOf(Offset.Zero) }
    val latestOnStart by rememberUpdatedState(onStart)
    val latestOnZoneChange by rememberUpdatedState(onZoneChange)
    val latestOnRelease by rememberUpdatedState(onRelease)
    val latestOnCancelled by rememberUpdatedState(onCancelled)
    val latestOrigin by rememberUpdatedState(nodeOrigin)
    return Modifier
        .onGloballyPositioned { coords -> nodeOrigin = coords.positionInRoot() }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                performVoiceHaptic(context, view, VoiceHapticKind.Start)
                latestOnStart()
                var zone = VoiceHoldZone.Send
                latestOnZoneChange(zone)
                var finishedNormally = false
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) break
                        val origin = latestOrigin
                        val nextZone = voiceHoldZoneAtRoot(
                            rootX = origin.x + change.position.x,
                            rootY = origin.y + change.position.y,
                            rootWidth = view.width,
                            rootHeight = view.height,
                            density = density,
                            navInsetPx = navInsetPx,
                        )
                        if (nextZone != zone) {
                            zone = nextZone
                            performVoiceHaptic(context, view, VoiceHapticKind.Zone)
                            latestOnZoneChange(zone)
                        }
                        if (!change.pressed) {
                            finishedNormally = true
                            change.consume()
                            break
                        }
                        change.consume()
                    }
                } finally {
                    if (finishedNormally) {
                        performVoiceHaptic(context, view, VoiceHapticKind.Confirm)
                        latestOnRelease(zone)
                    } else {
                        latestOnCancelled()
                    }
                }
            }
        }
}

/**
 * QQ 风格按住说话录音浮层（Material / Miuix 共用）：
 * 渐变暗色蒙层 + 顶部带呼吸光晕/动态波形的渐变气泡 + 录音计时条 +
 * 底部「取消 / 滑到这里 转文字」悬浮胶囊 + 「松开 发送」胶囊。目标区域激活时有弹性放大与配色过渡。
 * 仅做展示，不消费触摸（手势由输入栏「按住 说话」区域持续追踪）。
 */
@Composable
internal fun VoiceRecordOverlay(
    visible: Boolean,
    zone: VoiceHoldZone,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(160)),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 渐变暗色蒙层：顶部更深、底部稍透，避免一整块死黑。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF070D1A).copy(alpha = 0.80f),
                                Color(0xFF0A1020).copy(alpha = 0.56f),
                                Color(0xFF070D1A).copy(alpha = 0.68f),
                            ),
                        ),
                    ),
            )
            VoiceTopBubble(
                visible = visible,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 112.dp),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(VoiceOverlayMetrics.ActionRowHeightDp.dp)
                        .padding(
                            horizontal = VoiceOverlayMetrics.EdgePaddingDp.dp,
                            vertical = 6.dp,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(VoiceOverlayMetrics.PillGapDp.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VoiceActionPill(
                        label = stringResource(R.string.chat_voice_slide_cancel),
                        icon = Icons.Filled.Close,
                        active = zone == VoiceHoldZone.Cancel,
                        activeColors = listOf(Color(0xFFFFB1B1), Color(0xFFFF6B6B)),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    VoiceActionPill(
                        label = stringResource(R.string.chat_voice_slide_text),
                        icon = Icons.Filled.TextFields,
                        active = zone == VoiceHoldZone.Text,
                        activeColors = listOf(Color(0xFFC4DAFF), Color(0xFF8AB0FF)),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                VoiceReleaseCapsule(
                    zone = zone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(VoiceOverlayMetrics.BottomBarHeightDp.dp)
                        .padding(
                            horizontal = VoiceOverlayMetrics.EdgePaddingDp.dp,
                            vertical = 6.dp,
                        ),
                )
            }
        }
    }
}

@Composable
private fun VoiceTopBubble(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "voiceOverlayAnim")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "voiceWavePhase",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.982f,
        targetValue = 1.016f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "voiceBreathe",
    )
    val glowAlpha by transition.animateFloat(
        initialValue = 0.32f,
        targetValue = 0.68f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "voiceGlow",
    )
    val dotAlpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "voiceDot",
    )
    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(visible) {
        if (!visible) {
            elapsedMs = 0L
            return@LaunchedEffect
        }
        val start = SystemClock.elapsedRealtime()
        while (true) {
            elapsedMs = SystemClock.elapsedRealtime() - start
            delay(100L)
        }
    }
    val timerText = remember(elapsedMs / 500L) {
        val totalSec = (elapsedMs / 1000L).coerceAtLeast(0L)
        String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            // 气泡背后随呼吸变化的柔光。
            Box(
                modifier = Modifier
                    .size(width = 280.dp, height = 180.dp)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF8FB4FF).copy(alpha = glowAlpha * 0.55f),
                                    Color(0xFF6B8FF0).copy(alpha = glowAlpha * 0.18f),
                                    Color.Transparent,
                                ),
                                center = center,
                                radius = size.minDimension * 0.70f,
                            ),
                            radius = size.minDimension * 0.70f,
                            center = center,
                        )
                    },
            )
            VoiceWaveBubble(
                wavePhase = wavePhase,
                modifier = Modifier
                    .size(width = 214.dp, height = 124.dp)
                    .graphicsLayer {
                        scaleX = breathe
                        scaleY = breathe
                    }
                    .shadow(
                        elevation = 20.dp,
                        shape = RoundedCornerShape(30.dp),
                        ambientColor = Color(0xFF7FA6FF),
                        spotColor = Color(0xFF7FA6FF),
                    ),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.12f))
                .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF6B6B).copy(alpha = dotAlpha)),
            )
            Text(
                text = timerText,
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
            )
        }
    }
}

@Composable
private fun VoiceWaveBubble(
    wavePhase: Float,
    modifier: Modifier = Modifier,
) {
    val bubbleTop = Color(0xFFC2D6FF)
    val bubbleBottom = Color(0xFF8FAEFF)
    Canvas(modifier = modifier) {
        val bodyHeight = size.height - 14.dp.toPx()
        val radius = 28.dp.toPx()
        val grad = Brush.verticalGradient(
            colors = listOf(bubbleTop, bubbleBottom),
            startY = 0f,
            endY = bodyHeight,
        )
        // 气泡尾巴（与气泡底部同色）。
        val cx = size.width / 2f
        val halfTail = 12.dp.toPx()
        val tailPath = Path().apply {
            moveTo(cx - halfTail, bodyHeight - 3.dp.toPx())
            lineTo(cx + halfTail, bodyHeight - 3.dp.toPx())
            lineTo(cx, bodyHeight + 13.dp.toPx())
            close()
        }
        drawPath(tailPath, bubbleBottom)
        drawRoundRect(
            brush = grad,
            topLeft = Offset.Zero,
            size = Size(size.width, bodyHeight),
            cornerRadius = CornerRadius(radius, radius),
        )
        // 高光描边。
        drawRoundRect(
            color = Color.White.copy(alpha = 0.38f),
            topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
            size = Size(size.width - 2.dp.toPx(), bodyHeight - 2.dp.toPx()),
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 1.2.dp.toPx()),
        )
        // 动态语音波形：中间高、两侧低，两层正弦叠加，带纵向渐变。
        val barCount = 31
        val areaWidth = size.width * 0.70f
        val startX = (size.width - areaWidth) / 2f
        val step = areaWidth / (barCount - 1)
        val centerY = bodyHeight / 2f
        val barWidth = 3.2f.dp.toPx()
        val minHeight = 5.dp.toPx()
        val maxHeight = 44.dp.toPx()
        val barBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF1F315C), Color(0xFF3A5B9E)),
            startY = centerY - maxHeight / 2f,
            endY = centerY + maxHeight / 2f,
        )
        for (i in 0 until barCount) {
            val t = i / (barCount - 1f)
            val distance = abs(t - 0.5f) * 2f
            val envelope = (1f - distance).coerceIn(0f, 1f).pow(0.8f)
            val waveA = 0.5f + 0.5f * sin(wavePhase + i * 0.58f)
            val waveB = 0.5f + 0.5f * sin(wavePhase * 0.62f - i * 0.34f + 1.7f)
            val energy = 0.22f + 0.78f * (0.62f * waveA + 0.38f * waveB)
            val barHeight = (
                minHeight +
                    maxHeight * envelope * (0.35f + 0.65f * energy) * (0.55f + 0.45f * envelope)
                ).coerceAtMost(maxHeight)
            val x = startX + i * step - barWidth / 2f
            drawRoundRect(
                brush = barBrush,
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
private fun VoiceActionPill(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeColors: List<Color>,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (active) 1.045f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "voicePillScale",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) Color.White.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.16f),
        animationSpec = tween(160),
        label = "voicePillBorder",
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) Color(0xFF10203F) else Color.White.copy(alpha = 0.90f),
        animationSpec = tween(160),
        label = "voicePillContent",
    )
    val shape = RoundedCornerShape(30.dp)
    val brush = if (active) {
        Brush.linearGradient(activeColors)
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.17f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = if (active) 20f else 8f
                this.shape = shape
                clip = true
            }
            .background(brush)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                color = contentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun VoiceReleaseCapsule(
    zone: VoiceHoldZone,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = when (zone) {
            VoiceHoldZone.Send -> Color(0xFFF2F5FC)
            VoiceHoldZone.Cancel -> Color(0xFFFFE3E3)
            VoiceHoldZone.Text -> Color(0xFFE2ECFF)
        },
        animationSpec = tween(180),
        label = "voiceReleaseBg",
    )
    val contentColor by animateColorAsState(
        targetValue = when (zone) {
            VoiceHoldZone.Send -> Color(0xFF15233A)
            VoiceHoldZone.Cancel -> Color(0xFF7A1C1C)
            VoiceHoldZone.Text -> Color(0xFF14346E)
        },
        animationSpec = tween(180),
        label = "voiceReleaseContent",
    )
    val bump by animateFloatAsState(
        targetValue = if (zone == VoiceHoldZone.Send) 1f else 1.03f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "voiceReleaseBump",
    )
    val shape = RoundedCornerShape(32.dp)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = bump
                scaleY = bump
                shadowElevation = 14f
                this.shape = shape
                clip = true
            }
            .background(containerColor)
            .border(1.dp, Color.White.copy(alpha = 0.55f), shape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = zone,
            transitionSpec = {
                (
                    fadeIn(tween(170)) +
                        scaleIn(initialScale = 0.90f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                    ) togetherWith (
                    fadeOut(tween(110)) +
                        scaleOut(targetScale = 0.92f, animationSpec = tween(110))
                    )
            },
            label = "voiceReleaseLabel",
        ) { currentZone ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                val icon = when (currentZone) {
                    VoiceHoldZone.Send -> Icons.AutoMirrored.Filled.Send
                    VoiceHoldZone.Cancel -> Icons.Filled.Close
                    VoiceHoldZone.Text -> Icons.Filled.AutoAwesome
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(
                        when (currentZone) {
                            VoiceHoldZone.Cancel -> R.string.chat_voice_release_cancel
                            VoiceHoldZone.Text -> R.string.chat_voice_release_text
                            VoiceHoldZone.Send -> R.string.chat_voice_release_to_send
                        },
                    ),
                    color = contentColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                )
            }
        }
    }
}
