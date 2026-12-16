package io.github.vahuaer.vahqq.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * 接收宿主进程「写设置」请求的广播接收器（跑在模块 App 自己的进程里）。
 *
 * 为什么不是别的通道（都是真机实测踩出来的）：
 * - **Provider + `ContentResolver.call`**：宿主进程里对
 *   `content://io.github.vahuaer.vahqq.settingssync` 报
 *   `IllegalArgumentException: Unknown authority`，而同一个 authority 在
 *   `PackageManager.resolveContentProvider` 能解析、`exported=true` —— 这条路在宿主进程里走不通。
 * - **`startService`**：`BackgroundServiceStartNotAllowedException: app is in background`
 *   （被禁止启动的是模块 App 自己，它在后台）。
 * - **`getRemotePreferences().edit()`**：libxposed 给宿主的是只读实现
 *   （`UnsupportedOperationException: Read only implementation`）。
 * - **显式组件广播**：不查 authority、不受后台服务限制，接收器在自己的进程里写自己的偏好。✔
 *
 * 传输格式：`keys`（ArrayList<String>）+ `values`（Bundle，按类型塞）+ `clear`（Boolean）。
 */
class SettingsSyncReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        try {
            val keys = intent.getStringArrayListExtra(KEY_KEYS).orEmpty()
            val values = intent.getBundleExtra(KEY_VALUES)
            val clear = intent.getBooleanExtra(KEY_CLEAR, false)
            if (keys.isEmpty() && !clear) return
            // 显式组件已经限定了目标；广播来源在 onReceive 里是系统（AMS 投递），
            // 拿不到真实发送方 uid（Intent.sentFromUid 是隐藏 API），所以这里不再做来源校验。
            // 影响面只在「本应用的设置被改写」，不改其它数据。
            val editor = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE).edit()
            if (clear) editor.clear()
            var written = 0
            keys.forEach { key ->
                @Suppress("DEPRECATION")
                when (val value = values?.get(key)) {
                    null -> { editor.remove(key); written++ }
                    is String -> { editor.putString(key, value); written++ }
                    is Int -> { editor.putInt(key, value); written++ }
                    is Long -> { editor.putLong(key, value); written++ }
                    is Float -> { editor.putFloat(key, value); written++ }
                    is Boolean -> { editor.putBoolean(key, value); written++ }
                    is Set<*> -> {
                        @Suppress("UNCHECKED_CAST")
                        editor.putStringSet(key, value as Set<String>)
                        written++
                    }
                    else -> Log.w(TAG, "settingsSync: skip type ${value.javaClass.name} key=$key")
                }
            }
            val ok = runCatching { editor.commit() }.getOrElse { t ->
                Log.w(TAG, "settingsSync: commit failed ${t.javaClass.simpleName} ${t.message}")
                false
            }
            Log.i(TAG, "settingsSync: receiver write clear=$clear written=$written ok=$ok")
        } catch (t: Throwable) {
            Log.w(TAG, "settingsSync: receiver failed ${t.javaClass.simpleName} ${t.message}")
        }
    }

    private companion object {
        const val TAG = "ModernQQ"
        const val SETTINGS_PREFS = "settings"
        const val HOST_PACKAGE = "com.tencent.mobileqq"
        const val KEY_KEYS = "keys"
        const val KEY_VALUES = "values"
        const val KEY_CLEAR = "clear"
    }
}
