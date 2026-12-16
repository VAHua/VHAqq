package io.github.vahuaer.vahqq.ui.screen.about

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator
import io.github.vahuaer.vahqq.ui.viewmodel.SettingsViewModel
import io.github.vahuaer.vahqq.ui.viewmodel.uiModeFromIndex

@Composable
fun AboutScreen() {
    val navigator = LocalNavigator.current
    // 独立 App（没有注入 QQ）时「关于」就是首页，没有上一级可返回；注入形态下它仍是「我的」的下级页。
    val standalone = AppDataSources.chatSource == null
    val onBack: (() -> Unit)? = if (standalone) null else ({ navigator.pop() })

    val viewModel = viewModel<SettingsViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var styleDialogVisible by remember { mutableStateOf(false) }
    val styleLabel = if (uiState.uiMode == UiMode.Material.value) "Material" else "Miuix"

    when (LocalUiMode.current) {
        UiMode.Miuix -> AboutMiuix(
            onBack = onBack,
            onOpenUiStyle = { styleDialogVisible = !styleDialogVisible },
            uiStyleLabel = styleLabel,
            styleExpanded = styleDialogVisible,
            onPickUiStyle = { index ->
                viewModel.setUiMode(uiModeFromIndex(index))
                styleDialogVisible = false
            },
        )

        UiMode.Material -> AboutMaterial(
            onBack = onBack,
            onOpenUiStyle = { styleDialogVisible = !styleDialogVisible },
            uiStyleLabel = styleLabel,
            styleExpanded = styleDialogVisible,
            onPickUiStyle = { index ->
                viewModel.setUiMode(uiModeFromIndex(index))
                styleDialogVisible = false
            },
        )
    }

}
