package io.github.vahuaer.vahqq.ui.screen.profile

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.UserProfile
import io.github.vahuaer.vahqq.data.repository.ChatRepository
import io.github.vahuaer.vahqq.data.repository.SelfAvatar
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.ui.component.material.ExpressiveScaffold
import io.github.vahuaer.vahqq.ui.component.material.SegmentedColumn
import io.github.vahuaer.vahqq.ui.component.material.SegmentedListItem
import io.github.vahuaer.vahqq.ui.component.material.TonalCard
import io.github.vahuaer.vahqq.ui.component.material.expressiveTopAppBarColors
import io.github.vahuaer.vahqq.ui.navigation3.Navigator
import io.github.vahuaer.vahqq.ui.navigation3.Route

@Composable
fun ProfileMaterial(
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

    ExpressiveScaffold(
        topBar = {
            // 首页顶栏固定收起态：始终使用小标题 TopAppBar，不随滑动展开大标题。
            TopAppBar(
                // M3E 官方首页标题左边距 24dp：TopAppBar 默认约 16dp，这里补 8dp。
                title = {
                    Box(modifier = Modifier.padding(start = 8.dp)) {
                        Text(stringResource(R.string.profile))
                    }
                },
                colors = expressiveTopAppBarColors(),
                windowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                ),
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            // 与消息/联系人页一致：内容紧跟顶栏（此前多 4dp 间距，导致「我的」首卡离标题稍远）。
            ProfileHeaderMaterial(
                profile = profile,
                onEditClick = {
                            // 宿主形态：直接跳 QQ 自己的「编辑资料」页，改完由 QQ 自己保存上传；
                            // 独立 App 形态（source 为 null）才走我们自己的页面。
                            if (AppDataSources.hostPageSource?.openNativeEditProfile() != true) {
                                navigator.push(Route.EditProfile)
                            }
                        },
            )
            SegmentedColumn(
                content = listOf(
                    {
                        ProfileEntryMaterial(
                            icon = Icons.Filled.Folder,
                            title = stringResource(R.string.profile_files),
                            onClick = { navigator.push(Route.Files) },
                        )
                    },
                    {
                        ProfileEntryMaterial(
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
                    {
                        ProfileEntryMaterial(
                            icon = Icons.Filled.Apps,
                            title = stringResource(R.string.profile_services),
                            onClick = { navigator.push(Route.Services) },
                        )
                    },
                )
            )
            SegmentedColumn(
                content = listOf(
                    {
                        ProfileEntryMaterial(
                            icon = Icons.Filled.Settings,
                            title = stringResource(R.string.profile_settings),
                            supporting = stringResource(R.string.profile_settings_summary),
                            onClick = { navigator.push(Route.Settings) },
                        )
                    },
                    {
                        ProfileEntryMaterial(
                            icon = Icons.Filled.Info,
                            title = stringResource(R.string.profile_about),
                            supporting = stringResource(R.string.profile_about_summary),
                            onClick = { navigator.push(Route.About) },
                        )
                    },
                )
            )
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

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ProfileHeaderMaterial(
    profile: UserProfile,
    onEditClick: () -> Unit,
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
    TonalCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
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
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.profile_account_id, profile.timId),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = profile.signature.ifBlank { stringResource(R.string.profile_signature) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = onEditClick) {
                    Text(stringResource(R.string.profile_edit))
                }
            }
        }
    }
}

@Composable
private fun ProfileEntryMaterial(
    icon: ImageVector,
    title: String,
    supporting: String? = null,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        headlineContent = { Text(title) },
        supportingContent = supporting?.let { { Text(it) } },
        leadingContent = { Icon(imageVector = icon, contentDescription = null) },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
            )
        },
    )
}
