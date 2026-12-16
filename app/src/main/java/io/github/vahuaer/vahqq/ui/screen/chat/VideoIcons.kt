package io.github.vahuaer.vahqq.ui.screen.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 视频播放页的全屏 / 退出全屏图标。
 *
 * 为什么自己画：Miuix 图标集（`top.yukonga.miuix.kmp.icon.extended`，实测 156 个）里
 * **没有** `Fullscreen` / `FullscreenExit`，全屏切换原先在 Miuix 侧只能退化成文字按钮
 * 「全屏 / 退出全屏」，和 Material 侧的图标按钮不一致。
 * 这里用 Material Icons 的公开路径数据自建两个 `ImageVector`，两套 UI 共用同一份，
 * 颜色交给 `Icon` 的 `tint`（`fill` 只占位，实际不可见）。
 */
internal val FullscreenIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Fullscreen",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            // 左下
            moveTo(7f, 14f)
            horizontalLineTo(5f)
            verticalLineTo(19f)
            horizontalLineTo(10f)
            verticalLineTo(17f)
            horizontalLineTo(7f)
            close()
            // 左上
            moveTo(5f, 10f)
            horizontalLineTo(7f)
            verticalLineTo(7f)
            horizontalLineTo(10f)
            verticalLineTo(5f)
            horizontalLineTo(5f)
            close()
            // 右下
            moveTo(17f, 17f)
            horizontalLineTo(14f)
            verticalLineTo(19f)
            horizontalLineTo(19f)
            verticalLineTo(14f)
            horizontalLineTo(17f)
            close()
            // 右上
            moveTo(14f, 5f)
            verticalLineTo(7f)
            horizontalLineTo(17f)
            verticalLineTo(10f)
            horizontalLineTo(19f)
            verticalLineTo(5f)
            close()
        }
    }.build()
}

/** [FullscreenIcon] 的反向：四角向内收，表示退出全屏。 */
internal val FullscreenExitIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "FullscreenExit",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            // 左上角向内
            moveTo(5f, 16f)
            horizontalLineTo(8f)
            verticalLineTo(19f)
            horizontalLineTo(10f)
            verticalLineTo(14f)
            horizontalLineTo(5f)
            close()
            // 左下角向内
            moveTo(8f, 8f)
            horizontalLineTo(5f)
            verticalLineTo(10f)
            horizontalLineTo(10f)
            verticalLineTo(5f)
            horizontalLineTo(8f)
            close()
            // 右下角向内
            moveTo(14f, 19f)
            horizontalLineTo(16f)
            verticalLineTo(16f)
            horizontalLineTo(19f)
            verticalLineTo(14f)
            horizontalLineTo(14f)
            close()
            // 右上角向内
            moveTo(16f, 8f)
            verticalLineTo(5f)
            horizontalLineTo(14f)
            verticalLineTo(10f)
            horizontalLineTo(19f)
            verticalLineTo(8f)
            close()
        }
    }.build()
}
