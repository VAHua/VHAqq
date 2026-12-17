package io.github.vahuaer.vahqq.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults.flingBehavior
import androidx.compose.foundation.pager.PagerDefaults.pageNestedScrollConnection
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.vahuaer.vahqq.BuildConfig
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.repository.ChatRepository
import io.github.vahuaer.vahqq.ui.component.bottombar.BottomBar
import io.github.vahuaer.vahqq.ui.component.bottombar.MainPagerState
import io.github.vahuaer.vahqq.ui.component.bottombar.NavigationBadgeState
import io.github.vahuaer.vahqq.ui.component.bottombar.SideRail
import io.github.vahuaer.vahqq.ui.component.bottombar.rememberMainPagerState
import io.github.vahuaer.vahqq.ui.component.bottombar.useNavigationRail
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator
import io.github.vahuaer.vahqq.ui.navigation3.Navigator
import io.github.vahuaer.vahqq.ui.navigation3.Route
import io.github.vahuaer.vahqq.ui.navigation3.rememberNavigator
import io.github.vahuaer.vahqq.ui.screen.about.AboutScreen
import io.github.vahuaer.vahqq.ui.screen.chat.ChatDetailScreen
import io.github.vahuaer.vahqq.ui.screen.forward.ForwardScreen
import io.github.vahuaer.vahqq.ui.screen.chat.ChatInfoScreen
import io.github.vahuaer.vahqq.ui.screen.chat.ChatMembersScreen
import io.github.vahuaer.vahqq.ui.screen.chat.AddFriendScreen
import io.github.vahuaer.vahqq.ui.screen.chat.ScanQrScreen
import io.github.vahuaer.vahqq.ui.screen.chat.AddFriendVerifyScreen
import io.github.vahuaer.vahqq.ui.screen.chat.ChatSearchScreen
import io.github.vahuaer.vahqq.ui.screen.search.GlobalSearchScreen
import io.github.vahuaer.vahqq.ui.screen.chat.CreateGroupScreen
import io.github.vahuaer.vahqq.ui.screen.chat.ChatNoticeDetailScreen
import io.github.vahuaer.vahqq.ui.screen.chat.GroupFilesScreen
import io.github.vahuaer.vahqq.ui.screen.chat.ChatNoticeScreen
import io.github.vahuaer.vahqq.ui.screen.chat.ChatPager
import io.github.vahuaer.vahqq.ui.screen.chat.ChatImageScreen
import io.github.vahuaer.vahqq.ui.screen.chat.GroupAssistantScreen
import io.github.vahuaer.vahqq.ui.screen.chat.ChatRecordScreen
import io.github.vahuaer.vahqq.ui.screen.chat.ChatVideoScreen
import io.github.vahuaer.vahqq.ui.screen.colorpalette.ColorPaletteScreen
import io.github.vahuaer.vahqq.ui.screen.contacts.ContactDetailScreen
import io.github.vahuaer.vahqq.ui.screen.contacts.ContactsPager
import io.github.vahuaer.vahqq.ui.screen.contacts.GroupChatsScreen
import io.github.vahuaer.vahqq.ui.screen.contacts.NewFriendsScreen
import io.github.vahuaer.vahqq.ui.screen.contacts.OfficialAccountsScreen
import io.github.vahuaer.vahqq.ui.screen.contacts.MyGuildsScreen
import io.github.vahuaer.vahqq.ui.screen.contacts.TagsScreen
import io.github.vahuaer.vahqq.ui.screen.profile.EditProfileScreen
import io.github.vahuaer.vahqq.ui.screen.profile.FilesScreen
import io.github.vahuaer.vahqq.ui.screen.profile.ProfilePager
import io.github.vahuaer.vahqq.ui.screen.profile.ServicesScreen
import io.github.vahuaer.vahqq.ui.screen.profile.WalletScreen
import io.github.vahuaer.vahqq.ui.screen.settings.SettingPager
import io.github.vahuaer.vahqq.ui.theme.LocalColorMode
import io.github.vahuaer.vahqq.ui.theme.LocalEnableBlur
import io.github.vahuaer.vahqq.ui.theme.LocalEnableFloatingBottomBar
import io.github.vahuaer.vahqq.ui.theme.LocalEnableFloatingBottomBarBlur
import io.github.vahuaer.vahqq.ui.theme.LocalEnableLauncherFloatingToolbar
import io.github.vahuaer.vahqq.ui.theme.LocalEnableNavigationBadge
import io.github.vahuaer.vahqq.ui.theme.LocalShowNavigationBar
import io.github.vahuaer.vahqq.ui.theme.LocalShowTopAppBar
import io.github.vahuaer.vahqq.ui.theme.LocalTopAppBarStyle
import io.github.vahuaer.vahqq.ui.theme.LocalFloatingNavigationBarPosition
import io.github.vahuaer.vahqq.ui.theme.LocalFloatingNavigationBarStyle
import io.github.vahuaer.vahqq.ui.theme.LocalNavigationBarMode
import io.github.vahuaer.vahqq.ui.theme.ModernQQTheme
import io.github.vahuaer.vahqq.ui.util.rememberBlurBackdrop
import io.github.vahuaer.vahqq.ui.util.rememberContentReady
import io.github.vahuaer.vahqq.ui.viewmodel.MainActivityViewModel
import io.github.vahuaer.vahqq.ui.viewmodel.MainPagerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride

