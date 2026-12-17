package io.github.vahuaer.vahqq.ui.screen.chat

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.ChatMessageType
import io.github.vahuaer.vahqq.data.model.ChatPartKind
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.component.AnimatedOrStaticImage
import io.github.vahuaer.vahqq.ui.component.rememberLocalImage
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator
import io.github.vahuaer.vahqq.ui.navigation3.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 查看器底图（不缩放时显示）：最长边最多解码到 2560px，兼顾清晰度与显存。 */
private const val ViewerBaseMaxSide = 2560

/** 查看器单页原图请求序号：页面滑走/退出时用唯一 requestId 取消在途轮询与 HTTP 下载。 */
private val imageViewerRequestSeq = java.util.concurrent.atomic.AtomicLong(0L)

/** 放大后区域解码的像素上限（再大就继续按 2 的幂降采样，避免 OOM）。 */
private const val ViewerRegionMaxPixels = 24_000_000L

/** 聊天图片/视频查看器的一项（当前会话内所有可左右切换的图片与视频）。 */
internal data class ChatGalleryImage(
    val imagePath: String,
    val chatId: String,
    val msgId: Long,
    val elementId: Long,
    val width: Int = 0,
    val height: Int = 0,
    /** true=视频（imagePath 为视频封面缩略图，videoPath 为视频文件路径）。 */
    val isVideo: Boolean = false,
    val videoPath: String = "",
)

/** 当前会话的图片列表快照：聊天页加载完消息后写入，查看器读取用于左右滑动 / 九宫格。 */
internal object ChatImageGallery {
    private const val MAX_CHATS = 12
    private val galleries = object : LinkedHashMap<String, List<ChatGalleryImage>>(8, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, List<ChatGalleryImage>>,
        ): Boolean = size > MAX_CHATS
    }

    @Synchronized
    fun update(chatId: String, images: List<ChatGalleryImage>) {
        if (chatId.isBlank() || images.isEmpty()) return
        galleries[chatId] = images
    }

    @Synchronized
    fun get(chatId: String): List<ChatGalleryImage> =
        if (chatId.isBlank()) emptyList() else galleries[chatId].orEmpty()
}

private fun ChatGalleryImage.matches(path: String, msgId: Long, elementId: Long): Boolean {
    if (msgId != 0L && this.msgId == msgId && (elementId == 0L || this.elementId == elementId)) {
        return true
    }
    return imagePath == path
}

/**
 * 图片详情页：状态、手势与保存逻辑都在这里，渲染按 [UiMode] 分派给
 * [ChatImageMaterial]（M3E 悬浮顶栏）或 [ChatImageMiuix]（Miuix 悬浮顶栏）。
 *
 * - 同一会话的图片放进 [HorizontalPager]，未放大时可左右滑动切换上一张/下一张；
 * - 顶栏「聊天图片」按钮打开当前会话所有图片的九宫格列表，点选直接跳到对应图片；
 * - 超长/超宽图：底图按最长边 2560px 解码用于完整显示；放大后（scale>1）用
 *   [BitmapRegionDecoder] 按可见区域以原始像素密度重新解码绘制，放大依旧清晰；
 * - 双指缩放 / 拖动、双击放大（再次双击还原）、单击显隐顶栏；放大时禁用翻页手势。
 */
