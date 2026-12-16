package io.github.vahuaer.vahqq.ui.screen.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.vahuaer.vahqq.R
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.extended.Share
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Download
import top.yukonga.miuix.kmp.icon.extended.Pause
import top.yukonga.miuix.kmp.icon.extended.Play
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 视频播放页 — Miuix 渲染。
 *
 * 全屏黑底工具页（无 Scaffold / 无页面 backdrop），结构与 Material 版一致：
 * 悬浮顶栏（返回 / 「视频」/ 下载）+ 中央播放暂停 + 底部进度条。
 * 控件全部换成 Miuix：`IconButton` + `MiuixIcons` + `Slider`；全屏切换用共享自绘图标；
 * Miuix 图标集没有全屏图标，全屏切换用文字按钮（全屏 / 退出全屏）。
 */
@Composable
internal fun ChatVideoMiuix(
    source: String,
    ratio: Float,
    thumbnailPath: String,
    loading: Boolean,
    fullscreen: Boolean,
    controlsVisible: Boolean,
    playback: VideoPlaybackState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onOpenExternal: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleControls: () -> Unit,
) {
    val accent = MiuixTheme.colorScheme.primary
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when {
            source.isNotBlank() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                    ) { onToggleControls() },
            ) {
                VideoSurface(
                    source = source,
                    ratio = ratio,
                    fullscreen = fullscreen,
                    state = playback,
                    modifier = Modifier.align(Alignment.Center),
                )
                if (playback.buffering) {
                    InfiniteProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = accent,
                        size = 38.dp,
                        strokeWidth = 3.dp,
                        orbitingDotSize = 8.dp,
                    )
                } else if (controlsVisible) {
                    IconButton(
                        onClick = { playback.togglePlay() },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(64.dp),
                        backgroundColor = Color.Black.copy(alpha = 0.42f),
                        cornerRadius = 32.dp,
                    ) {
                        MiuixIcon(
                            imageVector = if (playback.isPlaying) {
                                MiuixIcons.Pause
                            } else {
                                MiuixIcons.Play
                            },
                            contentDescription = stringResource(R.string.chat_video_title),
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            }
            loading -> InfiniteProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = accent,
                size = 38.dp,
                strokeWidth = 3.dp,
                orbitingDotSize = 8.dp,
            )
            else -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                VideoPlaceholderMiuix(thumbnailPath = thumbnailPath)
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && !fullscreen,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.66f), Color.Transparent),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(44.dp),
                    backgroundColor = Color.Transparent,
                    cornerRadius = 22.dp,
                ) {
                    MiuixIcon(
                        imageVector = MiuixIcons.Back,
                        contentDescription = stringResource(R.string.chat_detail_back),
                        tint = Color.White,
                    )
                }
                Text(
                    text = stringResource(R.string.chat_video_title),
                    style = MiuixTheme.textStyles.title3,
                    color = Color.White,
                    modifier = Modifier.padding(start = 4.dp),
                )
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onOpenExternal,
            ) {
                MiuixIcon(
                    imageVector = MiuixIcons.Share,
                    contentDescription = stringResource(R.string.chat_video_open_external),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(
                onClick = onSave,
                    modifier = Modifier.size(44.dp),
                    backgroundColor = Color.Transparent,
                    cornerRadius = 22.dp,
                ) {
                    MiuixIcon(
                        imageVector = MiuixIcons.Download,
                        contentDescription = stringResource(R.string.chat_video_save),
                        tint = Color.White,
                    )
                }
            }
        }

        if (controlsVisible && source.isNotBlank()) {
            VideoProgressBarMiuix(
                playback = playback,
                accent = accent,
                fullscreen = fullscreen,
                onToggleFullscreen = onToggleFullscreen,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/** 底部控制条（Miuix）：Slider + 时间 + 文字形式的全屏切换。 */
@Composable
private fun VideoProgressBarMiuix(
    playback: VideoPlaybackState,
    accent: Color,
    fullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val max = playback.duration.coerceAtLeast(1L)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                ),
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Slider(
            value = playback.position.coerceIn(0L, max).toFloat(),
            onValueChange = {
                playback.dragging = true
                playback.position = it.toLong()
            },
            onValueChangeFinished = {
                playback.seekTo(playback.position)
                playback.dragging = false
            },
            valueRange = 0f..max.toFloat(),
            colors = SliderDefaults.sliderColors(
                foregroundColor = accent,
                backgroundColor = accent.copy(alpha = 0.28f),
                thumbColor = accent,
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatVideoDuration((playback.position / 1000L).toInt()),
                color = Color.White,
                style = MiuixTheme.textStyles.footnote1,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "/",
                color = Color.White.copy(alpha = 0.6f),
                style = MiuixTheme.textStyles.footnote1,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = formatVideoDuration((playback.duration / 1000L).toInt()),
                color = Color.White.copy(alpha = 0.85f),
                style = MiuixTheme.textStyles.footnote1,
            )
            Spacer(Modifier.weight(1f))
            // Miuix 图标集没有 Fullscreen/FullscreenExit，用共享的自绘图标（VideoIcons.kt），
            // 与 Material 侧保持同一套视觉，不再退化成文字按钮。
            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier.size(40.dp),
                backgroundColor = Color.White.copy(alpha = 0.12f),
                cornerRadius = 20.dp,
            ) {
                MiuixIcon(
                    imageVector = if (fullscreen) FullscreenExitIcon else FullscreenIcon,
                    contentDescription = stringResource(
                        if (fullscreen) {
                            R.string.chat_video_exit_fullscreen
                        } else {
                            R.string.chat_video_fullscreen
                        },
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun VideoPlaceholderMiuix(thumbnailPath: String) {
    val bitmap = io.github.vahuaer.vahqq.ui.component.rememberLocalImage(
        thumbnailPath,
        maxDimension = 1024,
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = stringResource(R.string.chat_video_title),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            )
        }
        Text(
            text = stringResource(R.string.chat_video_missing),
            style = MiuixTheme.textStyles.body2,
            color = Color.White,
            modifier = Modifier.padding(24.dp),
        )
    }
}
