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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.vahuaer.vahqq.R

/**
 * 视频播放页 — M3E 渲染：透明 [TopAppBar]（返回 / 「视频」/ 下载）、圆形播放暂停按钮、
 * Slider 进度条与全屏切换。交互状态全部由 [ChatVideoScreen] 提供。
 */
@Composable
internal fun ChatVideoMaterial(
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
    val accent = MaterialTheme.colorScheme.primary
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
                    CircularProgressIndicator(
                        color = accent,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(38.dp),
                    )
                } else if (controlsVisible) {
                    IconButton(
                        onClick = { playback.togglePlay() },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f)),
                    ) {
                        Icon(
                            imageVector = if (playback.isPlaying) {
                                Icons.Filled.Pause
                            } else {
                                Icons.Filled.PlayArrow
                            },
                            contentDescription = stringResource(R.string.chat_video_title),
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            }
            loading -> CircularProgressIndicator(
                color = accent,
                modifier = Modifier.align(Alignment.Center),
            )
            else -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                VideoPlaceholderMaterial(thumbnailPath = thumbnailPath)
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && !fullscreen,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.66f), Color.Transparent),
                        ),
                    )
                    .statusBarsPadding(),
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.chat_video_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.chat_detail_back),
                                tint = Color.White,
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenExternal) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.chat_video_open_external),
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(onClick = onSave) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = stringResource(R.string.chat_video_save),
                                tint = Color.White,
                            )
                        }
                    },
                    colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                    ),
                    windowInsets = WindowInsets(0),
                )
            }
        }

        if (controlsVisible && source.isNotBlank()) {
            VideoProgressBarMaterial(
                playback = playback,
                accent = accent,
                fullscreen = fullscreen,
                onToggleFullscreen = onToggleFullscreen,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/** 底部控制条：进度条 + 时间 + 全屏按钮，吸附屏幕最底部。 */
@Composable
private fun VideoProgressBarMaterial(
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = accent.copy(alpha = 0.28f),
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatVideoDuration((playback.position / 1000L).toInt()),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "/",
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = formatVideoDuration((playback.duration / 1000L).toInt()),
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    // 与 Miuix 侧共用同一份自绘图标（VideoIcons.kt），两套 UI 视觉一致。
                    imageVector = if (fullscreen) FullscreenExitIcon else FullscreenIcon,
                    contentDescription = stringResource(R.string.chat_video_fullscreen),
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun VideoPlaceholderMaterial(thumbnailPath: String) {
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
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            modifier = Modifier.padding(24.dp),
        )
    }
}