@Composable
fun ChatImageScreen(
    imagePath: String,
    chatId: String = "",
    msgId: Long = 0L,
    elementId: Long = 0L,
    isVideo: Boolean = false,
    videoPath: String = "",
    videoWidth: Int = 0,
    videoHeight: Int = 0,
) {
    val navigator = LocalNavigator.current
    var galleryItems by remember(imagePath, chatId, msgId, elementId, isVideo, videoPath) {
        val base = ChatImageGallery.get(chatId).toMutableList()
        val existingIndex = base.indexOfFirst { it.matches(imagePath, msgId, elementId) }
        if (existingIndex >= 0 && isVideo) {
            // 从视频气泡直接进入：快照里的视频封面可能是空的，用气泡已抽帧的缩略图/本地视频路径补齐。
            val existing = base[existingIndex]
            if (existing.isVideo && existing.imagePath.isBlank() && imagePath.isNotBlank()) {
                base[existingIndex] = existing.copy(imagePath = imagePath)
            }
        } else if (existingIndex < 0) {
            val current = ChatGalleryImage(
                imagePath = imagePath,
                chatId = chatId,
                msgId = msgId,
                elementId = elementId,
                width = videoWidth,
                height = videoHeight,
                isVideo = isVideo,
                videoPath = videoPath,
            )
            if (base.isEmpty()) base.add(current) else base.add(0, current)
        }
        mutableStateOf(base.toList())
    }
    val initialIndex = remember(imagePath, chatId, msgId, elementId, isVideo, videoPath) {
        galleryItems.indexOfFirst { it.matches(imagePath, msgId, elementId) }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { galleryItems.size },
    )
    val scope = rememberCoroutineScope()
    var chromeVisible by remember { mutableStateOf(true) }
    var showGallery by remember { mutableStateOf(false) }
    var currentScale by remember { mutableFloatStateOf(1f) }

    // 进入查看器登记会话；退出页面/销毁时立即结束会话（停止历史扫描、断开在途 HTTP 下载、停止轮询），
    // 避免离开查看器后仍继续跑后台流量。
    DisposableEffect(chatId) {
        val source = AppDataSources.messageSource
        if (chatId.isNotBlank() && source != null) {
            runCatching { source.beginImageViewerSession(chatId) }
        }
        onDispose {
            if (chatId.isNotBlank() && source != null) {
                runCatching { source.endImageViewerSession(chatId) }
            }
        }
    }

    // 加载该会话完整历史图片（聊天页当前只加载了最近几十条）；结果合并到相册并保持当前查看的图片不变。
    // 历史扫描只读消息记录，不触发内核媒体批量下载；退出页面会被 endImageViewerSession 立即取消。
    LaunchedEffect(chatId) {
        if (chatId.isBlank()) return@LaunchedEffect
        val source = AppDataSources.messageSource ?: return@LaunchedEffect
        val history = withContext(Dispatchers.IO) {
            runCatching { source.loadAllChatImages(chatId) }.getOrNull()
        }.orEmpty()
        if (history.isEmpty()) return@LaunchedEffect
        val older = ArrayList<ChatGalleryImage>()
        history.forEach { message ->
            when (message.type) {
                ChatMessageType.IMAGE -> if (!message.isEmojiImage) {
                    older.add(
                        ChatGalleryImage(
                            imagePath = message.imagePath.orEmpty(),
                            chatId = chatId,
                            msgId = message.msgId,
                            elementId = message.elementId,
                            width = message.imageWidth,
                            height = message.imageHeight,
                        ),
                    )
                }
                ChatMessageType.VIDEO -> {
                    older.add(
                        ChatGalleryImage(
                            imagePath = message.videoThumbPath.orEmpty(),
                            chatId = chatId,
                            msgId = message.msgId,
                            elementId = message.elementId,
                            width = message.imageWidth,
                            height = message.imageHeight,
                            isVideo = true,
                            videoPath = message.videoPath.orEmpty(),
                        ),
                    )
                }
                else -> Unit
            }
            message.parts.forEach { part ->
                if (part.kind == ChatPartKind.IMAGE && !part.emojiImage) {
                    older.add(
                        ChatGalleryImage(
                            imagePath = part.imagePath.orEmpty(),
                            chatId = chatId,
                            msgId = message.msgId,
                            elementId = part.elementId,
                            width = part.imageWidth,
                            height = part.imageHeight,
                        ),
                    )
                }
            }
        }
        if (older.isEmpty()) return@LaunchedEffect
        val current = galleryItems.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
        fun keyOf(item: ChatGalleryImage): String = when {
            item.msgId != 0L -> (if (item.isVideo) "v:" else "i:") + "${item.msgId}:${item.elementId}"
            else -> "path:${item.imagePath}"
        }
        val merged = ArrayList<ChatGalleryImage>()
        val seen = HashSet<String>()
        // 按时间升序：loadAllChatImages 返回全量（含当前页）升序列表，旧快照里可能还有刚发送/本地消息，补在末尾后统一排序。
        (older + galleryItems).forEach { item ->
            if (seen.add(keyOf(item))) merged.add(item)
        }
        if (merged.size == galleryItems.size) return@LaunchedEffect
        val targetIndex = merged.indexOfFirst {
            it.matches(current.imagePath, current.msgId, current.elementId)
        }.coerceAtLeast(0)
        galleryItems = merged
        ChatImageGallery.update(chatId, merged)
        // 列表前置了更早的图片，页码会变化：等 Pager 感知到新的 pageCount 后滚回当前图片。
        snapshotFlow { pagerState.pageCount }.first { it == merged.size }
        pagerState.scrollToPage(targetIndex)
    }

    LaunchedEffect(pagerState.currentPage) {
        chromeVisible = true
        currentScale = 1f
    }
    LaunchedEffect(chromeVisible, showGallery, pagerState.currentPage) {
        if (chromeVisible && !showGallery) {
            delay(3000)
            chromeVisible = false
        }
    }

    // 九宫格打开时系统返回先关九宫格，不退出图片查看页。
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = showGallery,
        onBackCompleted = { showGallery = false },
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !showGallery && currentScale <= 1.02f,
            beyondViewportPageCount = 1,
        ) { page ->
            val item = galleryItems[page]
            val isCurrent = page == pagerState.currentPage
            if (item.isVideo) {
                ChatGalleryVideoPage(
                    item = item,
                    chromeVisible = chromeVisible && isCurrent,
                    onTap = { if (isCurrent) chromeVisible = !chromeVisible },
                    onBack = { navigator.pop() },
                    onOpenGallery = { showGallery = true },
                    onPlay = {
                        navigator.push(
                            Route.ChatVideo(
                                videoPath = item.videoPath,
                                thumbnailPath = item.imagePath,
                                chatId = item.chatId,
                                msgId = item.msgId,
                                elementId = item.elementId,
                                videoWidth = item.width,
                                videoHeight = item.height,
                            ),
                        )
                    },
                )
            } else {
                ChatImagePage(
                    item = item,
                    isCurrent = isCurrent,
                    chromeVisible = chromeVisible && isCurrent,
                    onTap = { if (isCurrent) chromeVisible = !chromeVisible },
                    onBack = { navigator.pop() },
                    onOpenGallery = { showGallery = true },
                    onZoomChanged = { scale -> if (isCurrent) currentScale = scale },
                )
            }
        }
        if (showGallery) {
            ChatImageGalleryOverlay(
                items = galleryItems,
                currentIndex = pagerState.currentPage,
                onClose = { showGallery = false },
                onSelect = { index ->
                    showGallery = false
                    val item = galleryItems.getOrNull(index)
                    if (item?.isVideo == true) {
                        navigator.push(
                            Route.ChatVideo(
                                videoPath = item.videoPath,
                                thumbnailPath = item.imagePath,
                                chatId = item.chatId,
                                msgId = item.msgId,
                                elementId = item.elementId,
                                videoWidth = item.width,
                                videoHeight = item.height,
                            ),
                        )
                    } else {
                        scope.launch { pagerState.scrollToPage(index) }
                    }
                },
            )
        }
    }
}