/**
 * ModernQQ 的根 Compose 内容。
 *
 * 独立 App（[MainActivity]）与 Xposed 宿主（QQ 进程里的 ComposeView）共用这一份 UI：
 * 宿主侧通过 [io.github.vahuaer.vahqq.xposed.UiHost] 提供模块 Resources / Context / 只读远端设置。
 */
@androidx.compose.runtime.Composable
fun ModernQQRoot(
    viewModel: MainActivityViewModel,
    qaRoute: String? = null,
    onDarkModeChanged: (Boolean) -> Unit = {},
    onContentReady: () -> Unit = {},
    monetContext: android.content.Context? = null,
    activityResultRegistryOwner: androidx.activity.result.ActivityResultRegistryOwner? = null,
) {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val selectedMainPage by viewModel.selectedMainPage.collectAsStateWithLifecycle()
        val appSettings = uiState.appSettings
        val uiMode = uiState.uiMode
        val darkMode = appSettings.colorMode.isDark ||
            (appSettings.colorMode.isSystem && isSystemInDarkTheme())

        LaunchedEffect(darkMode) { onDarkModeChanged(darkMode) }

        // 独立 App（未注入 QQ）启动后只展示「关于」页；注入形态仍从会话列表开始。
        val startRoute = if (io.github.vahuaer.vahqq.data.source.AppDataSources.chatSource == null) {
            Route.About
        } else {
            Route.Main
        }
        val navigator = rememberNavigator(startRoute)
        // 通知点击跳转：QqUiHook 从 Intent 里取出会话 id 后在这里消费并打开聊天页。
        val pendingChatId by
            io.github.vahuaer.vahqq.data.source.NavigationRequests.requests.collectAsStateWithLifecycle()
        LaunchedEffect(pendingChatId) {
            val id = pendingChatId ?: return@LaunchedEffect
            io.github.vahuaer.vahqq.data.source.NavigationRequests.consume(id)
            navigator.push(Route.ChatDetail(id))
        }
        // 前后台状态（通知/后台提醒用来判断是否需要在通知栏提醒）。
        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                when (event) {
                    androidx.lifecycle.Lifecycle.Event.ON_START ->
                        io.github.vahuaer.vahqq.data.source.AppUiState.isForeground = true
                    androidx.lifecycle.Lifecycle.Event.ON_STOP ->
                        io.github.vahuaer.vahqq.data.source.AppUiState.isForeground = false
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        val context = LocalContext.current
        val uriHandler = LocalUriHandler.current
        val systemDensity = LocalDensity.current
        val density = remember(systemDensity, uiState.pageScale) {
            Density(systemDensity.density * uiState.pageScale, systemDensity.fontScale)
        }

        CompositionLocalProvider(
            LocalUriHandler provides object : UriHandler {
                override fun openUri(uri: String) {
                    try {
                        uriHandler.openUri(uri)
                    } catch (_: IllegalArgumentException) {
                        Toast.makeText(context, R.string.external_link_open_failed, Toast.LENGTH_SHORT)
                            .show()
                    }
                }
            },
            LocalNavigator provides navigator,
            LocalDensity provides density,
            LocalColorMode provides appSettings.colorMode.value,
            LocalEnableBlur provides uiState.enableBlur,
            LocalEnableFloatingBottomBar provides uiState.enableFloatingBottomBar,
            LocalEnableFloatingBottomBarBlur provides uiState.enableFloatingBottomBarBlur,
            LocalEnableLauncherFloatingToolbar provides uiState.enableLauncherFloatingToolbar,
            LocalEnableNavigationBadge provides uiState.enableNavigationBadge,
            LocalShowTopAppBar provides uiState.showTopAppBar,
            LocalTopAppBarStyle provides uiState.topAppBarStyle,
            LocalShowNavigationBar provides uiState.showNavigationBar,
            LocalNavigationBarMode provides uiState.navigationBarMode,
            LocalFloatingNavigationBarStyle provides uiState.floatingNavigationBarStyle,
            LocalFloatingNavigationBarPosition provides uiState.floatingNavigationBarPosition,
            io.github.vahuaer.vahqq.ui.theme.LocalNavigationRailStyle provides uiState.navigationRailStyle,
            LocalUiMode provides uiMode,
            io.github.vahuaer.vahqq.ui.theme.LocalMonetContext provides monetContext,
            androidx.activity.compose.LocalActivityResultRegistryOwner provides
                (activityResultRegistryOwner
                    ?: requireNotNull(androidx.activity.compose.LocalActivityResultRegistryOwner.current)),
        ) {
            ModernQQTheme(appSettings = appSettings, uiMode = uiMode) {
                val swipeDismiss = if (uiState.enableSwipeDismiss) {
                    if (LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) {
                        NavSwipeDirection.RightToLeft
                    } else {
                        NavSwipeDirection.LeftToRight
                    }
                } else {
                    NavSwipeDirection.None
                }
                val mainScreenEntry = @Composable {
                    MainScreen(
                        initialPage = selectedMainPage,
                        pagerInterceptionMode = uiState.pagerInterceptionMode,
                        onPageChanged = viewModel::setSelectedMainPage,
                    )
                }

                // 根级返回兜底：NavDisplay 内部返回处理器未生效（或不同 QQ/系统版本手势分发差异）时，
                // 只要返回栈里还有上一页就由这里 pop，绝不把聊天页的返回直接退到桌面。
                NavigationBackHandler(
                    state = rememberNavigationEventState(NavigationEventInfo.None),
                    isBackEnabled = navigator.backStackSize() > 1,
                    onBackCompleted = { navigator.pop() },
                )

                val navDisplay = @Composable {
                    NavDisplay(
                        backStack = navigator.backStack,
                        effects = NavDisplayEffects(cornerClipRadius = rememberNavSystemCornerRadius()),
                        onBack = { navigator.pop() },
                    ) {
                        entry<Route.Main>(swipeDismiss = swipeDismiss) { mainScreenEntry() }
                        entry<Route.Settings>(swipeDismiss = swipeDismiss) { SettingPager(navigator) }
                        entry<Route.ColorPalette>(swipeDismiss = swipeDismiss) { ColorPaletteScreen() }
                        entry<Route.About>(swipeDismiss = swipeDismiss) { AboutScreen() }
                        entry<Route.ChatDetail>(swipeDismiss = swipeDismiss) { key ->
                            ChatDetailScreen(key.chatId, key.jumpToSeq, key.jumpToMsgId)
                        }
                        entry<Route.GroupAssistant>(swipeDismiss = swipeDismiss) {
                            GroupAssistantScreen()
                        }
                        entry<Route.ForwardGroupAssistant>(swipeDismiss = swipeDismiss) { key ->
                            GroupAssistantScreen(
                                forwardSrcChatId = key.srcChatId,
                                forwardMsgIds = key.msgIds,
                                forwardPreview = key.preview,
                            )
                        }
                        entry<Route.ChatSearch>(swipeDismiss = swipeDismiss) { key ->
                            ChatSearchScreen(key.chatId)
                        }
                        entry<Route.GlobalSearch>(swipeDismiss = swipeDismiss) { key ->
                            GlobalSearchScreen(initialKeyword = key.keyword)
                        }
                        entry<Route.AddFriend>(swipeDismiss = swipeDismiss) { AddFriendScreen() }
                        entry<Route.ScanQr>(swipeDismiss = swipeDismiss) {
                            ScanQrScreen(onClose = { navigator.pop() })
                        }
                        entry<Route.AddFriendVerify>(swipeDismiss = swipeDismiss) { key ->
                            AddFriendVerifyScreen(
                                uid = key.uid,
                                uin = key.uin,
                                name = key.name,
                                detail = key.detail,
                                phone = key.phone,
                                token = key.token,
                            )
                        }
                        entry<Route.CreateGroup>(swipeDismiss = swipeDismiss) { CreateGroupScreen() }
                        entry<Route.ChatInfo>(swipeDismiss = swipeDismiss) { key ->
                            ChatInfoScreen(key.chatId)
                        }
                        entry<Route.ChatMembers>(swipeDismiss = swipeDismiss) { key ->
                            ChatMembersScreen(key.chatId)
                        }
                        entry<Route.ChatNotice>(swipeDismiss = swipeDismiss) { key ->
                            ChatNoticeScreen(key.chatId)
                        }
                        entry<Route.ChatNoticeDetail>(swipeDismiss = swipeDismiss) { key ->
                            ChatNoticeDetailScreen(key.chatId, key.noticeId)
                        }
                        entry<Route.ChatFiles>(swipeDismiss = swipeDismiss) { key ->
                            GroupFilesScreen(
                                chatId = key.chatId,
                                initialFolderId = key.folderId,
                                initialFolderName = key.folderName,
                            )
                        }
                        entry<Route.ChatRecord>(swipeDismiss = swipeDismiss) { key ->
                            ChatRecordScreen(
                                chatId = key.chatId,
                                msgId = key.msgId,
                                elementId = key.elementId,
                                parentMsgId = key.parentMsgId,
                                rootMsgId = key.rootMsgId,
                            )
                        }
                        entry<Route.Forward>(swipeDismiss = swipeDismiss) { key ->
                            ForwardScreen(key.srcChatId, key.msgIds, key.preview)
                        }
                        entry<Route.ChatImage>(swipeDismiss = swipeDismiss) { key ->
                            ChatImageScreen(
                                imagePath = key.imagePath,
                                chatId = key.chatId,
                                msgId = key.msgId,
                                elementId = key.elementId,
                                isVideo = key.isVideo,
                                videoPath = key.videoPath,
                                videoWidth = key.videoWidth,
                                videoHeight = key.videoHeight,
                            )
                        }
                        entry<Route.ChatVideo>(swipeDismiss = swipeDismiss) { key ->
                            ChatVideoScreen(
                                videoPath = key.videoPath,
                                thumbnailPath = key.thumbnailPath,
                                chatId = key.chatId,
                                msgId = key.msgId,
                                elementId = key.elementId,
                                videoWidth = key.videoWidth,
                                videoHeight = key.videoHeight,
                            )
                        }
                        entry<Route.ContactDetail>(swipeDismiss = swipeDismiss) { key ->
                            ContactDetailScreen(
                                contactId = key.contactId,
                                chatId = key.chatId,
                                uid = key.uid,
                                uin = key.uin,
                            )
                        }
                        entry<Route.NewFriends>(swipeDismiss = swipeDismiss) { NewFriendsScreen() }
                        entry<Route.GroupChats>(swipeDismiss = swipeDismiss) { GroupChatsScreen() }
                        entry<Route.Tags>(swipeDismiss = swipeDismiss) { TagsScreen() }
                        entry<Route.MyGuilds>(swipeDismiss = swipeDismiss) { MyGuildsScreen() }
                        entry<Route.OfficialAccounts>(swipeDismiss = swipeDismiss) { OfficialAccountsScreen() }
                        entry<Route.EditProfile>(swipeDismiss = swipeDismiss) { EditProfileScreen() }
                        entry<Route.Files>(swipeDismiss = swipeDismiss) { FilesScreen() }
                        entry<Route.Wallet>(swipeDismiss = swipeDismiss) { WalletScreen() }
                        entry<Route.Services>(swipeDismiss = swipeDismiss) { ServicesScreen() }
                    }
                }

                // 调试/QA 用：debug 包可以通过 intent extra 直接深链到某个页面：
                // adb shell am start -n <pkg>/io.github.vahuaer.vahqq.ui.MainActivity --es qa_route wallet
                if (BuildConfig.DEBUG && qaRoute != null) {
                    LaunchedEffect(qaRoute) {
                        when (qaRoute) {
                            "chat" -> navigator.push(Route.ChatDetail("chat_project"))
                            "chatinfo" -> navigator.push(Route.ChatInfo("chat_project"))
                            "contact" -> navigator.push(Route.ContactDetail("c_baba"))
                            "newfriends" -> navigator.push(Route.NewFriends)
                            "groupchats" -> navigator.push(Route.GroupChats)
                            "tags" -> navigator.push(Route.Tags)
                            "official" -> navigator.push(Route.OfficialAccounts)
                            "editprofile" -> navigator.push(Route.EditProfile)
                            "files" -> navigator.push(Route.Files)
                            "wallet" -> navigator.push(Route.Wallet)
                            "services" -> navigator.push(Route.Services)
                            "settings" -> navigator.push(Route.Settings)
                            "theme" -> navigator.push(Route.ColorPalette)
                            "about" -> navigator.push(Route.About)
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (uiMode) {
                        UiMode.Material -> androidx.compose.material3.Scaffold(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) { navDisplay() }

                        UiMode.Miuix -> Scaffold { navDisplay() }
                    }
                }
                SideEffect { onContentReady() }
            }
        }
}
