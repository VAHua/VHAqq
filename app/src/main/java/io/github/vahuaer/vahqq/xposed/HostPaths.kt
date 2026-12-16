package io.github.vahuaer.vahqq.xposed

import android.os.Environment
import java.io.File

/**
 * 宿主（QQ）路径与身份常量。
 *
 * 之前这些字符串散落在 [QqBridge] 里（`com.tencent.tim`、`Tencent/Tim/...`），
 * 换宿主时必须逐处改、容易漏。这里统一收口：
 *
 * - 包名 / Provider authority 是**确定值**（QQ manifest 实测）；
 * - 磁盘缓存目录是**候选列表**——QQ 各版本落盘位置不完全一致，按顺序试，
 *   命中即用；全都不命中只是少一张图，不能影响功能。
 */
internal object HostPaths {

    /** 宿主包名。 */
    const val PACKAGE = "com.tencent.mobileqq"

    /**
     * 模块自己的包名。
     *
     * 只有设置写回要用到它：宿主进程改设置后，用显式组件广播把值送给模块 App 的
     * `sync/SettingsSyncReceiver`（跨进程、跨 uid）。
     */
    const val MODULE_PACKAGE = "io.github.vahuaer.vahqq"

    /** QQ 的 FileProvider（QQ 9.3.75 manifest 实测存在）。 */
    const val FILE_PROVIDER = "com.tencent.mobileqq.fileprovider"
    const val FILE_PROVIDER_EXTERNAL = "com.tencent.mobileqq.external.fileprovider"

    val FILE_PROVIDER_AUTHORITIES = listOf(FILE_PROVIDER, FILE_PROVIDER_EXTERNAL)

    /** 宿主外部私有目录：`/storage/emulated/0/Android/data/com.tencent.mobileqq`。 */
    fun externalDataDir(): File? {
        val ext = runCatching { Environment.getExternalStorageDirectory() }.getOrNull() ?: return null
        return File(ext, "Android/data/$PACKAGE")
    }

    /** QQ 头像磁盘缓存候选目录（kernel 头像服务失败时的兜底）。 */
    fun headCacheDirs(): List<File> {
        val list = mutableListOf<File>()
        externalDataDir()?.let { list += File(it, "Tencent/QQ_Images/head/_hd") }
        externalDataDir()?.let { list += File(it, "Tencent/QQ/head/_hd") }
        // 同目录结构的历史布局（QQ 与 QQ 共用过 Tencent/Tim 命名），命中也不冲突。
        externalDataDir()?.let { list += File(it, "Tencent/Tim/head/_hd") }
        list += File("/storage/emulated/0/Android/data/$PACKAGE/Tencent/QQ_Images/head/_hd")
        list += File("/data/data/$PACKAGE/files/head/_hd")
        return list
    }

    /** 短视频缓存候选目录（`Tencent/QQ_Images/shortvideo` 等）。 */
    fun shortVideoDirs(): List<File> {
        val list = mutableListOf<File>()
        externalDataDir()?.let { list += File(it, "Tencent/QQ_Images/shortvideo") }
        externalDataDir()?.let { list += File(it, "Tencent/QQ/shortvideo") }
        externalDataDir()?.let { list += File(it, "Tencent/Tim/shortvideo") }
        return list
    }

    /** 宿主包名下的共享偏好文件名（模块自己的设置副本，随 QQ 数据目录走）。 */
    const val HOST_PREFS = "vahqq_host"
}
