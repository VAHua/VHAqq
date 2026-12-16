package io.github.vahuaer.vahqq.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import io.github.vahuaer.vahqq.data.repository.ContactAvatar

/**
 * 列表行用的头像路径：本机自选的「他人头像」优先，否则回退宿主头像。
 *
 * 会话列表的 id 是 `tim_1_u_xxx`、联系人列表是 `tim_friend_u_xxx`，
 * [ContactAvatar.pick] 会按原 id 再按 uid 兜底查找，两处都能命中同一张图。
 */
@Composable
internal fun rememberContactAvatarPath(id: String, fallback: String?): String? {
    if (id.isBlank()) return fallback
    val context = LocalContext.current
    val map by ContactAvatar.flow.collectAsState()
    LaunchedEffect(Unit) { ContactAvatar.ensureLoaded(context) }
    return ContactAvatar.pick(map, id) ?: fallback
}