@Composable
private fun ChatImagePage(
    item: ChatGalleryImage,
    isCurrent: Boolean,
    chromeVisible: Boolean,
    onTap: () -> Unit,
    onBack: () -> Unit,
    onOpenGallery: () -> Unit,
    onZoomChanged: (Float) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val key = "${item.chatId}:${item.msgId}:${item.elementId}:${item.imagePath}"

    var scale by remember(key) { mutableFloatStateOf(1f) }
    var offset by remember(key) { mutableStateOf(Offset.Zero) }
    var saving by remember(key) { mutableStateOf(false) }
    var viewportSize by remember(key) { mutableStateOf(IntSize.Zero) }

    var originalPath by remember(key) { mutableStateOf<String?>(null) }
    var originalLoading by remember(key) { mutableStateOf(false) }
    var animatedOriginalPath by remember(key) { mutableStateOf<String?>(null) }
    var baseBitmap by remember(key) { mutableStateOf<ImageBitmap?>(null) }
    var imageWidth by remember(key) { mutableIntStateOf(item.width) }
    var imageHeight by remember(key) { mutableIntStateOf(item.height) }
    var regionBitmap by remember(key) { mutableStateOf<ImageBitmap?>(null) }
    var regionRect by remember(key) { mutableStateOf<IntRect?>(null) }
    var regionDecoder by remember(key) { mutableStateOf<BitmapRegionDecoder?>(null) }

    // 宿主 + 有 msgId/elementId 且为当前页时后台拉原图；失败静默保持缩略图。
    // 仅当前页触发（HorizontalPager 会预组合相邻页，避免滑动时批量下载）；
    // 页面滑走/切换/退出时 DisposableEffect 立即取消该请求，停止后台流量。
    val originalRequestId = remember(key, isCurrent) {
        if (isCurrent) imageViewerRequestSeq.incrementAndGet() else 0L
    }
    DisposableEffect(key, isCurrent, originalRequestId) {
        onDispose {
            if (originalRequestId != 0L) {
                runCatching {
                    AppDataSources.messageSource?.cancelChatImageViewerRequest(originalRequestId)
                }
            }
        }
    }
    LaunchedEffect(key, isCurrent, originalRequestId) {
        if (!isCurrent || originalRequestId == 0L) {
            originalLoading = false
            return@LaunchedEffect
        }
        if (AppDataSources.messageSource == null) return@LaunchedEffect
        if (item.chatId.isBlank() || item.msgId == 0L || item.elementId == 0L) return@LaunchedEffect
        originalLoading = true
        try {
            val loadedPath = withContext(Dispatchers.IO) {
                runCatching {
                    AppDataSources.messageSource?.loadChatImageOriginalCancellable(
                        item.chatId,
                        item.msgId,
                        item.elementId,
                        originalRequestId,
                    )
                }.getOrNull()
            }
            if (!loadedPath.isNullOrBlank() && File(loadedPath).isFile) {
                if (withContext(Dispatchers.IO) { isAnimatedImageFile(loadedPath) }) {
                    animatedOriginalPath = loadedPath
                }
                originalPath = loadedPath
            }
        } finally {
            originalLoading = false
        }
    }

    val displayPath = originalPath ?: item.imagePath

    // 解码底图 + 打开区域解码器（仅静态图；动图继续走 AnimatedOrStaticImage）。
    LaunchedEffect(displayPath, animatedOriginalPath) {
        val path = displayPath
        if (path.isBlank() || animatedOriginalPath != null) return@LaunchedEffect
        val prepared = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                val w = bounds.outWidth.takeIf { it > 0 } ?: item.width
                val h = bounds.outHeight.takeIf { it > 0 } ?: item.height
                val options = BitmapFactory.Options().apply {
                    inSampleSize = baseSampleSize(w, h, ViewerBaseMaxSide)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val bmp = runCatching { BitmapFactory.decodeFile(path, options) }.getOrNull()
                val decoder = if (originalPath == path) {
                    runCatching { BitmapRegionDecoder.newInstance(path, false) }.getOrNull()
                } else {
                    null
                }
                Triple(bmp, w to h, decoder)
            }.getOrNull()
        }
        if (prepared != null) {
            if (prepared.second.first > 0 && prepared.second.second > 0) {
                imageWidth = prepared.second.first
                imageHeight = prepared.second.second
            }
            baseBitmap = prepared.first?.asImageBitmap()
            regionDecoder = prepared.third
            regionBitmap = null
            regionRect = null
        }
    }

    DisposableEffect(key) {
        onDispose {
            runCatching { regionDecoder?.recycle() }
            regionDecoder = null
        }
    }

    val maxScale = remember(imageWidth, imageHeight, viewportSize) {
        viewerMaxScale(
            viewWidth = viewportSize.width.toFloat(),
            viewHeight = viewportSize.height.toFloat(),
            imageWidth = imageWidth,
            imageHeight = imageHeight,
        )
    }

    LaunchedEffect(scale) { onZoomChanged(scale) }

    // 放大后按可见区域以原始像素解码（底图负责 1x 完整显示，区域图覆盖在清晰度不足的位置）。
    val viewport = viewportSize
    LaunchedEffect(regionDecoder, scale, offset, viewport, imageWidth, imageHeight) {
        val decoder = regionDecoder ?: return@LaunchedEffect
        if (viewport.width <= 0 || viewport.height <= 0) return@LaunchedEffect
        if (scale <= 1.02f || imageWidth <= 0 || imageHeight <= 0) return@LaunchedEffect
        // 手势停下后再解码，避免缩放/拖动过程中反复申请大块内存。
        delay(60)
        val geometry = viewerGeometry(
            viewWidth = viewport.width.toFloat(),
            viewHeight = viewport.height.toFloat(),
            imageWidth = imageWidth,
            imageHeight = imageHeight,
        )
        val src = visibleSourceRect(geometry, scale, offset, imageWidth, imageHeight) ?: return@LaunchedEffect
        val onScreenW = src.width * geometry.fitScale * scale
        val onScreenH = src.height * geometry.fitScale * scale
        val sample = chooseRegionSample(src.width, src.height, onScreenW, onScreenH)
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                decoder.decodeRegion(
                    android.graphics.Rect(src.left, src.top, src.right, src.bottom),
                    options,
                )?.asImageBitmap()
            }.getOrNull()
        }
        if (decoded != null) {
            regionBitmap = decoded
            regionRect = src
        }
    }

    val gestureModifier = Modifier
        .fillMaxSize()
        .onSizeChanged { viewportSize = it }
        .pointerInput(key, maxScale, imageWidth, imageHeight) {
            var lastTapUptime = 0L
            var lastTapPos = Offset.Zero
            var pendingSingleTap: Job? = null
            fun clampOffset(raw: Offset, viewW: Float, viewH: Float, currentScale: Float): Offset {
                if (imageWidth <= 0 || imageHeight <= 0) return raw
                val fitScale = min(viewW / imageWidth, viewH / imageHeight)
                val maxX = ((imageWidth * fitScale * currentScale - viewW) / 2f).coerceAtLeast(0f)
                val maxY = ((imageHeight * fitScale * currentScale - viewH) / 2f).coerceAtLeast(0f)
                return Offset(raw.x.coerceIn(-maxX, maxX), raw.y.coerceIn(-maxY, maxY))
            }
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var moved = false
                var maxPointerCount = 1
                var totalPan = Offset.Zero
                while (true) {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.filter { it.pressed }
                    val zoom = event.calculateZoom()
                    val pan = event.calculatePan()
                    maxPointerCount = max(maxPointerCount, pressed.size)
                    totalPan += pan
                    if (maxPointerCount > 1 || totalPan.getDistance() > 8f) moved = true
                    // 每一帧都应用位移/缩放：保证放大后拖动严格 1:1 跟随手指。
                    val newScale = (scale * zoom).coerceIn(1f, maxScale)
                    if (newScale <= 1.02f) {
                        scale = 1f
                        offset = Offset.Zero
                    } else {
                        scale = newScale
                        // 按图片实际显示尺寸计算可拖动范围：超长/超宽图在另一个方向上保持居中，
                        // 不会出现空白方向也能拖走图片的问题。
                        offset = clampOffset(
                            Offset(offset.x + pan.x, offset.y + pan.y),
                            size.width.toFloat(),
                            size.height.toFloat(),
                            scale,
                        )
                    }
                    // 只有放大或多指时才消费事件；1x 单指横滑留给 HorizontalPager 翻页。
                    if (moved && (scale > 1.02f || maxPointerCount > 1)) {
                        event.changes.forEach {
                            if (it.positionChanged()) it.consume()
                        }
                    }
                    if (pressed.isEmpty()) break
                }
                if (!moved) {
                    val now = System.currentTimeMillis()
                    val tapPos = down.position
                    val isDoubleTap = now - lastTapUptime < 320L &&
                        (tapPos - lastTapPos).getDistance() < 100f
                    if (isDoubleTap) {
                        pendingSingleTap?.cancel()
                        pendingSingleTap = null
                        lastTapUptime = 0L
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.6f.coerceAtMost(maxScale)
                            offset = clampOffset(
                                Offset(
                                    x = (scale - 1f) * (size.width / 2f - tapPos.x),
                                    y = (scale - 1f) * (size.height / 2f - tapPos.y),
                                ),
                                size.width.toFloat(),
                                size.height.toFloat(),
                                scale,
                            )
                        }
                    } else {
                        lastTapUptime = now
                        lastTapPos = tapPos
                        val expected = now
                        pendingSingleTap?.cancel()
                        pendingSingleTap = scope.launch {
                            delay(320L)
                            if (lastTapUptime == expected) onTap()
                        }
                    }
                }
            }
        }

    val savePath = originalPath ?: item.imagePath
    val onSave: () -> Unit = {
        if (!saving && File(savePath).isFile) {
            saving = true
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    saveImageToGallery(
                        context = context,
                        sourceFile = File(savePath),
                        bitmap = null,
                    )
                }
                saving = false
                Toast.makeText(
                    context,
                    if (ok) R.string.chat_image_saved else R.string.chat_image_save_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    when (io.github.vahuaer.vahqq.ui.LocalUiMode.current) {
        UiMode.Miuix -> ChatImageMiuix(
            imagePath = item.imagePath,
            baseBitmap = baseBitmap,
            regionBitmap = regionBitmap,
            regionRect = regionRect,
            animatedOriginalPath = animatedOriginalPath,
            imageWidth = imageWidth,
            imageHeight = imageHeight,
            scale = scale,
            offset = offset,
            originalLoading = originalLoading,
            chromeVisible = chromeVisible,
            saving = saving,
            imageModifier = gestureModifier,
            onBack = onBack,
            onOpenGallery = onOpenGallery,
            onSave = onSave,
        )
        UiMode.Material -> ChatImageMaterial(
            imagePath = item.imagePath,
            baseBitmap = baseBitmap,
            regionBitmap = regionBitmap,
            regionRect = regionRect,
            animatedOriginalPath = animatedOriginalPath,
            imageWidth = imageWidth,
            imageHeight = imageHeight,
            scale = scale,
            offset = offset,
            originalLoading = originalLoading,
            chromeVisible = chromeVisible,
            saving = saving,
            imageModifier = gestureModifier,
            onBack = onBack,
            onOpenGallery = onOpenGallery,
            onSave = onSave,
        )
    }
}

/**
 * 查看器图片本体（两套 UI 共用）：
 * - 动图原图：交给 [AnimatedOrStaticImage] 循环播放（整层按 scale/offset 变换）；
 * - 静态图：底图 + 放大时的原始像素区域图，由 [drawViewerBitmap] 按矩阵精确绘制；
 * - 原图/底图尚未就绪：显示气泡缩略图占位。
 */
@Composable
internal fun ViewerImageBody(
    imagePath: String,
    baseBitmap: ImageBitmap?,
    regionBitmap: ImageBitmap?,
    regionRect: IntRect?,
    animatedOriginalPath: String?,
    imageWidth: Int,
    imageHeight: Int,
    scale: Float,
    offset: Offset,
    imageModifier: Modifier,
) {
    if (animatedOriginalPath != null) {
        AnimatedOrStaticImage(
            path = animatedOriginalPath,
            contentDescription = stringResource(R.string.chat_image_message),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .then(imageModifier)
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
            maxDimension = 3072,
        )
        return
    }
    if (baseBitmap != null && imageWidth > 0 && imageHeight > 0) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(imageModifier),
        ) {
            drawViewerBitmap(
                baseBitmap = baseBitmap,
                regionBitmap = regionBitmap,
                regionRect = regionRect,
                imageWidth = imageWidth,
                imageHeight = imageHeight,
                scale = scale,
                offset = offset,
            )
        }
        return
    }
    AnimatedOrStaticImage(
        path = imagePath,
        contentDescription = stringResource(R.string.chat_image_message),
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .then(imageModifier)
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offset.x,
                translationY = offset.y,
            ),
        maxDimension = 2048,
    )
}

