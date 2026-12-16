package io.github.vahuaer.vahqq.ui.screen.profile

import androidx.compose.runtime.Composable
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator

/**
 * 「编辑资料」页：按 [LocalUiMode] 分发 Material / Miuix 两种界面风格。
 * 只维护本地状态（示例数据），不写回仓库。
 */
@Composable
fun EditProfileScreen() {
    val navigator = LocalNavigator.current
    when (LocalUiMode.current) {
        UiMode.Miuix -> EditProfileMiuix(onBack = { navigator.pop() })
        UiMode.Material -> EditProfileMaterial(onBack = { navigator.pop() })
    }
}
