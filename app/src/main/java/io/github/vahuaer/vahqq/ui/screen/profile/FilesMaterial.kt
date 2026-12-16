package io.github.vahuaer.vahqq.ui.screen.profile

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Forward
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.dp
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.FileItem
import io.github.vahuaer.vahqq.data.model.FileKind
import io.github.vahuaer.vahqq.data.model.StorageInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.vahuaer.vahqq.data.repository.ContentRepository
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.ui.component.material.ExpressiveScaffold
import io.github.vahuaer.vahqq.ui.component.material.OffsetAnchoredExpressiveMenu
import io.github.vahuaer.vahqq.ui.component.material.SegmentedColumn
import io.github.vahuaer.vahqq.ui.component.material.SegmentedListItem
import io.github.vahuaer.vahqq.ui.component.material.TonalCard
import io.github.vahuaer.vahqq.ui.component.material.TopBarBackButton
import io.github.vahuaer.vahqq.ui.component.material.expressiveTopAppBarColors
import io.github.vahuaer.vahqq.ui.component.material.trackPressPosition
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator
import io.github.vahuaer.vahqq.ui.navigation3.Route

/**
 * 「我的文件」页（Material 3 Expressive 风格）。
 * 顶部为存储空间概览卡片，文件按「今天 / 昨天 / 更早」分组展示。
 */
@Composable
internal fun FilesMaterial(onBack: () -> Unit) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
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
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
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
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(file.name))
                Toast.makeText(context, context.getString(R.string.files_menu_name_copied), Toast.LENGTH_SHORT).show()
            }
        }
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.files_title)) },
                navigationIcon = { TopBarBackButton(onClick = onBack) },
                colors = expressiveTopAppBarColors(),
                windowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() +
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
                        24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            if (storage != null) {
                item(key = "storage") {
                    StorageCardMaterial(storage = storage!!)
                }
            }
            sections.forEach { (section, sectionFiles) ->
                item(key = "section_${section.name}") {
                    Column {
                        Text(
                            text = stringResource(section.labelRes),
                            style = MaterialTheme.typography.titleSmallEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                        )
                        SegmentedColumn {
                            sectionFiles.forEach { file ->
                                item(key = file.id) {
                                    FileRowMaterial(
                                        file = file,
                                        onClick = { openFile(file) },
                                        onMenuAction = { action -> onMenuAction(file, action) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (!loading && files.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.files_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 96.dp),
                    )
                }
            }
        }
    }
}

/** 存储空间卡片：标题 + 进度条 + 「已用 X，共 Y」 + 四类分类图例。 */
@Composable
private fun StorageCardMaterial(storage: StorageInfo) {
    val colorScheme = MaterialTheme.colorScheme
    TonalCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.files_storage),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(
                        R.string.files_storage_used,
                        storage.usedText,
                        storage.totalText,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { storage.usedFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StorageLegendMaterial(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.files_images),
                    size = storage.imageText,
                    dotColor = colorScheme.primary,
                )
                StorageLegendMaterial(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.files_videos),
                    size = storage.videoText,
                    dotColor = colorScheme.tertiary,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StorageLegendMaterial(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.files_docs),
                    size = storage.docText,
                    dotColor = colorScheme.secondary,
                )
                StorageLegendMaterial(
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
private fun StorageLegendMaterial(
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
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = size,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 单条文件行：类型图标 + 文件名 + 大小/时间/来源 + 更多按钮。 */
@Composable
private fun FileRowMaterial(
    file: FileItem,
    onClick: () -> Unit,
    onMenuAction: (FileMenuAction) -> Unit,
) {
    // 每行自带菜单：锚点 = 本次点击「⋮」的位置，菜单从按钮处展开。
    var menuExpanded by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf(IntOffset.Zero) }
    val entries = remember(file.id) { fileMenuEntries(file) }
    SegmentedListItem(
        onClick = onClick,
        headlineContent = {
            Text(
                text = file.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = fileMeta(file),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = { FileKindBadgeMaterial(kind = file.kind) },
        trailingContent = {
            Box(modifier = Modifier.trackPressPosition { menuAnchor = it.round() }) {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OffsetAnchoredExpressiveMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    anchorOffset = menuAnchor,
                ) {
                    entries.forEach { entry ->
                        DropdownMenuItem(
                            text = { Text(stringResource(entry.labelRes)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = fileMenuIconMaterial(entry.action),
                                    contentDescription = null,
                                    modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                                )
                            },
                            onClick = {
                                // 与项目惯例一致：先关菜单，再执行业务动作。
                                menuExpanded = false
                                onMenuAction(entry.action)
                            },
                        )
                    }
                }
            }
        },
    )
}

/** 「更多」菜单动作对应的 Material 图标。 */
private fun fileMenuIconMaterial(action: FileMenuAction): ImageVector = when (action) {
    FileMenuAction.Open -> Icons.Rounded.OpenInNew
    FileMenuAction.Forward -> Icons.Rounded.Forward
    FileMenuAction.Locate -> Icons.Rounded.Chat
    FileMenuAction.CopyName -> Icons.Rounded.ContentCopy
}

@Composable
private fun FileKindBadgeMaterial(kind: FileKind) {
    val colorScheme = MaterialTheme.colorScheme
    val container = when (kind) {
        FileKind.DOC -> colorScheme.primaryContainer
        FileKind.PDF -> colorScheme.errorContainer
        FileKind.IMAGE -> colorScheme.tertiaryContainer
        FileKind.VIDEO -> colorScheme.secondaryContainer
        FileKind.ZIP -> colorScheme.surfaceContainerHighest
        FileKind.APK -> colorScheme.primaryContainer
        FileKind.MUSIC -> colorScheme.secondaryContainer
        FileKind.OTHER -> colorScheme.surfaceContainerHighest
    }
    val content = when (kind) {
        FileKind.DOC -> colorScheme.onPrimaryContainer
        FileKind.PDF -> colorScheme.onErrorContainer
        FileKind.IMAGE -> colorScheme.onTertiaryContainer
        FileKind.VIDEO -> colorScheme.onSecondaryContainer
        FileKind.ZIP -> colorScheme.onSurfaceVariant
        FileKind.APK -> colorScheme.onPrimaryContainer
        FileKind.MUSIC -> colorScheme.onSecondaryContainer
        FileKind.OTHER -> colorScheme.onSurfaceVariant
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