/** 查看器几何：fit 居中矩形下的原图→视图映射。 */
private data class ViewerGeometry(
    val fitScale: Float,
    val left: Float,
    val top: Float,
    val viewWidth: Float,
    val viewHeight: Float,
)

private fun viewerGeometry(
    viewWidth: Float,
    viewHeight: Float,
    imageWidth: Int,
    imageHeight: Int,
): ViewerGeometry {
    val fitScale = min(viewWidth / imageWidth, viewHeight / imageHeight)
    val drawW = imageWidth * fitScale
    val drawH = imageHeight * fitScale
    return ViewerGeometry(
        fitScale = fitScale,
        left = (viewWidth - drawW) / 2f,
        top = (viewHeight - drawH) / 2f,
        viewWidth = viewWidth,
        viewHeight = viewHeight,
    )
}

/** 当前缩放/位移下，屏幕可见区域对应的原图像素矩形（已裁剪到图片范围内）。 */
private fun visibleSourceRect(
    geometry: ViewerGeometry,
    scale: Float,
    offset: Offset,
    imageWidth: Int,
    imageHeight: Int,
): IntRect? {
    if (scale <= 0f || geometry.fitScale <= 0f) return null
    val cx = geometry.viewWidth / 2f
    val cy = geometry.viewHeight / 2f
    fun mapX(viewX: Float): Float {
        val p = (viewX - cx - offset.x) / scale + cx
        return ((p - geometry.left) / geometry.fitScale).coerceIn(0f, imageWidth.toFloat())
    }
    fun mapY(viewY: Float): Float {
        val p = (viewY - cy - offset.y) / scale + cy
        return ((p - geometry.top) / geometry.fitScale).coerceIn(0f, imageHeight.toFloat())
    }
    val left = floor(mapX(0f)).toInt().coerceIn(0, imageWidth - 1)
    val top = floor(mapY(0f)).toInt().coerceIn(0, imageHeight - 1)
    val right = (mapX(geometry.viewWidth).roundToInt() + 1).coerceIn(left + 1, imageWidth)
    val bottom = (mapY(geometry.viewHeight).roundToInt() + 1).coerceIn(top + 1, imageHeight)
    return IntRect(left, top, right, bottom)
}

