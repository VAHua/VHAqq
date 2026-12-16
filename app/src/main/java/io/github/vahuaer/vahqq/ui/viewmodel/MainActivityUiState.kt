package io.github.vahuaer.vahqq.ui.viewmodel

import androidx.compose.runtime.Immutable
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.theme.AppSettings

@Immutable
data class MainActivityUiState(
    val appSettings: AppSettings,
    val pageScale: Float,
    val enableBlur: Boolean,
    val enableFloatingBottomBar: Boolean,
    val enableFloatingBottomBarBlur: Boolean,
    val enableLauncherFloatingToolbar: Boolean,
    val enableNavigationBadge: Boolean,
    val showTopAppBar: Boolean,
    val topAppBarStyle: Int,
    val showNavigationBar: Boolean,
    val navigationBarMode: Int,
    val floatingNavigationBarStyle: Int,
    val floatingNavigationBarPosition: Int,
    val navigationRailStyle: Int,
    val enableSwipeDismiss: Boolean,
    val pagerInterceptionMode: Int,
    val uiMode: UiMode,
)
