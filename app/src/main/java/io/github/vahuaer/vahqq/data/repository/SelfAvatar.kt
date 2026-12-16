package io.github.vahuaer.vahqq.data.repository

import android.content.Context
import android.net.Uri
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 本机自选头像。
 *
 * 用户在「编辑资料 → 头像」里选一张图后：
 * 1. 复制成 `filesDir/modernqq_self_avatar.jpg`（不依赖原图 Uri 的临时授权）；
 * 2. 路径写进独立 SharedPreferences；
 * 3. 通过 [flow] 通知「我的」页与「编辑资料」页换图。
 *
 * 注意：只改本机显示。宿主（QQ）服务器端头像不在本模块的写入范围内，
 * 因此换完之后 QQ 侧其它客户端看到的仍是原头像。
 */
object SelfAvatar {

    private const val PREFS = "modernqq_self_avatar"
    private const val KEY_PATH = "path"
    private const val FILE_NAME = "modernqq_self_avatar.jpg"

    private val _flow = MutableStateFlow<String?>(null)

    /** 当前自选头像的本地路径，null = 没换过（用宿主真实头像 / 首字渐变）。 */
    val flow: StateFlow<String?> = _flow.asStateFlow()

    @Volatile
    private var loaded = false

    /** 首次读取磁盘记录；重复调用无副作用。 */
    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        _flow.value = readSaved(context)
    }

    /** 当前应显示的头像路径：自选优先，否则回退到 [fallback]。 */
    fun resolve(context: Context, fallback: String?): String? {
        ensureLoaded(context)
        return _flow.value ?: fallback
    }

    /**
     * 把选中的图片复制到私有目录并立即生效。
     *
     * @return 新的本地路径；复制失败返回 null（调用方提示失败即可）。
     */
    fun save(context: Context, uri: Uri): String? = runCatching {
        // 上传走宿主 IPC 子进程，私有 filesDir 里的文件那边报告 file not exist，
        // 所以优先写到应用的外部目录（同 uid 可达），拿不到再退回内部目录。
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        val dest = File(dir, FILE_NAME)
        val input = context.contentResolver.openInputStream(uri)
            ?: return@runCatching null
        input.use { source ->
            dest.outputStream().use { target -> source.copyTo(target) }
        }
        if (!dest.isFile || dest.length() <= 0L) return@runCatching null
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PATH, dest.absolutePath)
            .apply()
        loaded = true
        _flow.value = dest.absolutePath
        dest.absolutePath
    }.getOrNull()

    /** 恢复成宿主真实头像 / 首字渐变。 */
    fun clear(context: Context) {
        runCatching { File(context.getExternalFilesDir(null) ?: context.filesDir, FILE_NAME).delete() }
        runCatching { File(context.filesDir, FILE_NAME).delete() }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PATH)
            .apply()
        loaded = true
        _flow.value = null
    }

    private fun readSaved(context: Context): String? {
        val path = runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PATH, null)
        }.getOrNull() ?: return null
        return path.takeIf { runCatching { File(it).isFile }.getOrDefault(false) }
    }
}