/** 区域解码采样率：在清晰度 ≥ 屏幕可见像素 1.1 倍的前提下尽量取大（省内存）。 */
private fun chooseRegionSample(srcW: Int, srcH: Int, onScreenW: Float, onScreenH: Float): Int {
    if (srcW <= 0 || srcH <= 0) return 1
    var sample = 1
    while (sample < 16) {
        val next = sample * 2
        val nextW = srcW / next
        val nextH = srcH / next
        if (nextW < onScreenW * 1.1f || nextH < onScreenH * 1.1f) break
        sample = next
    }
    while (sample < 16) {
        val pixels = (srcW.toLong() / sample) * (srcH.toLong() / sample)
        if (pixels <= ViewerRegionMaxPixels) break
        sample *= 2
    }
    return sample
}

/** 底图采样率：最长边不超过 [maxSide]。 */
private fun baseSampleSize(width: Int, height: Int, maxSide: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sample = 1
    while (max(width, height) / sample > maxSide && sample < 64) sample *= 2
    return sample
}

/** 最大缩放：至少 6x；超长/超宽图允许放大到原始像素的 2 倍（上限 32x），避免看不清细节。 */
private fun viewerMaxScale(viewWidth: Float, viewHeight: Float, imageWidth: Int, imageHeight: Int): Float {
    if (viewWidth <= 0f || viewHeight <= 0f || imageWidth <= 0 || imageHeight <= 0) return 6f
    val fitScale = min(viewWidth / imageWidth, viewHeight / imageHeight)
    if (fitScale <= 0f) return 6f
    val nativeScale = 1f / fitScale
    return max(6f, nativeScale * 2f).coerceAtMost(32f)
}

