package io.github.vahuaer.vahqq.ui.component.bottombar

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.repository.SettingsRepositoryImpl
import io.github.vahuaer.vahqq.ui.LocalMainPagerState
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState

/**
 * 宽屏「Sidebar Style = Glass」：悬浮玻璃侧栏（对应 miuix example 的 GlassNavigationRail）。
 *
 * 与 [NavigationRailMiuix]（Original，独占一列）不同，玻璃侧栏**覆盖在页面之上**，
 * 因此调用方不应再为它预留一列宽度；展开/收起状态与 Original 共用 `navigationRailExpanded`。
 *
 * @param backdrop 页面内容采样源；为 null（关闭模糊 / 设备不支持 runtime shader）时回退纯色。
 */
@Composable
fun NavigationRailGlass(
    navigationBadge: NavigationBadgeState,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    state: GlassNavigationRailState = rememberGlassNavigationRailState(
        // 宽屏默认展开（对齐 miuix example 的 shouldExpandNavigationRail()）：
        // 折叠态是顶部那颗横向胶囊，展开态才是左侧栏。
        initialExpanded = true,
    ),
) {
    val mainState = LocalMainPagerState.current
    val settingsRepo = remember { SettingsRepositoryImpl() }
    LaunchedEffect(state.expanded) {
        settingsRepo.navigationRailExpanded = state.expanded
    }

    val items = BottomBarDestination.entries.map { destination ->
        GlassNavigationItem(
            icon = destination.icon,
            label = stringResource(destination.label),
            contentDescription = stringResource(destination.label),
            badge = navigationBadgeFor(destination.ordinal, navigationBadge),
        )
    }

    GlassNavigationRail(
        items = items,
        selectedIndex = mainState.selectedPage,
        onSelect = { index ->
            // 已在目标页时也回调（animateToPage 内部处理：消息页重复点击 → 跳下一个未读会话）
            mainState.animateToPage(index)
        },
        backdrop = backdrop,
        modifier = modifier.windowInsetsPadding(
            WindowInsets.systemBars.union(WindowInsets.displayCutout).only(
                WindowInsetsSides.Start + WindowInsetsSides.Vertical
            )
        ),
        state = state,
        expandContentDescription = stringResource(R.string.nav_rail_expand),
        collapseContentDescription = stringResource(R.string.nav_rail_collapse),
        defaultWindowInsetsPadding = false,
    )
}
