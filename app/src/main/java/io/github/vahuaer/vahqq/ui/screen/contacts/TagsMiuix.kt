package io.github.vahuaer.vahqq.ui.screen.contacts

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon as MaterialIcon
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.TagGroup
import io.github.vahuaer.vahqq.data.repository.ContentRepository
import io.github.vahuaer.vahqq.ui.component.ChatAvatar
import io.github.vahuaer.vahqq.ui.component.rememberContactAvatarPath
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalPageBackdrop
import io.github.vahuaer.vahqq.ui.component.miuix.glass.rememberPageBackdrop
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.CardItem
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.HyperTopAppBar
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.groupedCardItems
import io.github.vahuaer.vahqq.ui.theme.LocalEnableBlur
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.HyperTopBarGlassButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 标签页 Miuix 实现：
 * 新建标签入口 + 标签 HyperOS4 分段卡片（名称、人数、FlowRow 换行成员 chip）。
 */
@Composable
fun TagsMiuix(
    tags: List<TagGroup>,
    onBack: () -> Unit,
    expandedIds: Set<String>,
    onToggle: (TagGroup) -> Unit,
    onMemberClick: (String) -> Unit,
    avatarOf: (String) -> String? = { null },
) {

    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberPageBackdrop(enableBlur)

    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        Scaffold(
            topBar = {
                HyperTopAppBar(
                    title = stringResource(R.string.tags_title),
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
                // 分组由 QQ 维护，不提供「新建」入口。
                if (tags.isEmpty()) {
                    item(key = "empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.tags_empty),
                                fontSize = 14.sp,
                                color = colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
                    groupedCardItems(
                        keyPrefix = "tags",
                        outerTopPadding = 0.dp,
                        outerBottomPadding = 6.dp,
                        items = tags.map { tag ->
                            CardItem(tag.id) {
                                TagSegmentMiuix(
                                    tag = tag,
                                    expanded = tag.id in expandedIds,
                                    onToggle = { onToggle(tag) },
                                    onMemberClick = onMemberClick,
                                    avatarOf = avatarOf,
                                )
                            }
                        },
                    )
                }
                item(key = "bottom") {
                    Spacer(
                        Modifier.height(
                            WindowInsets.navigationBars.asPaddingValues()
                                .calculateBottomPadding() + 6.dp
                        )
                    )
                }
            }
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

/** 单个分组分段：点标题行展开/收起；展开后一人一行，点成员跳资料页。 */
@Composable
private fun TagSegmentMiuix(
    tag: TagGroup,
    expanded: Boolean,
    onToggle: () -> Unit,
    onMemberClick: (String) -> Unit,
    avatarOf: (String) -> String? = { null },
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = tag.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.tags_summary, tag.memberNames.size),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(20.dp),
            )
        }
        if (expanded) {
            tag.memberNames.forEachIndexed { index, name ->
                val contactId = tag.memberIds.getOrNull(index)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = contactId != null) {
                            contactId?.let(onMemberClick)
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChatAvatar(
                        name = name,
                        seed = tagMemberAvatarSeed(name),
                        size = 32.dp,
                        avatarPath = rememberContactAvatarPath(contactId.orEmpty(), contactId?.let(avatarOf)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = name,
                        fontSize = 15.sp,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (tag.memberNames.isEmpty()) {
                Text(
                    text = stringResource(R.string.tags_members_empty),
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun TagMemberChipMiuix(name: String) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(colorScheme.surfaceContainerHigh)
            .padding(start = 4.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChatAvatar(
            name = name,
            seed = tagMemberAvatarSeed(name),
            size = 20.dp,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = name,
            fontSize = 12.sp,
            color = colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
