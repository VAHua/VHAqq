package io.github.vahuaer.vahqq.ui.screen.contacts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.ContactItem
import io.github.vahuaer.vahqq.data.model.TagGroup
import io.github.vahuaer.vahqq.data.repository.ContentRepository
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalPageBackdrop
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator
import io.github.vahuaer.vahqq.ui.navigation3.Route

/**
 * 分组页（QQ 原生分组）。根据 [LocalUiMode] 分发到 Material / Miuix 两套实现。
 *
 * QQ 9.2.55 原生没有标签，所以标签是本地功能：名称 + 成员 id 存在
 * [ContactTags]，成员仍取宿主真实联系人。
 */
@Composable
fun TagsScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val onBack: () -> Unit = { navigator.pop() }

    // 「分组」= QQ 原生分组（内核 BuddyListCategory）。宿主拿不到时回落到示例数据。
    var loading by remember { mutableStateOf(true) }
    var groups by remember { mutableStateOf<List<TagGroup>>(emptyList()) }
    var contactsById by remember { mutableStateOf<Map<String, ContactItem>>(emptyMap()) }
    LaunchedEffect(Unit) {
        val (host, contacts) = withContext(Dispatchers.IO) {
            (AppDataSources.hostPageSource?.loadFriendGroups()) to
                (AppDataSources.contactSource?.loadContacts().orEmpty())
        }
        groups = host ?: ContentRepository.tags
        contactsById = contacts.associateBy { it.id }
        loading = false
    }

    // 展开态：点分组行展开成员，再点收起；点成员跳资料页。
    var expandedIds by remember { mutableStateOf(setOf<String>()) }
    val onToggle: (TagGroup) -> Unit = { group ->
        expandedIds = if (group.id in expandedIds) expandedIds - group.id else expandedIds + group.id
    }
    val onMemberClick: (String) -> Unit = { contactId ->
        navigator.push(
            Route.ContactDetail(contactId = contactId),
        )
    }
    var viewing by remember { mutableStateOf<TagGroup?>(null) }

    when (LocalUiMode.current) {
        UiMode.Material -> TagsMaterial(
            tags = groups,
            onBack = onBack,
            expandedIds = expandedIds,
            onToggle = onToggle,
            onMemberClick = onMemberClick,
            avatarOf = { id -> contactsById[id]?.avatarPath },
        )

        UiMode.Miuix -> TagsMiuix(
            tags = groups,
            onBack = onBack,
            expandedIds = expandedIds,
            onToggle = onToggle,
            onMemberClick = onMemberClick,
            avatarOf = { id -> contactsById[id]?.avatarPath },
        )
    }

    when (LocalUiMode.current) {
        UiMode.Material -> {
            viewing?.let { group ->
                AlertDialog(
                    onDismissRequest = { viewing = null },
                    title = { Text(group.name) },
                    text = {
                        Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                            if (group.memberNames.isEmpty()) {
                                Text(text = stringResource(R.string.tags_members_empty))
                            } else {
                                group.memberNames.forEach { name ->
                                    Text(text = name, modifier = Modifier.padding(vertical = 4.dp))
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { viewing = null }) { Text(stringResource(R.string.tags_done)) }
                    },
                )
            }
        }

        UiMode.Miuix -> {
            // Miuix 风格下弹层也用 HyperOS 玻璃对话框（常驻组合，show 控制显隐）。
            val group = viewing
            GlassDialog(
                show = group != null,
                onDismissRequest = { viewing = null },
                backdrop = LocalPageBackdrop.current,
                title = group?.name.orEmpty(),
                summary = stringResource(R.string.tags_member_count, group?.memberNames?.size ?: 0),
            ) {
                Column(modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    if (group?.memberNames.isNullOrEmpty()) {
                        MiuixText(
                            text = stringResource(R.string.tags_members_empty),
                            style = MiuixTheme.textStyles.paragraph,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        group?.memberNames?.forEach { name ->
                            MiuixText(
                                text = name,
                                style = MiuixTheme.textStyles.main,
                                modifier = Modifier.padding(vertical = 5.dp),
                            )
                        }
                    }
                }
                GlassDialogButton(onClick = { viewing = null }, modifier = Modifier.fillMaxWidth()) {
                    MiuixText(text = stringResource(R.string.tags_done), style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}


/** 分组里成员 chip 的头像种子（没有真实头像时用首字 + 稳定色）。 */
internal fun tagMemberAvatarSeed(name: String): Int = name.hashCode() and 0x7fffffff
