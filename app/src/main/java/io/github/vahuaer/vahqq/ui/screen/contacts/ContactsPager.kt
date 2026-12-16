package io.github.vahuaer.vahqq.ui.screen.contacts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import io.github.vahuaer.vahqq.data.model.ContactItem
import io.github.vahuaer.vahqq.data.repository.ChatRepository
import io.github.vahuaer.vahqq.data.repository.LiveContacts
import io.github.vahuaer.vahqq.data.source.AppDataSources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.component.SearchStatus
import androidx.compose.ui.platform.LocalContext
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.ui.navigation3.Navigator
import io.github.vahuaer.vahqq.ui.navigation3.Route

/**
 * 联系人页入口：按 [LocalUiMode] 分发到 Material / Miuix 两套列表形式。
 * 搜索状态提升到这里，切换页面时自动收起 Miuix 搜索浮层。
 */
@Composable
fun ContactsPager(
    @Suppress("UNUSED_PARAMETER") navigator: Navigator,
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
) {
    val context = LocalContext.current
    val liveSource = AppDataSources.contactSource
    var allContacts by remember { mutableStateOf(if (liveSource != null) emptyList() else ChatRepository.sampleContacts) }
    var groups by remember {
        mutableStateOf(if (liveSource != null) emptyList() else ChatRepository.groupedContacts())
    }

    // 宿主里异步拉取真实好友列表，并订阅后续刷新。
    LaunchedEffect(liveSource) {
        if (liveSource == null) return@LaunchedEffect
        withContext(Dispatchers.IO) { LiveContacts.refresh() }
        LiveContacts.flow.collect { contacts ->
            if (contacts != null) {
                allContacts = contacts
                groups = LiveContacts.grouped(contacts)
            }
        }
    }

    // 右上角「找人 / 找群」：优先拉宿主原生加好友页，拉不起来就用我们自己的加好友页兜底。
    val onAddContact: () -> Unit = {
        val launched = AppDataSources.hostPageSource?.openNativeAddContact() == true
        if (!launched) navigator.push(Route.AddFriend)
    }

    // 「频道」= 查看我加入的频道：先拉宿主 GPS 的频道列表，进我们自己的列表页；
    // 列表拿不到时退回切到原生频道 tab（老行为）。
    val onOpenGuild: () -> Unit = {
        val guilds = AppDataSources.hostPageSource?.loadJoinedGuilds()
        if (!guilds.isNullOrEmpty()) {
            navigator.push(Route.MyGuilds)
        } else {
            AppDataSources.nativeUiSource?.switchToNativeUi()
            val launched = AppDataSources.hostPageSource?.openNativeGuildHome() == true
            if (!launched) {
                android.widget.Toast.makeText(
                    context,
                    R.string.feature_coming_soon,
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    var materialSearchText by remember { mutableStateOf("") }
    var miuixSearchStatus by remember { mutableStateOf(SearchStatus(label = "")) }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            if (!miuixSearchStatus.isCollapsed()) {
                miuixSearchStatus = miuixSearchStatus.copy(
                    searchText = "",
                    current = SearchStatus.Status.COLLAPSED,
                )
            }
            materialSearchText = ""
        }
    }

    when (LocalUiMode.current) {
        UiMode.Miuix -> ContactsPagerMiuix(
            allContacts = allContacts,
            groups = groups,
            searchStatus = miuixSearchStatus,
            onSearchStatusChange = { status ->
                miuixSearchStatus = status
                materialSearchText = status.searchText
            },
            bottomInnerPadding = bottomInnerPadding,
            onAddContact = onAddContact,
            onOpenGuild = onOpenGuild,
        )

        UiMode.Material -> ContactsPagerMaterial(
            groups = groups,
            searchText = materialSearchText,
            onSearchTextChange = { materialSearchText = it },
            bottomInnerPadding = bottomInnerPadding,
            onAddContact = onAddContact,
            onOpenGuild = onOpenGuild,
        )
    }
}

/** 按名称 / 个性签名过滤联系人（大小写不敏感）。 */
internal fun filterContacts(contacts: List<ContactItem>, query: String): List<ContactItem> {
    if (query.isBlank()) return contacts
    return contacts.filter { contact ->
        contact.name.contains(query, ignoreCase = true) ||
            contact.signature.contains(query, ignoreCase = true)
    }
}
