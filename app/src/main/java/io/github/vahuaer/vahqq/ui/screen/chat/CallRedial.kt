/*
 * ModernQQ — 通话记录气泡「点击回拨」的回调（跨多层 composable 传递，避免逐个改签名）。
 */
package io.github.vahuaer.vahqq.ui.screen.chat

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 参数 true = 语音通话，false = 视频通话。
 * 独立 App 形态下没有 callSource，这里就是 null，气泡不响应点击。
 */
val LocalCallRedial = staticCompositionLocalOf<((Boolean) -> Unit)?> { null }
