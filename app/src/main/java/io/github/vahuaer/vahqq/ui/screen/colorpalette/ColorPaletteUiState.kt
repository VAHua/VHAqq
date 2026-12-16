package io.github.vahuaer.vahqq.ui.screen.colorpalette

import androidx.compose.runtime.Immutable
import io.github.vahuaer.vahqq.ui.theme.PaletteStyle
import io.github.vahuaer.vahqq.ui.theme.ColorSpecVersion
import io.github.vahuaer.vahqq.ui.screen.settings.SettingsUiState
import io.github.vahuaer.vahqq.ui.theme.ColorMode

@Immutable
data class ColorPaletteUiState(
    val uiState: SettingsUiState,
    val currentColorMode: ColorMode,
    val currentPaletteStyle: PaletteStyle,
    val currentColorSpec: ColorSpecVersion,
)

@Immutable
data class ColorPaletteScreenActions(
    val onBack: () -> Unit,
    val onSetThemeMode: (Int) -> Unit,
    val onSetMiuixMonet: (Boolean) -> Unit,
    val onSetKeyColor: (Int) -> Unit,
    val onSetColorMode: (ColorMode) -> Unit,
    val onSetColorStyle: (String) -> Unit,
    val onSetColorSpec: (String) -> Unit,
    val onSetEnableBlur: (Boolean) -> Unit,
    val onSetEnableFloatingBottomBar: (Boolean) -> Unit,
    val onSetEnableFloatingBottomBarBlur: (Boolean) -> Unit,
    val onSetEnableLauncherFloatingToolbar: (Boolean) -> Unit,
    val onSetEnableNavigationBadge: (Boolean) -> Unit,
    val onSetShowTopAppBar: (Boolean) -> Unit,
    val onSetTopAppBarStyle: (Int) -> Unit,
    val onSetShowNavigationBar: (Boolean) -> Unit,
    val onSetNavigationBarMode: (Int) -> Unit,
    val onSetFloatingNavigationBarStyle: (Int) -> Unit,
    val onSetFloatingNavigationBarPosition: (Int) -> Unit,
    val onSetNavigationRailStyle: (Int) -> Unit,
    val onSetEnablePredictiveBack: (Boolean) -> Unit,
    val onSetEnableSwipeDismiss: (Boolean) -> Unit,
    val onSetPagerInterceptionMode: (Int) -> Unit,
    val onSetPageScale: (Float) -> Unit,
)
