package io.github.vahuaer.vahqq.ui.screen.chat

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.TextureView
import android.view.View
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 视频画面的几种渲染实现，用来在同一台机器上对比「覆盖层里到底哪种能出画面」。
 *
 * 用 `adb shell settings put global modernqq_video_renderer <mode>` 切换，改完重进播放页即可：
 * - `videoview`（默认）：VideoView（SurfaceView）+ PixelFormat.OPAQUE
 * - `videoview_z`：VideoView + `setZOrderMediaOverlay(true)`
 * - `surface_on_top`：VideoView + `setZOrderOnTop(true)`
 * - `texture`：TextureView + `MediaPlayer.setSurface`
 * - `bitmap`：完全不碰 surface，`MediaMetadataRetriever` 逐帧取 Bitmap 交给 Compose 画（一定能显示，代价是 CPU）
 *
 * 排查完可以只保留一种：把 [currentVideoRendererMode] 的读取换成常量即可。
 */
internal enum class VideoRendererMode(val key: String) {
    VIDEO_VIEW("videoview"),
    VIDEO_VIEW_MEDIA_OVERLAY("videoview_z"),
    SURFACE_ON_TOP("surface_on_top"),
    TEXTURE("texture"),
    BITMAP("bitmap"),
    ;

    companion object {
        /**
         * 默认用 TEXTURE：真机对比下来只有 TEXTURE / SURFACE_ON_TOP / BITMAP 三种能出画面，
         * 其中 SURFACE_ON_TOP 会盖住我们自己的控件（返回/进度条），BITMAP 只有 10fps 且吃 CPU，
         * 所以默认取 TEXTURE。
         */
        fun from(key: String?): VideoRendererMode =
            entries.firstOrNull { it.key == key } ?: TEXTURE
    }
}

private const val SETTING_KEY = "modernqq_video_renderer"
private const val TAG = "ModernQQ"

/** 读 `Settings.Global` 里的渲染器开关（adb 可直接改，不需要重编译）。 */
internal fun currentVideoRendererMode(context: android.content.Context): VideoRendererMode {
    val raw = runCatching {
        Settings.Global.getString(context.contentResolver, SETTING_KEY)
    }.getOrNull()
    return VideoRendererMode.from(raw)
}

/**
 * 按当前开关渲染视频画面。所有分支都按同一个宽高比摆放，外部只需给 [modifier]。
 */
@Composable
internal fun VideoRenderer(
    source: String,
    ratio: Float,
    fullscreen: Boolean,
    playback: VideoPlaybackState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mode = remember(source) { currentVideoRendererMode(context) }
    Box(modifier = modifier.background(Color.Black)) {
        when (mode) {
            VideoRendererMode.BITMAP -> BitmapVideoSurface(source, ratio, playback, fullscreen)
            else -> SurfaceVideoSurface(source, mode, playback)
        }
    }
}

/** Surface / Texture 三种实现（VideoView 家族两种 + TextureView 一种）。 */
@Composable
private fun SurfaceVideoSurface(
    source: String,
    mode: VideoRendererMode,
    playback: VideoPlaybackState,
) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            when (mode) {
                VideoRendererMode.TEXTURE -> buildTextureVideo(ctx, source, playback)
                else -> buildVideoView(ctx, source, playback, mode)
            }
        },
    )
}

