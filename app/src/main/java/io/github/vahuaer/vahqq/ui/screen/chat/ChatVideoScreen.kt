package io.github.vahuaer.vahqq.ui.screen.chat

import android.app.DownloadManager
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.content.ContentValues
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.ChatMessage
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

/**
 * 视频播放页：状态与播放引擎都在这里，渲染按 [UiMode] 分派给
 * [ChatVideoMaterial]（M3E 顶栏 + M3 Slider）或 [ChatVideoMiuix]（Miuix 悬浮顶栏 + Miuix Slider）。
 *
 * 交互（两套 UI 完全一致）：
 * - 顶栏与底部控制条共用 `controlsVisible`：点一下显示、再点隐藏、3 秒自动隐藏；
 * - 全屏时顶栏始终隐藏，控制条仍可点击显隐；返回键先退出全屏；
 * - 进度条吸附屏幕最底部，使用各自主题色。
 */
@Composable
fun ChatVideoScreen(
    videoPath: String,
    thumbnailPath: String,
    chatId: String,
    msgId: Long,
    elementId: Long,
    videoWidth: Int = 0,
    videoHeight: Int = 0,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var source by remember(videoPath) {
        mutableStateOf(videoPath.takeIf { it.isNotBlank() && File(it).isFile }.orEmpty())
    }
    var loading by remember(videoPath, chatId, msgId, elementId) { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }

    LaunchedEffect(videoPath, chatId, msgId, elementId) {
        if (source.isNotBlank()) return@LaunchedEffect
        if (chatId.isBlank() || elementId == 0L) return@LaunchedEffect
        loading = true
        val url = withContext(Dispatchers.IO) {
            AppDataSources.messageSource?.videoPlayUrl(chatId, msgId, elementId)
        }
        if (!url.isNullOrBlank()) source = url
        loading = false
    }
    LaunchedEffect(controlsVisible) {
        if (controlsVisible) {
            delay(3000)
            controlsVisible = false
        }
    }
    BackHandler(enabled = fullscreen) { fullscreen = false }

    val ratio = remember(videoWidth, videoHeight) {
        if (videoWidth > 0 && videoHeight > 0) {
            videoWidth.toFloat() / videoHeight
        } else {
            16f / 9f
        }
    }

    val playback = rememberVideoPlaybackState(source)
    val onToggleFullscreen: () -> Unit = {
        fullscreen = !fullscreen
        controlsVisible = true
    }
    val onToggleControls: () -> Unit = { controlsVisible = !controlsVisible }
    // 「用其他应用打开」：把这条视频交给系统里能播它的应用（相册/播放器/编辑器）。
    // 内置播放页自己就能播（见 VideoSurface），这个入口是"想用别的应用看/剪辑"时的出口。
    val onOpenExternal: () -> Unit = {
        val path = source
        android.util.Log.i("ModernQQ", "videoOpenExternal: tap path=${path.take(120)} isFile=${File(path).isFile}")
        val ok = runCatching {
            if (!File(path).isFile) return@runCatching false
            val opened = AppDataSources.messageSource?.openLocalFile(path) == true
            android.util.Log.i("ModernQQ", "videoOpenExternal: openLocalFile ok=$opened")
            opened
        }.getOrDefault(false)
        if (!ok) {
            Toast.makeText(context, R.string.chat_video_open_external_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val onSave: () -> Unit = {
        scope.launch {
            val message = withContext(Dispatchers.IO) {
                saveVideo(context = context, source = source)
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    when (io.github.vahuaer.vahqq.ui.LocalUiMode.current) {
        UiMode.Miuix -> ChatVideoMiuix(
            source = source,
            ratio = ratio,
            thumbnailPath = thumbnailPath,
            loading = loading,
            fullscreen = fullscreen,
            controlsVisible = controlsVisible,
            playback = playback,
            onBack = { navigator.pop() },
            onSave = onSave,
            onOpenExternal = onOpenExternal,
            onToggleFullscreen = onToggleFullscreen,
            onToggleControls = onToggleControls,
        )
        UiMode.Material -> ChatVideoMaterial(
            source = source,
            ratio = ratio,
            thumbnailPath = thumbnailPath,
            loading = loading,
            fullscreen = fullscreen,
            controlsVisible = controlsVisible,
            playback = playback,
            onBack = { navigator.pop() },
            onSave = onSave,
            onOpenExternal = onOpenExternal,
            onToggleFullscreen = onToggleFullscreen,
            onToggleControls = onToggleControls,
        )
    }
}

/**
 * 播放引擎状态：持 VideoView 与播放进度，两套 UI 只负责画控件、不重复实现轮询。
 * 播放态由 250ms 轮询刷新（拖动进度时暂停回写，避免抢滑块）。
 */
internal class VideoPlaybackState {
    var videoView by mutableStateOf<android.widget.VideoView?>(null)
    /** TextureView 渲染器里的 MediaPlayer（与 [videoView] 互斥）。 */
    var texturePlayer by mutableStateOf<android.media.MediaPlayer?>(null)
    var isPlaying by mutableStateOf(true)
    var buffering by mutableStateOf(true)
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var dragging by mutableStateOf(false)

    fun togglePlay() {
        val player = texturePlayer
        if (player != null) {
            runCatching {
                if (player.isPlaying) player.pause() else player.start()
            }
            isPlaying = runCatching { player.isPlaying }.getOrDefault(!isPlaying)
            return
        }
        val view = videoView
        if (view == null) {
            // 非 VideoView 渲染器（如 bitmap）：只翻转状态，由渲染器自己跟随 isPlaying 暂停/继续。
            isPlaying = !isPlaying
            return
        }
        if (view.isPlaying) {
            view.pause()
            isPlaying = false
        } else {
            view.start()
            isPlaying = true
        }
    }

    fun seekTo(ms: Long) {
        videoView?.seekTo(ms.toInt())
        texturePlayer?.seekTo(ms.toInt())
        position = ms
    }
}

@Composable
internal fun rememberVideoPlaybackState(source: String): VideoPlaybackState {
    val state = remember(source) { VideoPlaybackState() }
    DisposableEffect(source) {
        onDispose { state.videoView?.stopPlayback() }
    }
    LaunchedEffect(state) {
        while (true) {
            val view = state.videoView
            val player = state.texturePlayer
            when {
                view != null -> {
                    if (!state.dragging) {
                        state.position = view.currentPosition.toLong()
                        if (view.duration > 0) state.duration = view.duration.toLong()
                    }
                    state.isPlaying = view.isPlaying
                    state.buffering = state.duration <= 0L && !view.isPlaying
                }
                player != null -> {
                    if (!state.dragging) {
                        state.position = runCatching { player.currentPosition.toLong() }.getOrDefault(0L)
                        if (state.duration <= 0L) {
                            state.duration = runCatching { player.duration.toLong() }.getOrDefault(0L)
                        }
                    }
                    state.isPlaying = runCatching { player.isPlaying }.getOrDefault(state.isPlaying)
                }
                // bitmap 渲染器自己维护 position/isPlaying，这里什么都不做。
                else -> Unit
            }
            delay(250)
        }
    }
    return state
}

/**
 * 视频画面（两套 UI 共用）：按宽高比居中摆放，具体渲染交给 [VideoRenderer]。
 *
 * 注意：**不要**给 SurfaceView 的祖先加 clip()。SurfaceView 不支持裁剪/变换，
 * 父级一旦带 clip(RoundedCornerShape)，这一层会整块变黑（有声音没画面）。
 */
@Composable
internal fun VideoSurface(
    source: String,
    ratio: Float,
    fullscreen: Boolean,
    state: VideoPlaybackState,
    modifier: Modifier = Modifier,
) {
    val videoModifier = if (ratio >= 1f) {
        Modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
    } else {
        Modifier
            .fillMaxHeight()
            .aspectRatio(ratio)
    }
    VideoRenderer(
        source = source,
        ratio = ratio,
        fullscreen = fullscreen,
        playback = state,
        modifier = modifier.then(videoModifier),
    )
}

/** 保存视频：本地文件复制到相册；在线地址交给系统 DownloadManager 下载。 */
private fun saveVideo(context: android.content.Context, source: String): String {
    if (source.isBlank()) return context.getString(R.string.chat_video_save_failed)
    return runCatching {
        val file = File(source)
        if (file.isFile) {
            val name = "ModernQQ_${System.currentTimeMillis()}.${file.extension.ifBlank { "mp4" }}"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_MOVIES + "/ModernQQ",
                    )
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return context.getString(R.string.chat_video_save_failed)
                resolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { it.copyTo(out) }
                } ?: return context.getString(R.string.chat_video_save_failed)
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                context.getString(R.string.chat_video_saved)
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    "ModernQQ",
                ).apply { mkdirs() }
                file.copyTo(File(dir, name), overwrite = true)
                context.getString(R.string.chat_video_saved)
            }
        } else {
            val manager = context.getSystemService(DownloadManager::class.java)
            val request = DownloadManager.Request(Uri.parse(source)).apply {
                setTitle("ModernQQ 视频")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_MOVIES,
                    "ModernQQ/ModernQQ_${System.currentTimeMillis()}.mp4",
                )
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
            }
            manager.enqueue(request)
            context.getString(R.string.chat_video_downloading)
        }
    }.getOrDefault(context.getString(R.string.chat_video_save_failed))
}

/**
 * 视频气泡缩略图兜底：优先用消息自带的 [ChatMessage.videoThumbPath]；
 * 缺失/文件不存在但 [ChatMessage.videoPath] 是本地可读文件时，用 MediaMetadataRetriever
 * 抽首帧写入 cache（videoFrame_<msgId>_<hash>.jpg），返回可用缩略图路径。
 *
 * 抽帧是阻塞 IO：放在 LaunchedEffect + Dispatchers.IO 异步执行，不在组合期同步做。
 * 无可用来源时返回 null（气泡显示黑底播放按钮占位）。
 */
@Composable
internal fun rememberVideoThumbnailPath(message: ChatMessage): String? {
    val context = LocalContext.current
    val direct = message.videoThumbPath?.takeIf { it.isNotBlank() && File(it).isFile }
    var extracted by remember(message.id, message.videoPath, direct) {
        mutableStateOf<String?>(null)
    }
    LaunchedEffect(message.id, message.videoPath, direct) {
        if (direct != null || extracted != null) return@LaunchedEffect
        val localVideo = message.videoPath
            ?.takeIf { it.isNotBlank() && File(it).isFile }
            ?: return@LaunchedEffect
        extracted = withContext(Dispatchers.IO) {
            probePickedVideo(
                context = context,
                videoPath = localVideo,
                thumbFileName = "videoFrame_${message.chatRecordMsgId}_${localVideo.hashCode()}.jpg",
            )?.thumbnailPath
        }
    }
    return direct ?: extracted
}

/** 与 bridge 日志一致的 tag，便于真机过滤视频探测链路。 */
private const val VIDEO_PROBE_TAG = "ModernQQ"

/** 视频文件探测结果：时长 / 显示宽高（已处理 90°/270° 旋转）/ 首帧缩略图。 */
internal data class PickedVideoProbe(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val thumbnailPath: String?,
)

/** MediaMetadataRetriever 会话：同时持有可选的 fd 输入流，close 时一起释放。 */
private class RetrieverSession(
    val retriever: MediaMetadataRetriever,
    private val source: java.io.Closeable? = null,
) : java.io.Closeable {
    override fun close() {
        runCatching { retriever.release() }
        runCatching { source?.close() }
    }
}

/**
 * 打开 MediaMetadataRetriever：先直接路径，失败再试 context+Uri，再试 FileDescriptor
 * （部分机型上相册 provider 拷出的缓存 mp4 只有 fd 方式能读）。每次尝试/失败都打日志。
 */
private fun openVideoRetriever(
    context: android.content.Context,
    file: File,
): RetrieverSession? {
    val byPath = MediaMetadataRetriever()
    val pathOk = runCatching { byPath.setDataSource(file.absolutePath) }
        .onFailure { Log.w(VIDEO_PROBE_TAG, "probe: setDataSource(path) failed: ${file.absolutePath}", it) }
        .isSuccess
    Log.i(VIDEO_PROBE_TAG, "probe: setDataSource(path) ok=$pathOk path=${file.absolutePath}")
    if (pathOk) return RetrieverSession(byPath)
    runCatching { byPath.release() }

    val viaUri = MediaMetadataRetriever()
    val uri = Uri.fromFile(file)
    val uriOk = runCatching { viaUri.setDataSource(context, uri) }
        .onFailure { Log.w(VIDEO_PROBE_TAG, "probe: setDataSource(uri) failed: $uri", it) }
        .isSuccess
    Log.i(VIDEO_PROBE_TAG, "probe: setDataSource(uri) ok=$uriOk uri=$uri")
    if (uriOk) return RetrieverSession(viaUri)
    runCatching { viaUri.release() }

    return runCatching {
        val stream = FileInputStream(file)
        val byFd = MediaMetadataRetriever()
        try {
            byFd.setDataSource(stream.fd)
        } catch (t: Throwable) {
            // setDataSource 失败时释放已创建的资源，避免 fd/流泄漏。
            runCatching { byFd.release() }
            runCatching { stream.close() }
            throw t
        }
        Log.i(VIDEO_PROBE_TAG, "probe: setDataSource(fd) ok=true")
        RetrieverSession(byFd, stream)
    }.onFailure {
        Log.w(VIDEO_PROBE_TAG, "probe: setDataSource(fd) failed: ${file.absolutePath}", it)
    }.getOrNull()
}

private fun MediaMetadataRetriever.metaLong(key: Int): Long =
    extractMetadata(key)?.toLongOrNull() ?: 0L

private fun MediaMetadataRetriever.metaInt(key: Int): Int =
    extractMetadata(key)?.toIntOrNull() ?: 0

/**
 * MediaExtractor 兜底：读视频轨 MediaFormat 的宽高；duration 先取 KEY_DURATION，
 * 缺失时用 sampleTime 逐帧估算（有 20000 帧上限保护）。失败返回 null。
 */
private fun probeByMediaExtractor(file: File): PickedVideoProbe? = runCatching {
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(file.absolutePath)
        var width = 0
        var height = 0
        var rotation = 0
        var durationUs = 0L
        for (index in 0 until extractor.trackCount) {
            val format = runCatching { extractor.getTrackFormat(index) }.getOrNull() ?: continue
            val mime = runCatching { format.getString(MediaFormat.KEY_MIME) }.getOrNull().orEmpty()
            if (!mime.startsWith("video/")) continue
            width = runCatching { format.getInteger(MediaFormat.KEY_WIDTH) }.getOrNull() ?: 0
            height = runCatching { format.getInteger(MediaFormat.KEY_HEIGHT) }.getOrNull() ?: 0
            rotation = runCatching { format.getInteger(MediaFormat.KEY_ROTATION) }.getOrNull() ?: 0
            durationUs = runCatching { format.getLong(MediaFormat.KEY_DURATION) }.getOrNull() ?: 0L
            if (durationUs <= 0L) {
                // 部分容器轨道 format 不带 duration：逐帧 sampleTime 估算（有上限保护）。
                runCatching { extractor.selectTrack(index) }
                var lastTimeUs = 0L
                var samples = 0
                while (samples < 20000) {
                    val timeUs = extractor.getSampleTime()
                    if (timeUs < 0L) break
                    lastTimeUs = timeUs
                    if (!extractor.advance()) break
                    samples++
                }
                runCatching { extractor.unselectTrack(index) }
                durationUs = lastTimeUs
            }
            Log.i(
                VIDEO_PROBE_TAG,
                "probe extractor: mime=$mime w=$width h=$height rotation=$rotation durUs=$durationUs",
            )
            break
        }
        if (rotation == 90 || rotation == 270) {
            val swap = width
            width = height
            height = swap
        }
        PickedVideoProbe(
            durationMs = (durationUs / 1000L).coerceAtLeast(0L),
            width = width.coerceAtLeast(0),
            height = height.coerceAtLeast(0),
            thumbnailPath = null,
        )
    } finally {
        runCatching { extractor.release() }
    }
}.onFailure {
    Log.w(VIDEO_PROBE_TAG, "probe extractor failed: ${file.absolutePath}", it)
}.getOrNull()

