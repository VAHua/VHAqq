package io.github.vahuaer.vahqq.ui.screen.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.vahuaer.vahqq.data.model.ChatItem
import io.github.vahuaer.vahqq.data.model.ContactItem
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.component.ChatAvatar
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalPageBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog

/** 名片选择器的三种视图：最近聊天 / 只看好友 / 只看群聊。 */
private enum class CardShareView { Recent, Friends, Groups }

/**
 * 发送名片的选择器，布局对齐 QQ 原生「选择联系人」页（a4.jpg）：
 * 顶部「取消 + 选择联系人」，下面是搜索框、「选择好友 / 选择群聊」两行，
 * 再下面是「最近聊天」列表；点任意一项就把对应名片发到当前会话。
 *
 * 两套 UI 共用同一份内容，宿主分别是 Material `Dialog` 与 Miuix `GlassDialog`。
 */
@Composable
internal fun CardSharePicker(
    show: Boolean,
    recentChats: List<ChatItem>?,
    friends: List<ContactItem>?,
    onDismiss: () -> Unit,
    onPickFriend: (ContactItem) -> Unit,
    onPickGroup: (chatId: String, groupUin: Long, name: String) -> Unit,
) {
    if (!show) return
    when (LocalUiMode.current) {
        UiMode.Material -> Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                CardShareSheetBody(
                    recentChats = recentChats,
                    friends = friends,
                    onDismiss = onDismiss,
                    onPickFriend = onPickFriend,
                    onPickGroup = onPickGroup,
                    showHeader = true,
                )
            }
        }

        UiMode.Miuix -> GlassDialog(
            show = show,
            onDismissRequest = onDismiss,
            backdrop = LocalPageBackdrop.current,
            title = "选择联系人",
        ) {
            Box(modifier = Modifier.heightIn(max = 520.dp)) {
                CardShareSheetBody(
                    recentChats = recentChats,
                    friends = friends,
                    onDismiss = onDismiss,
                    onPickFriend = onPickFriend,
                    onPickGroup = onPickGroup,
                    showHeader = false,
                )
            }
        }
    }
}

@Composable
private fun CardShareSheetBody(
    recentChats: List<ChatItem>?,
    friends: List<ContactItem>?,
    onDismiss: () -> Unit,
    onPickFriend: (ContactItem) -> Unit,
    onPickGroup: (chatId: String, groupUin: Long, name: String) -> Unit,
    showHeader: Boolean = true,
) {
    var view by remember { mutableStateOf(CardShareView.Recent) }
    var keyword by remember { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶部：取消（右）+ 标题（居中）；Miuix 的 GlassDialog 自带标题，就不再画一遍。
        if (showHeader) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "选择联系人",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    modifier = Modifier.align(Alignment.Center),
                )
                Text(
                    text = "取消",
                    fontSize = 16.sp,
                    color = colors.onSurface,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clickable { onDismiss() },
                )
            }
        }

        // 搜索框
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .background(colors.surfaceContainerHigh, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (keyword.isEmpty()) {
                    Text(
                        text = "搜索",
                        fontSize = 15.sp,
                        color = colors.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.size(12.dp))

        val q = keyword.trim()
        val groupChats = recentChats.orEmpty().filter { it.isGroup }
        val friendContacts = friends.orEmpty()
        val recentRows = recentChats.orEmpty()

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            when (view) {
                CardShareView.Recent -> {
                    item {
                        CardShareEntryRow(label = "选择好友") { view = CardShareView.Friends }
                    }
                    item {
                        CardShareEntryRow(label = "选择群聊") { view = CardShareView.Groups }
                    }
                    item {
                        SectionHeader("最近聊天")
                    }
                    items(recentRows.filter {
                        q.isEmpty() || it.name.contains(q, ignoreCase = true)
                    }, key = { it.id }) { chat ->
                        CardShareChatRow(
                            chat = chat,
                            onClick = {
                                val gid = groupUinOf(chat.id)
                                if (chat.isGroup && gid > 0L) {
                                    onPickGroup(chat.id, gid, chat.name)
                                } else {
                                    val contact = friendContacts.firstOrNull {
                                        it.name == chat.name ||
                                            chat.id.endsWith(it.id.removePrefix("tim_friend_"))
                                    }
                                    if (contact != null) onPickFriend(contact)
                                }
                            },
                        )
                    }
                }

                CardShareView.Friends -> {
                    item {
                        SectionHeader("选择好友")
                    }
                    items(friendContacts.filter {
                        q.isEmpty() || it.name.contains(q, ignoreCase = true)
                    }, key = { it.id }) { contact ->
                        CardShareContactRow(contact = contact, onClick = { onPickFriend(contact) })
                    }
                }

                CardShareView.Groups -> {
                    item {
                        SectionHeader("选择群聊")
                    }
                    items(groupChats.filter {
                        q.isEmpty() || it.name.contains(q, ignoreCase = true)
                    }, key = { it.id }) { chat ->
                        CardShareChatRow(
                            chat = chat,
                            onClick = {
                                val gid = groupUinOf(chat.id)
                                if (gid > 0L) onPickGroup(chat.id, gid, chat.name)
                            },
                        )
                    }
                }
            }
        }
    }
}

/** `tim_2_1234567` / `tim_3_1234567` → 群号；其它返回 0。 */
internal fun groupUinOf(chatId: String): Long =
    chatId.substringAfterLast('_').toLongOrNull() ?: 0L

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp),
    )
}

@Composable
private fun CardShareEntryRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CardShareChatRow(chat: ChatItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChatAvatar(
            name = chat.name,
            seed = chat.avatarSeed,
            size = 40.dp,
            avatarPath = chat.avatarPath,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = chat.name,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CardShareContactRow(contact: ContactItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChatAvatar(
            name = contact.name,
            seed = contact.avatarSeed,
            size = 40.dp,
            avatarPath = contact.avatarPath,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = contact.name,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
