package io.github.vahuaer.vahqq.data.repository

import android.content.Context
import androidx.core.content.edit
import io.github.vahuaer.vahqq.appContext

/**
 * 「+1」标记的本地记录（按会话）。
 *
 * 为什么要有它：气泡右侧那个小「+1」原本只存在 `ChatDetailScreen` 的 `remember` 里，
 * 一旦离开聊天页（页面被销毁）标记就全没了，再进来同一条消息又显示成「没 +1」，
 * 用户点了还会被再发一次。这里落一份轻量记录，让标记在页面重进后仍然稳定。
 *
 * 边界：
 * - **只记录本机自己点过的**，不读服务器上的表情回应状态；
 * - 按会话分组，每个会话最多留 [MAX_PER_CHAT] 条（超了丢最旧的），避免偏好文件无限增长；
 * - 不做同步、不参与网络，纯本地反馈。
 */
object PlusOneMarks {

    private const val PREFS = "modernqq_plus_one"
    private const val MAX_PER_CHAT = 200

    private val cache = HashMap<String, LinkedHashSet<Long>>()

    @Volatile
    private var loaded = false

    private fun prefs() = appContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun ensureLoaded() {
        if (loaded) return
        synchronized(cache) {
            if (loaded) return
            runCatching {
                prefs().all.forEach { (chatId, value) ->
                    val ids = (value as? Set<*>)?.mapNotNull { (it as? String)?.toLongOrNull() }
                    if (!ids.isNullOrEmpty()) {
                        cache[chatId] = LinkedHashSet(ids.takeLast(MAX_PER_CHAT))
                    }
                }
            }
            loaded = true
        }
    }

    /** 某会话里本机点过 +1 的消息 id（返回副本，调用方可安全持有）。 */
    fun marks(chatId: String): Set<Long> {
        ensureLoaded()
        synchronized(cache) {
            return cache[chatId]?.toSet() ?: emptySet()
        }
    }

    /** 记录一条 +1；已存在则忽略。 */
    fun mark(chatId: String, msgId: Long) {
        if (chatId.isBlank() || msgId <= 0L) return
        ensureLoaded()
        val snapshot = synchronized(cache) {
            val set = cache.getOrPut(chatId) { LinkedHashSet() }
            if (!set.add(msgId)) return
            while (set.size > MAX_PER_CHAT) {
                val oldest = set.iterator()
                oldest.next()
                oldest.remove()
            }
            LinkedHashSet(set)
        }
        runCatching {
            prefs().edit {
                putStringSet(chatId, snapshot.map { it.toString() }.toSet())
            }
        }
    }

    /** 撤销一条 +1；本来就没有则返回 false。 */
    fun unmark(chatId: String, msgId: Long): Boolean {
        if (chatId.isBlank() || msgId <= 0L) return false
        ensureLoaded()
        val snapshot = synchronized(cache) {
            val set = cache[chatId] ?: return false
            if (!set.remove(msgId)) return false
            set.toList()
        }
        runCatching {
            prefs().edit {
                if (snapshot.isEmpty()) remove(chatId)
                else putStringSet(chatId, snapshot.map { it.toString() }.toSet())
            }
        }
        return true
    }

    /** 清空某会话的标记（会话被删除/清空时调用）。 */
    fun clear(chatId: String) {
        if (chatId.isBlank()) return
        ensureLoaded()
        synchronized(cache) { cache.remove(chatId) }
        runCatching { prefs().edit { remove(chatId) } }
    }
}