/** 抽首帧并压 JPEG 到 cacheDir/video_thumbs，失败返回 null。 */
private fun extractFirstFrame(
    context: android.content.Context,
    retriever: MediaMetadataRetriever,
    thumbFileName: String,
): String? {
    val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        ?: return null
    val dir = File(context.cacheDir, "video_thumbs").apply { mkdirs() }
    val target = File(dir, thumbFileName)
    if (!target.isFile || target.length() <= 0L) {
        target.outputStream().use { output ->
            frame.compress(Bitmap.CompressFormat.JPEG, 80, output)
        }
    }
    frame.recycle()
    return target.takeIf { it.isFile && it.length() > 0L }?.absolutePath
}

/**
 * 视频文件探测（best-effort，供相册发送与气泡缩略图兜底复用）：
 * - 先 MediaMetadataRetriever，数据源依次尝试 path → context+Uri → FileDescriptor；
 * - 时长/宽高 key 读不到时用 MediaExtractor 视频轨 MediaFormat 兜底（含 sampleTime 估时长）；
 * - 90°/270° 旋转交换宽高；首帧失败 thumbnailPath=null；
 * - 全程打 [VIDEO_PROBE_TAG] 日志；只要文件可读就返回结果（可能全 0），null 仅表示文件不可读。
 * 阻塞 IO，调用方需在 Dispatchers.IO 执行。
 */
