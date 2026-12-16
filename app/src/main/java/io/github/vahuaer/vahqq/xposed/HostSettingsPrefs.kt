package io.github.vahuaer.vahqq.xposed

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * 宿主（QQ 进程）里的设置存储门面。
 *
 * - **读**：优先读模块 App 的远端偏好（LSPosed `getRemotePreferences`）；
 *   本次进程内改过的 key 以本地覆盖为准。
 * - **写**：先同步写进 QQ 进程本地的 `modernqq_host`（当前进程立刻生效、并通知监听者），
 *   再把同一批改动**异步写回模块 App 的偏好**（`getRemotePreferences` 是可写的 Binder 代理）。
 *
 * 为什么写回要异步：remote 的每次读写都是一次跨进程 Binder 调用，`apply()` 里同步做会把
 * QQ 主线程顶住（主线程卡顿在这个项目里是硬问题）。所以本地立即落盘、远端丢给单线程队列，
 * 队列合并同一批 key，失败留着重试。
 *
 * 写回失败不会影响宿主内的行为：本地副本仍在，下次改设置或下次进程启动会再试一次。
 */
internal class HostSettingsPrefs(
    private val context: Context,
    private val remote: SharedPreferences?,
    private val local: SharedPreferences,
) : SharedPreferences {

    /** 本次进程内写过的 key：读的时候优先于远端。 */
    private val overridden = HashSet<String>()

    /** 待写回模块 App 的改动（key -> 值 / [REMOVE]）；失败时保留，等下次再推。 */
    private val pendingRemote = AtomicReference<MutableMap<String, Any?>>(LinkedHashMap())

    /** 远端整表清空的待办标记。 */
    private val remoteClearPending = AtomicReference(false)

    /** 单线程串行写远端：同一时刻只有一个 Binder 会话，天然合并连点改设置。 */
    private val remoteExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "modernqq-settings-sync").apply { isDaemon = true }
    }

    @Volatile
    private var remoteSyncing = false

    init {
        // 每次进程起来补发一次全部本地设置：广播是「发出即算成功」、没有回执，
        // 而模块 App 处于 stopped 时首次广播会被系统/OEM 自启动管理拦掉（真机实测）。
        // 用全量覆盖来收敛：只要用户点开过模块 App 一次，下次 QQ 启动就会把设置补齐。
        scheduleFullResync()
    }

    /** 把本地已有的设置整份推给模块 App。 */
    private fun scheduleFullResync() {
        val snapshot = runCatching { local.all }.getOrNull().orEmpty()
        Log.i(TAG, "settings sync: resync check remote=${remote != null} localKeys=${snapshot.size}")
        if (remote == null) return
        if (snapshot.isEmpty()) return
        enqueueRemoteSync(snapshot, clear = false)
    }

    private val listeners = mutableListOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    override fun getAll(): Map<String, *> {
        val merged = LinkedHashMap<String, Any?>()
        remote?.all?.let { merged.putAll(it) }
        merged.putAll(local.all)
        return merged
    }

    override fun getString(key: String, defValue: String?): String? =
        if (readLocal(key)) local.getString(key, defValue) else remote?.getString(key, defValue) ?: defValue

    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? =
        if (readLocal(key)) local.getStringSet(key, defValues) else remote?.getStringSet(key, defValues) ?: defValues

    override fun getInt(key: String, defValue: Int): Int =
        if (readLocal(key)) local.getInt(key, defValue) else remote?.getInt(key, defValue) ?: defValue

    override fun getLong(key: String, defValue: Long): Long =
        if (readLocal(key)) local.getLong(key, defValue) else remote?.getLong(key, defValue) ?: defValue

    override fun getFloat(key: String, defValue: Float): Float =
        if (readLocal(key)) local.getFloat(key, defValue) else remote?.getFloat(key, defValue) ?: defValue

    override fun getBoolean(key: String, defValue: Boolean): Boolean =
        if (readLocal(key)) local.getBoolean(key, defValue) else remote?.getBoolean(key, defValue) ?: defValue

    override fun contains(key: String): Boolean =
        local.contains(key) || remote?.contains(key) == true

    /**
     * 宿主内写过的设置优先读 QQ 本地副本（模块 App ↔ QQ 的跨进程同步留到后续步骤）；
     * 没写过才回落到模块 App 的远端设置。
     */
    private fun readLocal(key: String): Boolean = local.contains(key)

    override fun edit(): SharedPreferences.Editor = Editor()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        if (!listeners.contains(listener)) listeners.add(listener)
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        listeners.remove(listener)
    }

    private fun notifyChanged(keys: Collection<String>) {
        if (keys.isEmpty()) return
        val snapshot = synchronized(listeners) { listeners.toList() }
        snapshot.forEach { listener -> keys.forEach { listener.onSharedPreferenceChanged(this, it) } }
    }

    /**
     * 把一批改动并入待写回队列，并在没有进行中的同步时启动一次。
     *
     * 合并规则：同一个 key 后来的值覆盖先前的；`clear` 一旦请求就一直保留到成功为止。
     */
    private fun enqueueRemoteSync(changes: Map<String, Any?>, clear: Boolean) {
        if (remote == null) return
        if (changes.isEmpty() && !clear) return
        pendingRemote.updateAndGet { current ->
            current.apply {
                changes.forEach { (key, value) -> put(key, value) }
            }
        }
        if (clear) remoteClearPending.set(true)
        startRemoteSync()
    }

    private fun startRemoteSync() {
        if (remote == null) return
        synchronized(this) {
            if (remoteSyncing) return
            remoteSyncing = true
        }
        runCatching {
            remoteExecutor.execute { drainRemoteSync() }
        }.onFailure { t ->
            synchronized(this) { remoteSyncing = false }
            Log.w(TAG, "settings sync: schedule failed ${t.javaClass.simpleName} ${t.message}")
        }
    }

    /**
     * 把一批改动写进模块 App 的偏好（显式组件广播，见 [SettingsSyncReceiver]）。
     *
     * 不能用 `remote.edit()`：libxposed 暴露给宿主的 RemotePreferences 是**只读**实现，
     * 写会在 `edit()` 抛 `UnsupportedOperationException: Read only implementation`（真机实测崩溃）。
     * QQ 进程也没有写 `/data/data/<模块包名>/` 的权限，所以只能让模块自己的进程去写。
     *
     * @return true 表示模块侧确认写盘成功。
     */
    private fun pushToModule(batch: Map<String, Any?>, clear: Boolean): Boolean = runCatching {
        val values = Bundle()
        batch.forEach { (key, value) ->
            when (value) {
                REMOVE -> Unit // 删除靠「keys 里出现但 values 里没有」表达
                is String -> values.putString(key, value)
                is Int -> values.putInt(key, value)
                is Long -> values.putLong(key, value)
                is Float -> values.putFloat(key, value)
                is Boolean -> values.putBoolean(key, value)
                is Set<*> -> {
                    @Suppress("UNCHECKED_CAST")
                    values.putStringArray(key, (value as Set<String>).toTypedArray())
                }
            }
        }
        val extras = Bundle().apply {
            putStringArrayList(KEY_KEYS, ArrayList(batch.keys))
            putBundle(KEY_VALUES, values)
            putBoolean(KEY_CLEAR, clear)
        }
        // 显式组件广播：不查 authority、不受后台服务限制（provider.call 与 startService 都实测失败）。
        runCatching {
            val intent = android.content.Intent().apply {
                setClassName(HostPaths.MODULE_PACKAGE, RECEIVER_CLASS)
                // 模块 App 从没被点开过时处于 stopped 状态，默认收不到广播。
                addFlags(android.content.Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                putExtras(extras)
            }
            context.sendBroadcast(intent)
        }.onFailure { t ->
            Log.w(TAG, "settings sync: sendBroadcast failed ${t.javaClass.simpleName} ${t.message}")
            return false
        }
        Log.i(TAG, "settings sync: sent ${batch.size} keys clear=$clear to module receiver")
        true
    }.getOrElse { t ->
        // 提供者不存在（模块 APK 被卸载/降级到没有该 provider 的旧版）时不要无限重试。
        Log.w(TAG, "settings sync: ipc failed ${t.javaClass.simpleName} ${t.message}")
        false
    }

    /** 后台线程：把队列里的改动一次性写回模块 App；失败的重新塞回队列。 */
    private fun drainRemoteSync() {
        try {
            while (true) {
                val batch = pendingRemote.getAndSet(LinkedHashMap()) ?: LinkedHashMap()
                val clear = remoteClearPending.getAndSet(false)
                if (batch.isEmpty() && !clear) return
                val ok = pushToModule(batch, clear)
                if (!ok) {
                    // 写回失败：把这一批放回队列（后面的 key 覆盖前面的），等下次再推。
                    pendingRemote.updateAndGet { current ->
                        LinkedHashMap<String, Any?>().apply {
                            putAll(batch)
                            putAll(current)
                        }
                    }
                    if (clear) remoteClearPending.set(true)
                    Log.w(TAG, "settings sync: remote write failed, keep ${batch.size} pending")
                    return
                }
                // 队列里又有新改动就继续，否则退出（remoteSyncing 在 finally 里放开）。
                if (pendingRemote.get().isEmpty() && !remoteClearPending.get()) return
            }
        } finally {
            synchronized(this) { remoteSyncing = false }
            // 宽限：入队发生在 finally 之后时，别让这批改动干等下一次改设置。
            if (pendingRemote.get().isNotEmpty() || remoteClearPending.get()) startRemoteSync()
        }
    }

    private inner class Editor : SharedPreferences.Editor {

        private val pending = LinkedHashMap<String, Any?>()
        private var clearRequested = false

        override fun putString(key: String, value: String?): SharedPreferences.Editor =
            put(key, value)

        override fun putStringSet(key: String, values: Set<String>?): SharedPreferences.Editor =
            put(key, values)

        override fun putInt(key: String, value: Int): SharedPreferences.Editor = put(key, value)

        override fun putLong(key: String, value: Long): SharedPreferences.Editor = put(key, value)

        override fun putFloat(key: String, value: Float): SharedPreferences.Editor = put(key, value)

        override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = put(key, value)

        private fun put(key: String, value: Any?): SharedPreferences.Editor {
            pending[key] = value
            return this
        }

        override fun remove(key: String): SharedPreferences.Editor {
            pending[key] = REMOVE
            return this
        }

        override fun clear(): SharedPreferences.Editor {
            clearRequested = true
            return this
        }

        override fun commit(): Boolean {
            val localEditor = local.edit()
            if (clearRequested) {
                localEditor.clear()
                overridden.clear()
            }
            pending.forEach { (key, value) ->
                if (value === REMOVE) {
                    localEditor.remove(key)
                    overridden.remove(key)
                } else {
                    @Suppress("UNCHECKED_CAST")
                    when (value) {
                        null -> localEditor.putString(key, null)
                        is String -> localEditor.putString(key, value)
                        is Int -> localEditor.putInt(key, value)
                        is Long -> localEditor.putLong(key, value)
                        is Float -> localEditor.putFloat(key, value)
                        is Boolean -> localEditor.putBoolean(key, value)
                        is Set<*> -> localEditor.putStringSet(key, value as Set<String>)
                    }
                    overridden.add(key)
                }
            }
            val ok = localEditor.commit()
            notifyChanged(pending.keys.filter { pending[it] !== REMOVE })
            // 本地已经落盘；远端写回交给后台，不阻塞调用方（大多是 Compose 点击回调）。
            enqueueRemoteSync(pending.toMap(), clearRequested)
            return ok
        }

        override fun apply() {
            commit()
        }
    }

    private companion object {
        const val TAG = "ModernQQ"
        val REMOVE = Any()

        const val RECEIVER_CLASS = "io.github.vahuaer.vahqq.sync.SettingsSyncReceiver"
        const val KEY_KEYS = "keys"
        const val KEY_VALUES = "values"
        const val KEY_CLEAR = "clear"
    }
}