private fun buildVideoView(
    ctx: android.content.Context,
    source: String,
    playback: VideoPlaybackState,
    mode: VideoRendererMode,
): VideoView = VideoView(ctx).apply {
    // SurfaceView 会在窗口上打洞，首帧之前洞里透出的是底下的 QQ 聊天页；OPAQUE 把洞填黑。
    holder.setFormat(android.graphics.PixelFormat.OPAQUE)
    when (mode) {
        VideoRendererMode.VIDEO_VIEW_MEDIA_OVERLAY -> holder.setSizeFromLayout()
        else -> Unit
    }
    setBackgroundColor(android.graphics.Color.BLACK)
    val local = java.io.File(source)
    if (local.isFile) {
        setVideoURI(android.net.Uri.fromFile(local))
    } else {
        setVideoPath(source)
    }
    postDelayed({
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        Log.i(TAG, "videoPlayback: [$mode] ${width}x$height at=${loc[0]},${loc[1]}")
    }, 1200)
    when (mode) {
        VideoRendererMode.VIDEO_VIEW_MEDIA_OVERLAY -> {
            // 让这一层盖在宿主窗口内容之上，而不是被窗口挡住。
            holder.setFormat(android.graphics.PixelFormat.TRANSLUCENT)
            setZOrderMediaOverlay(true)
        }
        VideoRendererMode.SURFACE_ON_TOP -> {
            holder.setFormat(android.graphics.PixelFormat.TRANSLUCENT)
            setZOrderOnTop(true)
        }
        else -> Unit
    }
    setOnPreparedListener { mp ->
        playback.duration = mp.duration.toLong()
        start()
    }
    setOnInfoListener { _, what, _ ->
        if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
            Log.i(TAG, "videoPlayback: [$mode] first frame rendered")
            playback.buffering = false
        }
        false
    }
    setOnCompletionListener { playback.isPlaying = false }
    setOnErrorListener { _, _, _ ->
        playback.buffering = false
        true
    }
    playback.videoView = this
}

private fun buildTextureVideo(
    ctx: android.content.Context,
    source: String,
    playback: VideoPlaybackState,
): View {
    val texture = TextureView(ctx)
    texture.isOpaque = true
    var player: MediaPlayer? = null
    texture.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
            Log.i(TAG, "videoPlayback: [texture] surface available ${width}x$height")
            runCatching {
                player = MediaPlayer().apply {
                    setDataSource(source)
                    setSurface(android.view.Surface(st))
                    setOnPreparedListener { mp ->
                        Log.i(TAG, "videoPlayback: [texture] prepared ${mp.videoWidth}x${mp.videoHeight}")
                        playback.duration = mp.duration.toLong()
                        playback.buffering = false
                        mp.start()
                    }
                    setOnCompletionListener { playback.isPlaying = false }
                    prepareAsync()
                    playback.texturePlayer = this
                }
            }.onFailure { Log.w(TAG, "videoPlayback: [texture] failed ${it.message}") }
        }

        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = Unit
        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
            runCatching { player?.release() }
            if (playback.texturePlayer === player) playback.texturePlayer = null
            player = null
            return true
        }

        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
    }
    return texture
}

/**
 * 完全不碰 surface 的兜底实现：`MediaMetadataRetriever` 逐帧取 Bitmap 让 Compose 自己画。
 * 帧率刻意压低（[BITMAP_FPS]），因为每次 getScaledFrameAtTime 都要解一次关键帧区间。
 */
private const val BITMAP_FPS = 10

@Composable
private fun BitmapVideoSurface(
    source: String,
    ratio: Float,
    playback: VideoPlaybackState,
    fullscreen: Boolean,
) {
    val context = LocalContext.current
    var frame by remember(source) { mutableStateOf<Bitmap?>(null) }
    var durationMs by remember(source) { mutableStateOf(0L) }

    DisposableEffect(source) {
        val retriever = runCatching { MediaMetadataRetriever().apply { setDataSource(source) } }.getOrNull()
        durationMs = retriever?.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
        playback.duration = durationMs
        playback.buffering = false
        Log.i(TAG, "videoPlayback: [bitmap] opened dur=$durationMs")
        onDispose { runCatching { retriever?.release() } }
    }

    LaunchedEffect(source) {
        val retriever = runCatching { MediaMetadataRetriever().apply { setDataSource(source) } }.getOrNull()
        if (retriever == null) return@LaunchedEffect
        var positionMs = 0L
        while (true) {
            if (!playback.isPlaying) {
                delay(100)
                positionMs = playback.position.takeIf { playback.dragging } ?: positionMs
                continue
            }
            if (playback.dragging) {
                positionMs = playback.position
            }
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    retriever.getFrameAtTime(positionMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
                }.getOrNull()
            }
            if (bitmap != null) {
                frame = bitmap
                playback.position = positionMs
                if (durationMs > 0 && positionMs >= durationMs - 50) {
                    playback.isPlaying = false
                    positionMs = 0
                }
            }
            if (playback.isPlaying && !playback.dragging) positionMs += (1000 / BITMAP_FPS)
            delay(1000L / BITMAP_FPS)
        }
    }

    val bitmap = frame
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Box(Modifier.fillMaxSize().background(Color.Black))
    }
}
