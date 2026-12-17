package io.github.vahuaer.vahqq.ui.screen.chat

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vahuaer.vahqq.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/** 按住说话时手指所处的操作区域（与 QQ 录音浮层一致：左滑取消、右滑转文字、中间松开发送）。 */
internal enum class VoiceHoldZone { Send, Cancel, Text }

internal enum class VoiceHapticKind { Start, Zone, Confirm }

/** 与 [VoiceRecordOverlay] 的底部布局保持一致（dp），手势区域按同一套尺寸换算。 */
internal object VoiceOverlayMetrics {
    const val BottomBarHeightDp = 104f
    const val ActionRowHeightDp = 112f
    const val GapDp = 20f
}

/**
 * 把屏幕坐标换算为语音操作区域：
 * 底部操作条（松开 发送）上方的一排胶囊是「取消 / 转文字」区域，其余位置（含底部条）都按发送处理。
 */
internal fun voiceHoldZoneAtRoot(
    rootX: Float,
    rootY: Float,
    rootWidth: Int,
    rootHeight: Int,
    density: Density,
): VoiceHoldZone {
    if (rootWidth <= 0 || rootHeight <= 0) return VoiceHoldZone.Send
    val barPx = with(density) { VoiceOverlayMetrics.BottomBarHeightDp.dp.toPx() }
    val rowPx = with(density) { VoiceOverlayMetrics.ActionRowHeightDp.dp.toPx() }
    val rowBottom = rootHeight - barPx
    val rowTop = rowBottom - rowPx
    if (rootY >= rowTop && rootY < rowBottom) {
        return when {
            rootX < rootWidth * 0.46f -> VoiceHoldZone.Cancel
            rootX > rootWidth * 0.54f -> VoiceHoldZone.Text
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
 * QQ 风格按住说话录音浮层：暗色蒙层 + 顶部语音波形气泡 + 底部「取消 / 滑到这里 转文字」胶囊 + 底部「松开 发送」条。
 * 仅做展示，不消费触摸（手势由输入栏「按住 说话」区域持续追踪）。
 */
@Composable
internal fun VoiceRecordOverlay(
    visible: Boolean,
    zone: VoiceHoldZone,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(140)),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f)),
            )
            VoiceWaveBubble(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 136.dp),
            )
            val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(VoiceOverlayMetrics.ActionRowHeightDp.dp),
                    horizontalArrangement = Arrangement.spacedBy(VoiceOverlayMetrics.GapDp.dp),
                ) {
                    VoiceActionPill(
                        label = stringResource(R.string.chat_voice_slide_cancel),
                        active = zone == VoiceHoldZone.Cancel,
                        shape = RoundedCornerShape(topEnd = 72.dp, bottomEnd = 72.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    VoiceActionPill(
                        label = stringResource(R.string.chat_voice_slide_text),
                        active = zone == VoiceHoldZone.Text,
                        shape = RoundedCornerShape(topStart = 72.dp, bottomStart = 72.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                val textActive = zone == VoiceHoldZone.Text
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(VoiceOverlayMetrics.BottomBarHeightDp.dp)
                        .clip(RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp))
                        .background(if (textActive) Color(0xFFB4C5EC) else Color(0xFFDDDDE0)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = navBottom),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(
                                when (zone) {
                                    VoiceHoldZone.Cancel -> R.string.chat_voice_release_cancel
                                    VoiceHoldZone.Text -> R.string.chat_voice_release_text
                                    VoiceHoldZone.Send -> R.string.chat_voice_release_to_send
                                },
                            ),
                            color = Color(0xFF111111),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceActionPill(
    label: String,
    active: Boolean,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (active) Color(0xFFB4C5EC) else Color(0xFF4A4D55)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) Color(0xFF1B2438) else Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun VoiceWaveBubble(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "voiceWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "voiceWavePhase",
    )
    val bubbleColor = Color(0xFFAFC2EA)
    val waveColor = Color(0xFF34435F)
    Canvas(modifier = modifier.size(width = 204.dp, height = 118.dp)) {
        val bodyHeight = size.height - 14.dp.toPx()
        val radius = 26.dp.toPx()
        // 气泡尾巴（与圆角矩形同色，稍微叠进主体避免接缝）。
        val cx = size.width / 2f
        val halfTail = 11.dp.toPx()
        val tailPath = Path().apply {
            moveTo(cx - halfTail, bodyHeight - 2.dp.toPx())
            lineTo(cx + halfTail, bodyHeight - 2.dp.toPx())
            lineTo(cx, bodyHeight + 13.dp.toPx())
            close()
        }
        drawPath(tailPath, bubbleColor)
        drawRoundRect(
            color = bubbleColor,
            topLeft = Offset.Zero,
            size = Size(size.width, bodyHeight),
            cornerRadius = CornerRadius(radius, radius),
        )
        // 语音波形：中间高、两侧低，持续起伏。
        val barCount = 29
        val areaWidth = size.width * 0.72f
        val startX = (size.width - areaWidth) / 2f
        val step = areaWidth / (barCount - 1)
        val centerY = bodyHeight / 2f
        val barWidth = 3.dp.toPx()
        val minHeight = 4.dp.toPx()
        val maxHeight = 40.dp.toPx()
        for (i in 0 until barCount) {
            val t = i / (barCount - 1f)
            val distance = abs(t - 0.5f) * 2f
            val envelope = (1f - distance).coerceIn(0f, 1f).pow(0.85f)
            val wobble = 0.42f + 0.58f * abs(sin(phase + i * 0.62f))
            val barMax = maxHeight * (0.28f + 0.72f * envelope)
            val barHeight = (minHeight + barMax * wobble * (0.55f + 0.45f * envelope))
                .coerceAtMost(maxHeight)
            val x = startX + i * step - barWidth / 2f
            drawRoundRect(
                color = waveColor,
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
