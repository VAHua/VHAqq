package io.github.vahuaer.vahqq.ui.screen.profile

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.FileItem
import io.github.vahuaer.vahqq.data.model.FileKind
import io.github.vahuaer.vahqq.data.model.StorageInfo
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.vahuaer.vahqq.data.repository.ContentRepository
import io.github.vahuaer.vahqq.data.source.AppDataSources
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.vahuaer.vahqq.ui.component.miuix.glass.GlassMenuEntry
import io.github.vahuaer.vahqq.ui.component.miuix.glass.GlassMenuHost
import io.github.vahuaer.vahqq.ui.component.miuix.glass.GlassMenuState
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalGlassMenu
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator
import io.github.vahuaer.vahqq.ui.navigation3.Route
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.File
import top.yukonga.miuix.kmp.icon.extended.Forward
import top.yukonga.miuix.kmp.icon.extended.Messages
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalPageBackdrop
import io.github.vahuaer.vahqq.ui.component.miuix.glass.rememberPageBackdrop
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.CardItem
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.HyperTopAppBar
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.groupedCardItems
import io.github.vahuaer.vahqq.ui.theme.LocalEnableBlur
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.HyperTopBarGlassButton
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 「我的文件」页（Miuix 风格）。
 * 顶部为存储空间概览卡片，文件按「今天 / 昨天 / 更早」分组展示为 HyperOS4 分段卡片。
 */
@Composable
internal fun FilesMiuix(onBack: () -> Unit) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val clipboard = LocalClipboardManager.current
    // 行「更多」菜单：整页共用一个宿主状态，一次只开一个菜单。
    val glassMenu = remember { GlassMenuState() }
    var menuFile by remember { mutableStateOf<FileItem?>(null) }
    // 状态与加载逻辑收敛在 rememberMyFilesUiState()：宿主推送 / 回到前台都会触发重新扫描，
    // 不再是一次 LaunchedEffect 之后永远不再更新。
    val myFiles = rememberMyFilesUiState()
    val storage = myFiles.storage
    val files = myFiles.files
    val loading = myFiles.loading
    val todayLabel = stringResource(R.string.files_today)
    val yesterdayLabel = stringResource(R.string.files_yesterday)
    val sections = groupFiles(files, todayLabel, yesterdayLabel)
    // 点文件：宿主形态下走「下载并打开」（未下载会先触发内核下载，再交系统应用打开）。
    val openFile: (FileItem) -> Unit = { file ->
        val source = AppDataSources.messageSource
        val failedToast = context.getString(R.string.files_open_failed)
        if (source == null || file.chatId.isBlank()) {
            Toast.makeText(context, failedToast, Toast.LENGTH_SHORT).show()
        } else {
            kotlin.concurrent.thread {
                val ok = runCatching {
                    source.downloadAndOpenFile(
                        file.chatId,
                        file.msgId,
                        file.elementId,
                        file.path.takeIf { it.isNotBlank() },
                    )
                }.getOrDefault(false)
                if (!ok) {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        Toast.makeText(context, failedToast, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    // 「更多」菜单动作：打开复用 openFile；转发 / 查看来源聊天走已有路由；复制文件名写剪贴板。
    val onMenuAction: (FileItem, FileMenuAction) -> Unit = { file, action ->
        when (action) {
            FileMenuAction.Open -> openFile(file)
            FileMenuAction.Forward -> navigator.push(
                Route.Forward(srcChatId = file.chatId, msgIds = listOf(file.msgId), preview = file.name),
            )
            FileMenuAction.Locate -> navigator.push(
                Route.ChatDetail(chatId = file.chatId, jumpToMsgId = file.msgId),
            )
            FileMenuAction.CopyName -> {
                clipboard.setText(AnnotatedString(file.name))
                Toast.makeText(context, context.getString(R.string.files_menu_name_copied), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val enableBlur = LocalEnableBlur.current
    // Phase 2e：页面级 Glass 采样 backdrop；关闭模糊/无 runtime shader 时为 null → 纯色回退。
    val backdrop = rememberPageBackdrop(enableBlur)

    CompositionLocalProvider(
        LocalPageBackdrop provides backdrop,
        LocalGlassMenu provides glassMenu,
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                HyperTopAppBar(
                    title = stringResource(R.string.files_title),
                    isContentScrolled = listState.canScrollBackward,
                    backdrop = backdrop,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = { HyperBackIcon(onClick = onBack) },
                )
            },
            popupHost = { },
            contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal),
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    // 采样层要早于 inset/padding：记录不透明底 + 列表内容（不含玻璃顶栏自身）。
                    .then(
                        if (backdrop != null) {
                            Modifier
                                .layerBackdrop(backdrop)
                                .background(colorScheme.surface)
                        } else {
                            Modifier
                        },
                    ),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                if (storage != null) {
                    item(key = "storage") {
                        StorageCardMiuix(
                            storage = storage!!,
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(top = 12.dp, bottom = 6.dp),
                        )
                    }
                }
                sections.forEach { (section, sectionFiles) ->
                    item(key = "header_${section.name}") {
                        Text(
                            text = stringResource(section.labelRes),
                            fontSize = 12.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 24.dp, top = 4.dp, bottom = 6.dp),
                        )
                    }
                    // HyperOS4 分组卡片：同一时间分组的文件合并为 squircle 分段卡片。
                    groupedCardItems(
                        keyPrefix = "files_${section.name}",
                        outerTopPadding = 0.dp,
                        outerBottomPadding = 6.dp,
                        items = sectionFiles.map { file ->
                            CardItem(file.id) {
                                FileRowMiuix(
                                    file = file,
                                    onClick = { openFile(file) },
                                    onMoreClick = { menuFile = file },
                                    menuVisible = menuFile?.id == file.id,
                                    onDismissMenu = { menuFile = null },
                                    onMenuAction = { action -> onMenuAction(file, action) },
                                )
                            }
                        },
                    )
                }
                if (!loading && files.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = stringResource(R.string.files_empty),
                            fontSize = 14.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 96.dp),
                        )
                    }
                }
                item(key = "bottom_padding") {
                    Spacer(
                        Modifier.height(
                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
                                    24.dp
                        )
                    )
                }
            }
        }
        // 文件行「更多」菜单宿主：放在页面内容层最后（返回优先级在页面处理器之后）。
        GlassMenuHost(glassMenu)
    }
    }
}

