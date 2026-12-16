package io.github.vahuaer.vahqq.ui.screen.profile

import androidx.compose.foundation.background
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.UserProfile
import io.github.vahuaer.vahqq.data.repository.ChatRepository
import io.github.vahuaer.vahqq.data.repository.SelfAvatar
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalPageBackdrop
import io.github.vahuaer.vahqq.ui.component.miuix.glass.rememberPageBackdrop
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.CardItem
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.HyperTopAppBar
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.groupedCardItems
import io.github.vahuaer.vahqq.ui.navigation3.Navigator
import io.github.vahuaer.vahqq.ui.navigation3.Route
import io.github.vahuaer.vahqq.ui.theme.LocalEnableBlur
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 「我的」页 Miuix 实现：资料头卡 + HyperOS4 分段卡片入口（收藏/文件/钱包/服务、设置/主题/关于）。
 */
@Composable
fun ProfileMiuix(
    navigator: Navigator,
    bottomInnerPadding: Dp,
) {
    // 资料随 LiveProfile 刷新：从 QQ 原生资料页改完昵称/头像回来，这里会跟着变。
    val liveProfile by io.github.vahuaer.vahqq.data.repository.LiveProfile.flow.collectAsState()
    val profile = liveProfile ?: ChatRepository.profile
    // 每次回到「我的」页重新拉一次（宿主里才有真实资料；独立 App 会失败返回 false）。
    LaunchedEffect(Unit) {
        val hostSource = io.github.vahuaer.vahqq.data.source.AppDataSources.hostPageSource
        android.util.Log.i(
            "ModernQQ",
            "profileRefresh: source=${hostSource != null} ok=${hostSource?.refreshSelfProfile()}",
        )
    }

    val context = LocalContext.current
    // 自选头像：SelfAvatar.flow 一变就跟着换（换头像后无需重启）。
    val selfAvatarPath by SelfAvatar.flow.collectAsState()
    LaunchedEffect(Unit) { SelfAvatar.ensureLoaded(context) }
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val enableBlur = LocalEnableBlur.current
    // Phase 2e：页面级 Glass 采样 backdrop；关闭模糊/无 runtime shader 时为 null → 纯色回退。
    val backdrop = rememberPageBackdrop(enableBlur)

    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        Scaffold(
            topBar = {
                HyperTopAppBar(
                    title = stringResource(R.string.profile),
                    isContentScrolled = listState.canScrollBackward,
                    backdrop = backdrop,
                    scrollBehavior = scrollBehavior,
                    expandable = false,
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
                item(key = "header") {
                    ProfileHeaderMiuix(
                        profile = profile,
                        onEditClick = {
                            // 宿主形态：直接跳 QQ 自己的「编辑资料」页，改完由 QQ 自己保存上传；
                            // 独立 App 形态（source 为 null）才走我们自己的页面。
                            if (AppDataSources.hostPageSource?.openNativeEditProfile() != true) {
                                navigator.push(Route.EditProfile)
                            }
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(top = 12.dp),
                    )
                }
                // HyperOS4 分组卡片：快捷入口合并为 squircle 分段卡片。
                groupedCardItems(
                    keyPrefix = "profileQuick",
                    outerTopPadding = 6.dp,
                    outerBottomPadding = 6.dp,
                    items = listOf(
                        CardItem("files") {
                            ProfileEntryMiuix(
                                icon = Icons.Filled.Folder,
                                title = stringResource(R.string.profile_files),
                                onClick = { navigator.push(Route.Files) },
                            )
                        },
                        CardItem("wallet") {
                            ProfileEntryMiuix(
                                icon = Icons.Filled.AccountBalanceWallet,
                                title = stringResource(R.string.profile_wallet),
                                onClick = {
                                // 宿主形态直接开 QQ 自己的钱包页（QPublicFragmentActivity + QWalletHomeFragment），
                                // 独立 App 形态才用我们自己的钱包页。
                                if (AppDataSources.hostPageSource?.openNativeWallet() != true) {
                                    navigator.push(Route.Wallet)
                                }
                            },
                            )
                        },
                        CardItem("services") {
                            ProfileEntryMiuix(
                                icon = Icons.Filled.Apps,
                                title = stringResource(R.string.profile_services),
                                onClick = { navigator.push(Route.Services) },
                            )
                        },
                    ),
                )
                groupedCardItems(
                    keyPrefix = "profileSettings",
                    outerTopPadding = 0.dp,
                    outerBottomPadding = 6.dp,
                    items = listOf(
                        CardItem("settings") {
                            ProfileEntryMiuix(
                                icon = Icons.Filled.Settings,
                                title = stringResource(R.string.profile_settings),
                                summary = stringResource(R.string.profile_settings_summary),
                                onClick = { navigator.push(Route.Settings) },
                            )
                        },
                        CardItem("about") {
                            ProfileEntryMiuix(
                                icon = Icons.Filled.Info,
                                title = stringResource(R.string.profile_about),
                                summary = stringResource(R.string.profile_about_summary),
                                onClick = { navigator.push(Route.About) },
                            )
                        },
                    ),
                )
                item(key = "bottom_padding") {
                    Spacer(
                        Modifier.height(
                            bottomInnerPadding +
                                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
                                    8.dp
                        )
                    )
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ProfileHeaderMiuix(
    profile: UserProfile,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 自选头像（本机换过的图）优先于宿主真实头像。
    val selfContext = LocalContext.current
    val selfAvatarPath by SelfAvatar.flow.collectAsState()
    LaunchedEffect(Unit) { SelfAvatar.ensureLoaded(selfContext) }
    // 长按头像 = 换本地头像（只本机生效，见 QqBridge.setSelfAvatar 注释）。
    val avatarSavedHint = stringResource(R.string.edit_profile_avatar_saved)
    val avatarFailedHint = stringResource(R.string.edit_profile_avatar_failed)
    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val saved = SelfAvatar.save(selfContext, uri)
        Toast.makeText(
            selfContext,
            if (saved != null) avatarSavedHint else avatarFailedHint,
            Toast.LENGTH_SHORT,
        ).show()
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                // 不裁圆：在线小绿点画在头像圆外，clip 会把它切掉。
                modifier = Modifier
                    .combinedClickable(
                        onClick = {},
                        onLongClick = {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ),
            ) {
                ProfileAvatar(
                    name = profile.name,
                    avatarSeed = profile.avatarSeed,
                    isOnline = profile.isOnline,
                    size = 64.dp,
                    avatarPath = selfAvatarPath ?: profile.avatarPath,
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name,
                    fontSize = 20.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.profile_account_id, profile.timId),
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 2.dp),
                    maxLines = 1,
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = profile.signature.ifBlank { stringResource(R.string.profile_signature) },
                fontSize = 13.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            TextButton(
                text = stringResource(R.string.profile_edit),
                onClick = onEditClick,
            )
        }
    }
}

@Composable
private fun ProfileEntryMiuix(
    icon: ImageVector,
    title: String,
    summary: String? = null,
    onClick: () -> Unit,
) {
    ArrowPreference(
        title = title,
        summary = summary,
        startAction = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.padding(end = 6.dp),
                tint = colorScheme.onBackground,
            )
        },
        onClick = onClick,
    )
}
