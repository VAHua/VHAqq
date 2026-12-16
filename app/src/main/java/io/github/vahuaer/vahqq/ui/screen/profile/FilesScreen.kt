package io.github.vahuaer.vahqq.ui.screen.profile

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.FileItem
import io.github.vahuaer.vahqq.data.model.FileKind
import io.github.vahuaer.vahqq.data.model.StorageInfo
import io.github.vahuaer.vahqq.data.repository.ContentRepository
import io.github.vahuaer.vahqq.data.repository.LiveFiles
import io.github.vahuaer.vahqq.data.source.AppDataSources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator

/**
 * 「我的文件」页：按 [LocalUiMode] 分发 Material / Miuix 两种界面风格。
 */
@Composable
fun FilesScreen() {
    val navigator = LocalNavigator.current
    when (LocalUiMode.current) {
        UiMode.Miuix -> FilesMiuix(onBack = { navigator.pop() })
        UiMode.Material -> FilesMaterial(onBack = { navigator.pop() })
    }
}

/** 文件行「更多」菜单动作（两套 UI 共用语义，图标各自映射）。 */
internal enum class FileMenuAction {
    Open,
    Forward,
    Locate,
    CopyName,
}

/** 一条「更多」菜单项：文案资源 + 动作。 */
internal data class FileMenuEntry(
    val labelRes: Int,
    val action: FileMenuAction,
)

/**
 * 文件行「更多」菜单项。
 *
 * 转发 / 查看来源聊天依赖消息定位信息（chatId + msgId），缺失时只保留打开与复制文件名。
 */
internal fun fileMenuEntries(file: FileItem): List<FileMenuEntry> = buildList {
    add(FileMenuEntry(R.string.files_menu_open, FileMenuAction.Open))
    if (file.chatId.isNotBlank() && file.msgId > 0L) {
        add(FileMenuEntry(R.string.files_menu_forward, FileMenuAction.Forward))
        add(FileMenuEntry(R.string.files_menu_locate, FileMenuAction.Locate))
    }
    add(FileMenuEntry(R.string.files_menu_copy_name, FileMenuAction.CopyName))
}

/** 文件时间分组：今天 / 昨天 / 更早。 */
internal enum class FileSection(val labelRes: Int) {
    TODAY(R.string.files_today),
    YESTERDAY(R.string.files_yesterday),
    EARLIER(R.string.files_earlier),
}

/** 根据 [FileItem.timeLabel] 前缀判断所属分组。 */
internal fun fileSectionOf(timeLabel: String, todayLabel: String, yesterdayLabel: String): FileSection =
    when {
        timeLabel.startsWith(todayLabel) -> FileSection.TODAY
        timeLabel.startsWith(yesterdayLabel) -> FileSection.YESTERDAY
        else -> FileSection.EARLIER
    }

/** 按「今天 → 昨天 → 更早」分组，保持组内原有顺序并丢弃空分组。 */
internal fun groupFiles(
    files: List<FileItem>,
    todayLabel: String,
    yesterdayLabel: String,
): List<Pair<FileSection, List<FileItem>>> = FileSection.entries.mapNotNull { section ->
    val sectionFiles = files.filter { fileSectionOf(it.timeLabel, todayLabel, yesterdayLabel) == section }
    if (sectionFiles.isEmpty()) null else section to sectionFiles
}

/** 文件类型 → 图标（两种界面风格共用）。 */
internal fun fileKindIcon(kind: FileKind): ImageVector = when (kind) {
    FileKind.DOC -> Icons.Rounded.Description
    FileKind.PDF -> Icons.Rounded.PictureAsPdf
    FileKind.IMAGE -> Icons.Rounded.Image
    FileKind.VIDEO -> Icons.Rounded.VideoFile
    FileKind.ZIP -> Icons.Rounded.FolderZip
    FileKind.APK -> Icons.Rounded.Android
    FileKind.MUSIC -> Icons.Rounded.Audiotrack
    FileKind.OTHER -> Icons.Rounded.InsertDriveFile
}

/** 文件行副标题信息：大小 · 时间 · 来源。 */
internal fun fileMeta(file: FileItem): String = buildList {
    if (file.size.isNotBlank()) add(file.size)
    if (file.timeLabel.isNotBlank()) add(file.timeLabel)
    if (file.from.isNotBlank()) add(file.from)
}.joinToString(" · ")

/**
 * 「我的文件」的页面状态：初始值 + 加载状态 + 刷新能力。
 *
 * 两套 UI（Material / Miuix）共用这一份逻辑，避免各写一遍 `LaunchedEffect` 后行为分叉。
 */
internal class MyFilesUiState(
    val storage: StorageInfo?,
    val files: List<FileItem>,
    val loading: Boolean,
)

/**
 * 订阅宿主数据变化并加载「我的文件」。
 *
 * 触发条件：
 * 1. 首次进入页面（[LiveFiles.version] 初值）；
 * 2. 宿主侧推送把 [LiveFiles.version] 拨高（QQ 里来了新会话/新消息）；
 * 3. 页面每次回到前台（`ON_RESUME`）—— 从别的会话返回时即使没收到推送也能看到新文件。
 *
 * 后两者都做 800ms 去抖，且只在页面处于 `RESUMED` 时才真正读数据，避免在后台白跑全量扫描。
 */
@Composable
internal fun rememberMyFilesUiState(): MyFilesUiState {
    val source = AppDataSources.myFilesSource
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val cached = LiveFiles.state.collectAsState().value
    var storage by remember {
        mutableStateOf(if (source != null) cached?.storage else ContentRepository.storage)
    }
    var files by remember {
        mutableStateOf(if (source != null) cached?.files ?: emptyList() else ContentRepository.files)
    }
    var loading by remember { mutableStateOf(source != null && cached == null) }
    // 每次「需要重算」的信号：宿主版本号 + 回到前台的次数。
    var resumeTick by remember { mutableIntStateOf(0) }
    val version = LiveFiles.version.collectAsState().value

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 上一次真正读完数据的时刻：活跃群聊会持续推送，没有下限节流就会变成「一直在扫描」。
    var lastLoadedAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(source, version, resumeTick) {
        if (source == null) return@LaunchedEffect
        // 首次进入不等；之后的刷新都去抖，避免连续推送把全量扫描打爆。
        if (version > 0 || resumeTick > 0) delay(FILES_REFRESH_DEBOUNCE_MS)
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            return@LaunchedEffect
        }
        if (System.currentTimeMillis() - lastLoadedAt < FILES_REFRESH_MIN_INTERVAL_MS) {
            return@LaunchedEffect
        }
        loading = files.isEmpty()
        try {
            val loadedStorage = withContext(Dispatchers.IO) { source.loadStorage() }
            if (loadedStorage != null) storage = loadedStorage
            val loadedFiles = withContext(Dispatchers.IO) { source.loadFiles() }
            if (loadedFiles != null) files = loadedFiles
            LiveFiles.publish(
                LiveFiles.Snapshot(
                    files = loadedFiles ?: files,
                    storage = loadedStorage ?: storage,
                ),
            )
        } finally {
            lastLoadedAt = System.currentTimeMillis()
            loading = false
        }
    }

    return MyFilesUiState(storage = storage, files = files, loading = loading)
}

/** 页面刷新去抖间隔：够吸收一波推送，又不至于让用户觉得「点了没反应」。 */
private const val FILES_REFRESH_DEBOUNCE_MS = 800L

/** 两次全量扫描之间的最小间隔：活跃会话持续推送时也不会把 CPU 打满。 */
private const val FILES_REFRESH_MIN_INTERVAL_MS = 2_000L