/** 顶栏返回按钮：跟随顶栏风格（HyperTopBarGlassButton → Glass 圆钮 / Original 普通 IconButton）。 */
@Composable
private fun HyperBackIcon(onClick: () -> Unit) {
    HyperTopBarGlassButton(onClick = onClick) {
        Icon(
            imageVector = MiuixIcons.Back,
            contentDescription = stringResource(R.string.back),
            tint = colorScheme.onSurface,
        )
    }
}

/** 存储空间卡片：标题 + 进度条 + 「已用 X，共 Y」 + 四类分类图例。 */
@Composable
private fun StorageCardMiuix(
    storage: StorageInfo,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.files_storage),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(
                        R.string.files_storage_used,
                        storage.usedText,
                        storage.totalText,
                    ),
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colorScheme.secondaryContainer),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(storage.usedFraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(colorScheme.primary),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StorageLegendMiuix(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.files_images),
                    size = storage.imageText,
                    dotColor = colorScheme.primary,
                )
                StorageLegendMiuix(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.files_videos),
                    size = storage.videoText,
                    dotColor = colorScheme.secondary,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StorageLegendMiuix(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.files_docs),
                    size = storage.docText,
                    dotColor = colorScheme.primaryVariant,
                )
                StorageLegendMiuix(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.files_others),
                    size = storage.otherText,
                    dotColor = colorScheme.outline,
                )
            }
        }
    }
}

@Composable
private fun StorageLegendMiuix(
    label: String,
    size: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            color = colorScheme.onSurface,
            maxLines = 1,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = size,
            fontSize = 12.sp,
            color = colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
    }
}

