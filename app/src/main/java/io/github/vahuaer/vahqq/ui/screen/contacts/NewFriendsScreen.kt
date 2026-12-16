package io.github.vahuaer.vahqq.ui.screen.contacts

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.FriendRequest
import io.github.vahuaer.vahqq.data.model.FriendRequestState
import io.github.vahuaer.vahqq.data.repository.ContentRepository
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator
import io.github.vahuaer.vahqq.ui.navigation3.Route
import io.github.vahuaer.vahqq.ui.UiMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 新的朋友页入口：按 [LocalUiMode] 分发到 Material / Miuix 两套实现。
 *
 * 宿主（QQ 进程）里从 [AppDataSources.friendManageSource]?.loadFriendRequests 拉真实好友申请，
 * 接受/拒绝走 approveFriendRequest（成功后重新拉列表）；独立 App 保持示例数据。
 */
@Composable
fun NewFriendsScreen() {
    val context = LocalContext.current
    val friendManageSource = AppDataSources.friendManageSource
    val isHost = friendManageSource != null
    val scope = rememberCoroutineScope()
    val failedMessage = stringResource(R.string.group_manage_failed)
    var requests by remember {
        mutableStateOf(if (isHost) emptyList() else ContentRepository.friendRequests)
    }
    var loading by remember { mutableStateOf(isHost) }
    var loadFailed by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    // 逐行（按 listKey）标记「正在提交」，避免同一行连点重复发请求，也避免一处操作锁住全列表。
    var busyKeys by remember { mutableStateOf(emptySet<String>()) }
    // 本地已处理但宿主还没同步回来的状态：服务端有延迟时，重新拉列表会把行刷回「接受/拒绝」按钮，
    // 所以这里记一份覆盖值，等宿主也报出非 pending 状态时再丢掉。
    var localStates by remember { mutableStateOf(emptyMap<String, FriendRequestState>()) }

    fun applyLocalStates(list: List<FriendRequest>): List<FriendRequest> =
        list.map { item ->
            val local = localStates[item.listKey]
            if (local != null && item.state == FriendRequestState.PENDING) {
                item.copy(state = local)
            } else {
                item
            }
        }

    LaunchedEffect(refreshTick) {
        if (!isHost) {
            requests = dedupeFriendRequests(ContentRepository.friendRequests)
            loading = false
            loadFailed = false
            return@LaunchedEffect
        }
        loading = requests.isEmpty()
        loadFailed = false
        val loaded = withContext(Dispatchers.IO) {
            runCatching { friendManageSource?.loadFriendRequests() }.getOrNull()
        }
        if (loaded != null) {
            val deduped = dedupeFriendRequests(loaded)
            // 宿主已经报出非 pending 的状态，说明服务端确认过了，覆盖值可以退役。
            localStates = localStates.filterKeys { key ->
                deduped.firstOrNull { it.listKey == key }?.state == FriendRequestState.PENDING
            }
            requests = applyLocalStates(deduped)
            loadFailed = false
        } else if (requests.isEmpty()) {
            loadFailed = true
        }
        loading = false
    }


    /** 只改对应方向的那一行（同一 uid 的「发出」行不能被「收到」行的操作带上）。 */
    fun setState(key: String, state: FriendRequestState) {
        requests = requests.map { item ->
            if (item.listKey == key) item.copy(state = state) else item
        }
        localStates = localStates + (key to state)
    }

    /** 失败回滚：把行还原成操作前的状态，并清掉覆盖值。 */
    fun rollback(key: String, before: FriendRequestState) {
        requests = requests.map { item ->
            if (item.listKey == key) item.copy(state = before) else item
        }
        localStates = localStates - key
    }

    val onRespond: (FriendRequest, Boolean) -> Unit = { request, accept ->
        val key = request.listKey
        val target = if (accept) FriendRequestState.ACCEPTED else FriendRequestState.REJECTED
        if (!isHost) {
            // 独立 App：仅本地更新状态，不发网络请求。
            setState(key, target)
        } else if (key !in busyKeys) {
            val before = request.state
            busyKeys = busyKeys + key
            // 乐观更新：先让行变成「已同意/已拒绝」，再等宿主确认；
            // 失败就把这一行还原成操作前的状态，并给明确提示。
            setState(key, target)
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        friendManageSource?.approveFriendRequest(
                            uid = request.uid,
                            uin = request.uin,
                            accept = accept,
                        ) ?: false
                    }.getOrDefault(false)
                }
                busyKeys = busyKeys - key
                if (ok) {
                    // 宿主确认后再拉一次，把服务端可能改写过的状态（如需要验证）同步回来。
                    refreshTick += 1
                } else {
                    rollback(key, before)
                    Toast.makeText(context, failedMessage, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // 「添加好友」：宿主里直接开原生找人/找群页（带 QQ 的搜索与推荐），
    // 独立 App 或宿主失败时回落到我们自己的 AddFriend 页。
    val navigator = LocalNavigator.current
    val onAddFriend: () -> Unit = {
        val opened = AppDataSources.hostPageSource?.openNativeAddContact() == true
        if (!opened) navigator.push(Route.AddFriend)
    }

    // 点某条申请 → 打开对方资料（能拿到 uid 就按 uid，否则按 uin）。
    val onOpenRequest: (FriendRequest) -> Unit = { request ->
        navigator.push(
            Route.ContactDetail(
                contactId = "",
                uid = request.uid,
                uin = request.uin,
            ),
        )
    }

    when (LocalUiMode.current) {
        UiMode.Material -> NewFriendsMaterial(
            requests = requests,
            loading = loading,
            loadFailed = loadFailed,
            onAddFriend = onAddFriend,
            onClickRequest = onOpenRequest,
            onRetry = { refreshTick += 1 },
            onAccept = { onRespond(it, true) },
            onReject = { onRespond(it, false) },
        )

        UiMode.Miuix -> NewFriendsMiuix(
            requests = requests,
            loading = loading,
            loadFailed = loadFailed,
            onAddFriend = onAddFriend,
            onClickRequest = onOpenRequest,
            onRetry = { refreshTick += 1 },
            onAccept = { onRespond(it, true) },
            onReject = { onRespond(it, false) },
        )
    }
}

/**
 * 好友申请列表的规整：**去重 + 排序**。
 *
 * 去重键是 [FriendRequest.listKey]（方向 + 用户），因为同一个人可能同时有「收到」和「发出」两条；
 * 只按 uid 去重会误删一条，只按 id 当 key 会撞键。
 * 排序遵循「待处理优先 → 新申请优先」。
 *
 * 桥接层（`QqBridge.loadFriendRequests`）已经做过一次同样的规整，这里再做一次是防御：
 * 遍历填充与订阅推送两条路径都会进到 UI，重复项会让接受/拒绝改错行。
 */
internal fun dedupeFriendRequests(requests: List<FriendRequest>): List<FriendRequest> =
    requests
        .sortedWith(compareBy({ it.state != FriendRequestState.PENDING }, { -it.timeMillis }))
        .distinctBy { it.listKey }