/** 按当前矩阵绘制底图，并在放大时叠加原始像素区域图。 */
private fun DrawScope.drawViewerBitmap(
    baseBitmap: ImageBitmap,
    regionBitmap: ImageBitmap?,
    regionRect: IntRect?,
    imageWidth: Int,
    imageHeight: Int,
    scale: Float,
    offset: Offset,
) {
    val viewW = size.width
    val viewH = size.height
    if (viewW <= 0f || viewH <= 0f) return
    val geometry = viewerGeometry(viewW, viewH, imageWidth, imageHeight)
    val cx = viewW / 2f
    val cy = viewH / 2f
    val dstLeft = cx + (geometry.left - cx) * scale + offset.x
    val dstTop = cy + (geometry.top - cy) * scale + offset.y
    val dstW = imageWidth * geometry.fitScale * scale
    val dstH = imageHeight * geometry.fitScale * scale
    drawImage(
        image = baseBitmap,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(baseBitmap.width, baseBitmap.height),
        dstOffset = IntOffset(dstLeft.roundToInt(), dstTop.roundToInt()),
        dstSize = IntSize(
            dstW.roundToInt().coerceAtLeast(1),
            dstH.roundToInt().coerceAtLeast(1),
        ),
        filterQuality = FilterQuality.Medium,
    )
    if (regionBitmap != null && regionRect != null) {
        val srcLeft = geometry.left + regionRect.left * geometry.fitScale
        val srcTop = geometry.top + regionRect.top * geometry.fitScale
        val regionDstLeft = cx + (srcLeft - cx) * scale + offset.x
        val regionDstTop = cy + (srcTop - cy) * scale + offset.y
        val regionDstW = regionRect.width * geometry.fitScale * scale
        val regionDstH = regionRect.height * geometry.fitScale * scale
        drawImage(
            image = regionBitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(regionBitmap.width, regionBitmap.height),
            dstOffset = IntOffset(regionDstLeft.roundToInt(), regionDstTop.roundToInt()),
            dstSize = IntSize(
                regionDstW.roundToInt().coerceAtLeast(1),
                regionDstH.roundToInt().coerceAtLeast(1),
            ),
            filterQuality = FilterQuality.Medium,
        )
    }
}