/** 单条文件行：类型图标 + 文件名 + 大小/时间/来源 + 更多按钮。 */
@Composable
private fun FileRowMiuix(
    file: FileItem,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    menuVisible: Boolean = false,
    onDismissMenu: () -> Unit = {},
    onMenuAction: (FileMenuAction) -> Unit = {},
) {
    // 1x1 morph 锚点：玻璃菜单从「⋮」按压点展开、预测性返回跟手收缩回该点。
    val rowAnchor = rememberGlassPopupAnchor()
    var pressPosition by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // 只记录按压点，不消费事件：行点击 / 「⋮」点击照旧生效。
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    pressPosition = down.position
                }
            },
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(pressPosition.x.roundToInt(), pressPosition.y.roundToInt()) }
                .size(1.dp)
                .glassPopupAnchor(anchor = rowAnchor, cornerRadius = 24.dp, floating = true),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FileKindBadgeMiuix(kind = file.kind)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    fontSize = 15.sp,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = fileMeta(file),
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            IconButton(onClick = onMoreClick) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.more),
                    tint = colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        if (menuVisible) {
            FileActionsMenuMiuix(
                file = file,
                anchor = rowAnchor,
                onDismiss = onDismissMenu,
                onAction = onMenuAction,
            )
        }
    }
}

/** 「更多」菜单动作对应的 Miuix 图标。 */
private fun fileMenuIconMiuix(action: FileMenuAction): ImageVector = when (action) {
    FileMenuAction.Open -> MiuixIcons.File
    FileMenuAction.Forward -> MiuixIcons.Forward
    FileMenuAction.Locate -> MiuixIcons.Messages
    FileMenuAction.CopyName -> MiuixIcons.Copy
}

/**
 * 文件行「更多」菜单（Miuix）：锚点 = 行内 1dp 透明 Box（跟随「⋮」按压点），
 * `GlassTransformPopup` 从该点展开 / 预测性返回跟手收缩。
 */
@Composable
private fun FileActionsMenuMiuix(
    file: FileItem,
    anchor: GlassPopupAnchor,
    onDismiss: () -> Unit,
    onAction: (FileMenuAction) -> Unit,
) {
    val glassMenu = LocalGlassMenu.current
    val pageBackdrop = LocalPageBackdrop.current
    val menuOwner = remember { Any() }
    val entries = remember(file.id) { fileMenuEntries(file) }
    // stringResource 必须在组合期解析：LaunchedEffect 里不是 @Composable 上下文。
    val labels = entries.map { stringResource(it.labelRes) }
    DisposableEffect(menuOwner) {
        onDispose { glassMenu?.hideIfOwner(menuOwner) }
    }
    // 只在 menuVisible 时进入组合：先等一帧让 1dp 锚点 Box 就位，再交给页面级宿主展开。
    LaunchedEffect(Unit) {
        withFrameNanos { }
        glassMenu?.show(
            owner = menuOwner,
            anchor = anchor,
            entries = entries.mapIndexed { index, entry ->
                GlassMenuEntry(
                    label = labels[index],
                    icon = fileMenuIconMiuix(entry.action),
                    onClick = { onAction(entry.action) },
                )
            },
            backdrop = pageBackdrop,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun FileKindBadgeMiuix(kind: FileKind) {
    val container = when (kind) {
        FileKind.DOC -> colorScheme.primaryContainer
        FileKind.PDF -> colorScheme.errorContainer
        FileKind.IMAGE -> colorScheme.secondaryContainer
        FileKind.VIDEO -> colorScheme.primaryContainer
        FileKind.ZIP -> colorScheme.surfaceContainerHigh
        FileKind.APK -> colorScheme.secondaryContainer
        FileKind.MUSIC -> colorScheme.primaryContainer
        FileKind.OTHER -> colorScheme.surfaceContainerHigh
    }
    val content = when (kind) {
        FileKind.DOC -> colorScheme.onPrimaryContainer
        FileKind.PDF -> colorScheme.onErrorContainer
        FileKind.IMAGE -> colorScheme.onSecondaryContainer
        FileKind.VIDEO -> colorScheme.onPrimaryContainer
        FileKind.ZIP -> colorScheme.onSurfaceContainerHigh
        FileKind.APK -> colorScheme.onSecondaryContainer
        FileKind.MUSIC -> colorScheme.onPrimaryContainer
        FileKind.OTHER -> colorScheme.onSurfaceContainerHigh
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = fileKindIcon(kind),
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(20.dp),
        )
    }
}
