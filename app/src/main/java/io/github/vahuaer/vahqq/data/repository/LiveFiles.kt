package io.github.vahuaer.vahqq.data.repository

import io.github.vahuaer.vahqq.data.model.FileItem
import io.github.vahuaer.vahqq.data.model.StorageInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 「我的文件」的实时数据缓存 + 脏版本号。
 *
 * 为什么需要它：`loadMyFiles()` 要遍历全部会话再逐条读消息，代价不低，所以不能每来一条推送就全量重算；
 * 但页面原来只有一次 `LaunchedEffect(Unit)`，加载完就再也不更新 —— 用户在别的会话里新发的文件
 * 回到「我的文件」看不到。
 *
 * 分工：
 * - 宿主侧（[io.github.vahuaer.vahqq.xposed.QqBridge] 的推送刷新循环）只调 [invalidate] 打脏标记，零 IO；
 * - 页面侧订阅 [version]，在**可见时**才真正重算（带去抖），算完 [publish] 到 [state]；
 * - 独立 App 形态（没有 [io.github.vahuaer.vahqq.data.source.MyFilesSource]）不碰这里，继续用示例数据。
 */
object LiveFiles {

    /** 一次完整的「我的文件」快照。 */
    data class Snapshot(
        val files: List<FileItem>,
        val storage: StorageInfo?,
        /** 这次快照的生成时刻（毫秒），只用于日志与排查。 */
        val loadedAt: Long = System.currentTimeMillis(),
    )

    private val _state = MutableStateFlow<Snapshot?>(null)

    /** 最近一次成功加载的快照；UI 订阅它。 */
    val state: StateFlow<Snapshot?> = _state.asStateFlow()

    private val _version = MutableStateFlow(0)

    /** 宿主数据变化计数：宿主每报告一次数据更新就 +1，页面据此决定要不要重算。 */
    val version: StateFlow<Int> = _version.asStateFlow()

    /** 宿主侧调用：只打脏标记，不做任何 IO / 反射。 */
    fun invalidate() {
        _version.update { it + 1 }
    }

    /** 页面侧调用：把新算出来的快照发布给 UI。 */
    fun publish(snapshot: Snapshot) {
        _state.value = snapshot
    }

    /** 当前快照（没有则 null）。 */
    fun peek(): Snapshot? = _state.value
}