/** 当前会话所有图片的九宫格列表：点选直接跳到对应图片。 */
@Composable
private fun ChatImageGalleryOverlay(
    items: List<ChatGalleryImage>,
    currentIndex: Int,
    onClose: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = (currentIndex - 6).coerceAtLeast(0),
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            // 拦截空白处点击/手势，避免穿透到下层图片查看器；子项（九宫格、返回）仍优先响应。
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
            ) { },
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.chat_detail_back),
                        tint = Color.White,
                    )
                }
                Text(
                    text = stringResource(R.string.chat_image_gallery_title, items.size),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(
                    items = items,
                    key = { index, item ->
                        "${item.chatId}:${item.msgId}:${item.elementId}:${item.imagePath}:$index"
                    },
                ) { index, item ->
                    val bitmap = rememberLocalImage(item.imagePath, maxDimension = 360)
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF222222))
                            .clickable { onSelect(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Image,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.5f),
                            )
                        }
                        if (item.isVideo) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.chat_image_play_video),
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        if (index == currentIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(
                                        width = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(6.dp),
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 图片/视频混合查看器中的视频页：显示视频封面缩略图 + 居中播放按钮，点击播放进入视频详情页。 */
@Composable
private fun ChatGalleryVideoPage(
    item: ChatGalleryImage,
    chromeVisible: Boolean,
    onTap: () -> Unit,
    onBack: () -> Unit,
    onOpenGallery: () -> Unit,
    onPlay: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { onTap() } },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedOrStaticImage(
            path = item.imagePath,
            contentDescription = stringResource(R.string.chat_image_gallery),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
            maxDimension = 2048,
        )
        IconButton(
            onClick = onPlay,
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f)),
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.chat_image_play_video),
                tint = Color.White,
                modifier = Modifier.size(46.dp),
            )
        }
        if (chromeVisible) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f)),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.chat_detail_back),
                        tint = Color.White,
                    )
                }
                IconButton(
                    onClick = onOpenGallery,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = stringResource(R.string.chat_image_gallery),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

/** 嗅探动图（GIF / 动态 WebP / APNG）：动图仍交给 AnimatedOrStaticImage 播放，避免只显示首帧。 */
private fun isAnimatedImageFile(path: String): Boolean = runCatching {
    val bytes = ByteArray(4096)
    val read = File(path).inputStream().use { it.read(bytes) }
    if (read < 12) return false
    fun matches(offset: Int, text: String): Boolean {
        val token = text.toByteArray(Charsets.US_ASCII)
        if (offset + token.size > read) return false
        for (i in token.indices) {
            if (bytes[offset + i] != token[i]) return false
        }
        return true
    }
    fun contains(text: String): Boolean {
        val token = text.toByteArray(Charsets.US_ASCII)
        if (token.isEmpty() || read < token.size) return false
        for (start in 0..(read - token.size)) {
            var matched = true
            for (i in token.indices) {
                if (bytes[start + i] != token[i]) {
                    matched = false
                    break
                }
            }
            if (matched) return true
        }
        return false
    }
    when {
        matches(0, "GIF8") -> true
        matches(0, "RIFF") && matches(8, "WEBP") && contains("ANIM") -> true
        bytes[0] == 0x89.toByte() && contains("acTL") -> true
        else -> false
    }
}.getOrDefault(false)

private fun saveImageToGallery(
    context: android.content.Context,
    sourceFile: File,
    bitmap: Bitmap?,
): Boolean {
    return runCatching {
        val extension = sourceFile.extension.ifBlank { "png" }
        val name = "ModernQQ_${System.currentTimeMillis()}.$extension"
        val writeTo = { out: java.io.OutputStream ->
            if (sourceFile.isFile) {
                sourceFile.inputStream().use { it.copyTo(out) }
            } else if (bitmap != null) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } else {
                error("no source image")
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/*")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ModernQQ")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                writeTo(out)
            } ?: return false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "ModernQQ",
            ).apply { mkdirs() }
            val file = File(dir, name)
            file.outputStream().use { out ->
                writeTo(out)
            }
            true
        }
    }.getOrDefault(false)
}
