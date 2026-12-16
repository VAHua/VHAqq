package io.github.vahuaer.vahqq.ui.screen.chat

import android.content.Context
import android.widget.Toast
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.ui.navigation3.Navigator
import io.github.vahuaer.vahqq.ui.navigation3.Route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 点消息里 `@昵称` 时打开该成员的用户资料页。
 *
 * 消息文本里只有显示名，没有 uid，所以先用会话资料缓存（`loadChatInfoFast().members`）按名字找，
 * 找不到再去内核强制拉一次群成员（`loadGroupMembers`，可能慢，放 IO 线程）。
 * 都不行就 Toast 提示，不抛到 UI。
 */
internal fun openMentionProfile(
    context: Context,
    navigator: Navigator,
    scope: CoroutineScope,
    chatId: String,
    name: String,
    failedMessage: String,
    /** 消息元素里带的被 @ 人 uid（有就直接用，省一次成员列表查询）。 */
    uid: String = "",
) {
    val keyword = name.trim().removePrefix("@")
    if (chatId.isBlank() || keyword.isBlank()) return
    scope.launch {
        if (uid.isNotBlank()) {
            navigator.push(Route.ContactDetail(contactId = "", chatId = chatId, uid = uid, uin = ""))
            return@launch
        }
        val cached = AppDataSources.chatSource?.loadChatInfoFast(chatId)?.members
        var target = cached?.firstOrNull { it.name == keyword }
        if (target == null) {
            val all = withContext(Dispatchers.IO) {
                runCatching { AppDataSources.chatSource?.loadGroupMembers(chatId) }.getOrNull()
            }
            target = all?.firstOrNull { it.name == keyword }
                ?: all?.firstOrNull { it.name.startsWith(keyword) }
        }
        val targetUid = target?.uid.orEmpty()
        val uin = target?.uin.orEmpty()
        if (targetUid.isNotBlank() || uin.isNotBlank()) {
            navigator.push(
                Route.ContactDetail(contactId = "", chatId = chatId, uid = targetUid, uin = uin),
            )
        } else {
            Toast.makeText(context, failedMessage, Toast.LENGTH_SHORT).show()
        }
    }
}