internal fun probePickedVideo(
    context: android.content.Context,
    videoPath: String,
    thumbFileName: String,
): PickedVideoProbe? {
    val file = File(videoPath)
    Log.i(
        VIDEO_PROBE_TAG,
        "probe start: path=$videoPath exists=${file.isFile} size=${file.length()}",
    )
    if (!file.isFile || file.length() <= 0L) {
        Log.w(VIDEO_PROBE_TAG, "probe: file missing/empty path=$videoPath")
        return null
    }
    var durationMs = 0L
    var width = 0
    var height = 0
    var rotation = 0
    var thumbnailPath: String? = null

    val session = openVideoRetriever(context, file)
    if (session != null) {
        try {
            val retriever = session.retriever
            durationMs = retriever.metaLong(MediaMetadataRetriever.METADATA_KEY_DURATION)
            width = retriever.metaInt(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            height = retriever.metaInt(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            rotation = retriever.metaInt(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            Log.i(
                VIDEO_PROBE_TAG,
                "probe retriever: durMs=$durationMs w=$width h=$height rotation=$rotation",
            )
            thumbnailPath = runCatching { extractFirstFrame(context, retriever, thumbFileName) }
                .onFailure { Log.w(VIDEO_PROBE_TAG, "probe: extract frame failed", it) }
                .getOrNull()
            Log.i(VIDEO_PROBE_TAG, "probe retriever: thumb=$thumbnailPath")
        } finally {
            runCatching { session.close() }
        }
    }

    if (durationMs <= 0L || width <= 0 || height <= 0) {
        val fallback = probeByMediaExtractor(file)
        if (fallback != null) {
            if (durationMs <= 0L) durationMs = fallback.durationMs
            if (width <= 0 || height <= 0) {
                width = fallback.width
                height = fallback.height
            }
            Log.i(
                VIDEO_PROBE_TAG,
                "probe fallback(extractor): durMs=$durationMs w=$width h=$height",
            )
        }
    }
    if (rotation == 90 || rotation == 270) {
        val swap = width
        width = height
        height = swap
    }
    Log.i(
        VIDEO_PROBE_TAG,
        "probe done: durMs=$durationMs w=$width h=$height thumb=$thumbnailPath",
    )
    return PickedVideoProbe(
        durationMs = durationMs.coerceAtLeast(0L),
        width = width.coerceAtLeast(0),
        height = height.coerceAtLeast(0),
        thumbnailPath = thumbnailPath,
    )
}
