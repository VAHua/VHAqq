package io.github.vahuaer.vahqq.data.repository

import android.content.Context
import android.net.Uri
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 本机自选的「他人头像」。
 *
 * 在聊天信息页长按对方头像选一张图后：
 * 1. 复制成 `filesDir/contact_avatar_<key>.jpg`（不依赖原图 Uri 的临时授权）；
 * 2. `key → 路径` 写进独立 SharedPreferences；
 * 3. 通过 [flow] 通知界面换图。
 *
 * 注意：只改本机显示，不上传宿主（QQ）服务器；`key` 用会话 id（`chat.id`），
 * 这样同一个人的会话、聊天信息页共用一张图。
 */
object ContactAvatar {

    private const val PREFS = "modernqq_contact_avatar"
    private const val KEY_MAP = "map"

    private val _flow = MutableStateFlow<Map<String, String>>(emptyMap())

    /** `chatId → 本地头像路径`。 */
    val flow: StateFlow<Map<String, String>> = _flow.asStateFlow()

    @Volatile
    private var loaded = false

    /** 首次读取磁盘记录；重复调用无副作用。 */
    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        // 老数据只按 chat.id 存过；这里顺带补一份 uid 键，联系人列表（tim_friend_xxx）才能命中。
        val raw = readSaved(context)
        val augmented = raw.toMutableMap()
        raw.forEach { (key, path) -> uidKeyOf(key)?.let { augmented.putIfAbsent(it, path) } }
        _flow.value = augmented
    }

    /** 当前应显示的头像路径：本机自选优先，否则回退到宿主头像 [fallback]。 */
    fun resolve(context: Context, key: String, fallback: String?): String? {
        ensureLoaded(context)
        return pick(_flow.value, key) ?: fallback
    }

    /**
     * 从会话 id 里拆出内核 uid（`tim_1_u_xxx` / `tim_friend_u_xxx` → `u_xxx`）。
     *
     * 同一个人在不同页面的 id 不一样（会话列表用 `tim_1_u_xxx`，联系人列表用 `tim_friend_u_xxx`），
     * 所以除了原 id 之外再按 uid 存一份，两个列表都能命中同一张图。
     */
    fun uidKeyOf(id: String): String? {
        // 同一个人的 id 在不同页面不一样：
        //   聊天页 `tim_1_u_xxx`、会话列表 `tim_103_u_xxx`、联系人 `tim_friend_u_xxx`。
        // 统一取尾部 uid（`u_xxx`）作为稳定键。
        val match = IdUidRegex.matchEntire(id) ?: return null
        return match.groupValues[1].takeIf { it.isNotBlank() }
    }

    private val IdUidRegex = Regex("""^tim_(?:\d+|friend|group)_(.+)$""")

    /** 在已加载的表里按 id 或 uid 找本地头像。 */
    fun pick(map: Map<String, String>, id: String): String? {
        map[id]?.let { return it }
        val uid = uidKeyOf(id) ?: return null
        return map[uid]
    }

    /**
     * 把选中的图片复制到私有目录并立即生效。
     *
     * @return 新的本地路径；复制失败（或 key 为空）返回 null。
     */
    fun save(context: Context, key: String, uri: Uri): String? = runCatching {
        if (key.isBlank()) return@runCatching null
        // 路径必须随每次保存变化：Compose 的图片缓存按路径命中，
        // 复用同名文件会导致「换了图但界面还显示旧图」。
        val stamp = System.currentTimeMillis()
        val dest = File(context.filesDir, fileName(key, stamp))
        // 顺手删掉这个 key 以前留下的旧图，避免 filesDir 里越攒越多。
        previousFiles(context, key).forEach { it.delete() }
        val input = context.contentResolver.openInputStream(uri) ?: return@runCatching null
        input.use { source -> dest.outputStream().use { target -> source.copyTo(target) } }
        if (!dest.isFile || dest.length() <= 0L) return@runCatching null
        // 同时按原 id 与 uid 存：会话列表（tim_1_xxx）和联系人列表（tim_friend_xxx）都能命中。
        val newKeys = listOfNotNull(key, uidKeyOf(key)).distinct()
        val map = readSaved(context) + newKeys.associateWith { dest.absolutePath }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MAP, encode(map))
            .apply()
        loaded = true
        _flow.value = map
        dest.absolutePath
    }.getOrNull()

    /** 恢复成宿主真实头像。 */
    fun clear(context: Context, key: String) {
        if (key.isBlank()) return
        runCatching { previousFiles(context, key).forEach { it.delete() } }
        val map = readSaved(context) - key
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MAP, encode(map))
            .apply()
        loaded = true
        _flow.value = map
    }

    private fun filePrefix(key: String): String =
        "contact_avatar_${key.hashCode().toUInt().toString(16)}"

    private fun fileName(key: String, stamp: Long): String = "${filePrefix(key)}_$stamp.jpg"

    /** 这个 key 之前存过的图（老版本是不带时间戳的 `contact_avatar_<hash>.jpg`）。 */
    private fun previousFiles(context: Context, key: String): List<File> {
        val prefix = filePrefix(key)
        val all = context.filesDir.listFiles().orEmpty()
        return all.filter { it.isFile && it.name.startsWith(prefix) && it.name.endsWith(".jpg") }
    }

    /** 极简 `key=value` 行格式：key 里可能出现 `/`、`:` 等，值里可能出现换行以外字符。 */
    private fun encode(map: Map<String, String>): String =
        map.entries.joinToString("\n") { (k, v) -> "$k\t$v" }

    private fun decode(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.lineSequence()
            .mapNotNull { line ->
                val idx = line.indexOf('\t')
                if (idx <= 0 || idx >= line.length - 1) return@mapNotNull null
                val key = line.substring(0, idx)
                val path = line.substring(idx + 1)
                if (File(path).isFile) key to path else null
            }
            .toMap()
    }

    private fun readSaved(context: Context): Map<String, String> = runCatching {
        decode(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MAP, null),
        )
    }.getOrDefault(emptyMap())
}
