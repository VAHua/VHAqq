package io.github.vahuaer.vahqq.xposed

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * LSPosed 模块入口（libxposed API 102）。
 *
 * 入口类由 `META-INF/xposed/java_init.list` 声明；框架在宿主进程里实例化本类并回调
 * [onPackageReady]。目标：在 QQ 的主 Activity 上挂载自写的 Compose 根界面，接管整个 QQ UI。
 *
 * 注意 QQ 是多进程应用（`:qzone`、`:msf`、`:qzone_plugin` 等），模块只在主进程装 hook：
 * 子进程里没有 Activity，装一遍既无意义、又可能因为类初始化顺序差异把进程带崩。
 */
class ModernQQModule : XposedModule() {

    companion object {
        const val TAG = "ModernQQ"

        /** 宿主包名（QQ）。统一从 [HostPaths] 取，避免多处硬编码漂移。 */
        const val TARGET_PACKAGE = HostPaths.PACKAGE

        /** 宿主版本日志的最多补试次数（`currentApplication()` 在 onPackageReady 阶段可能还是 null）。 */
        private const val HOST_VERSION_RETRY_MAX = 6
        private const val HOST_VERSION_RETRY_DELAY_MS = 1200L

        @Volatile
        var instance: ModernQQModule? = null
            private set

        /** 宿主(QQ)的 ClassLoader：QqBridge 反射 QQ 类时要用。 */
        @Volatile
        var hostClassLoader: ClassLoader? = null
            private set
    }

    /** 宿主版本只打一次（冷启动可能多次回调 onPackageReady / 触发重试）。 */
    @Volatile
    private var hostVersionLogged = false

    /**
     * 当前进程名。
     *
     * libxposed 102 的 [XposedModuleInterface.PackageReadyParam] **没有** processName，
     * 只有 [XposedModuleInterface.ModuleLoadedParam] 有；而 onModuleLoaded 在同一进程里
     * 先于 onPackageReady 回调，所以在这里记录下来给进程过滤用。
     * 万一框架没给（空串），退回读 `/proc/self/cmdline`（公开文件，不需要反射）。
     */
    @Volatile
    private var moduleProcessName: String? = null

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    override fun onModuleLoaded(param: XposedModuleInterface.ModuleLoadedParam) {
        instance = this
        moduleProcessName = param.processName
        Log.i(TAG, "onModuleLoaded process=${param.processName} systemServer=${param.isSystemServer}")
    }

    /** 当前进程名（优先框架给的，其次 /proc/self/cmdline）。 */
    private fun currentProcessName(): String? {
        moduleProcessName?.takeIf { it.isNotEmpty() }?.let { return it }
        return runCatching {
            java.io.File("/proc/self/cmdline").readText()
                .substringBefore('\u0000')
                .trim()
                .takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    /**
     * 读取模块设置：优先 QQ 本地副本（[HostPaths.HOST_PREFS]，在 QQ 设置页里改的那份），
     * 没有再读模块 App 的远端偏好。
     *
     * 注意 onPackageReady 阶段 `ActivityThread.currentApplication()` 可能还是 null，
     * 所以直接用 applicationInfo.dataDir 读 QQ 私有目录里的 xml 文件。
     */
    private fun readHostBoolSetting(
        dataDir: String?,
        key: String,
        defaultValue: Boolean,
    ): Boolean {
        // 1) 直接读 QQ 的 shared_prefs/<HOST_PREFS>.xml（同进程/同 uid，可读）
        if (!dataDir.isNullOrEmpty()) {
            val fromFile = runCatching {
                val file = java.io.File(dataDir, "shared_prefs/${HostPaths.HOST_PREFS}.xml")
                if (!file.exists()) return@runCatching null
                val text = file.readText()
                val regex = Regex("""<boolean name="${Regex.escape(key)}" value="(true|false)"\s*/>""")
                regex.find(text)?.groupValues?.get(1)?.toBoolean()
            }.getOrNull()
            if (fromFile != null) return fromFile
        }
        // 2) 已有的 Context 读 SharedPreferences
        val local = runCatching {
            val app = Class.forName("android.app.ActivityThread")
                .getMethod("currentApplication")
                .invoke(null) as? Context
            app?.getSharedPreferences(HostPaths.HOST_PREFS, Context.MODE_PRIVATE)
        }.getOrNull()
        if (local != null && local.contains(key)) return local.getBoolean(key, defaultValue)
        // 3) 模块 App 的远端偏好
        return runCatching {
            getRemotePreferences("settings").getBoolean(key, defaultValue)
        }.getOrDefault(defaultValue)
    }

    /**
     * 把宿主版本打到日志：`host com.tencent.mobileqq 9.3.75 (16920)`（TAG 补上前缀后即
     * `ModernQQ host com.tencent.mobileqq 9.3.75 (16920)`）。
     *
     * `onPackageReady` 阶段 `ActivityThread.currentApplication()` 常常为 null（Application
     * 还没 attach），这时既没有 PackageManager 也没有 Context。退化策略：主线程 Handler
     * 延迟补试；重试用尽就只留包名，绝不因为拿不到版本影响 hook 安装。
     */
    private fun logHostVersion(packageName: String, attempt: Int = 0) {
        if (hostVersionLogged) return
        val app = runCatching {
            Class.forName("android.app.ActivityThread")
                .getMethod("currentApplication")
                .invoke(null) as? Context
        }.getOrNull()
        val pm = app?.packageManager
        if (pm == null) {
            if (attempt < HOST_VERSION_RETRY_MAX) {
                mainHandler.postDelayed(
                    { runCatching { logHostVersion(packageName, attempt + 1) } },
                    HOST_VERSION_RETRY_DELAY_MS,
                )
            } else if (!hostVersionLogged) {
                // 始终拿不到 Context：至少把包名留在日志里，版本信息留给下次冷启动。
                hostVersionLogged = true
                Log.i(TAG, "host $packageName (version unknown: no context yet)")
            }
            return
        }
        val info = runCatching { pm.getPackageInfo(packageName, 0) }.getOrNull()
        if (info == null) {
            if (attempt < HOST_VERSION_RETRY_MAX) {
                mainHandler.postDelayed(
                    { runCatching { logHostVersion(packageName, attempt + 1) } },
                    HOST_VERSION_RETRY_DELAY_MS,
                )
            }
            return
        }
        val versionName = info.versionName ?: "?"
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            val legacy = info.versionCode
            legacy.toLong()
        }
        hostVersionLogged = true
        Log.i(TAG, "host $packageName $versionName ($versionCode)")
    }


    /**
     * 检查 QQ 的文件接收目录是否可写。
     *
     * 背景（2026-12-12 实测）：如果别的模块/App 先在该目录下建过子目录，
     * `Android/data/com.tencent.mobileqq/Tencent` 下的子目录属主会变成那个 App 的 uid，
     * QQ 自己（u0_a347）就再也建不了子目录，表现为**任何文件都下载不下来**：
     *   `rm_utils.cc::GetSaveDir CreateDir Fail. error:-5 path=.../Tencent/QQfile_recv/nt_qq`
     * 修法（需要 root）：`su -c 'chown -R <QQ uid>:<gid> /storage/emulated/0/Android/data/com.tencent.mobileqq/Tencent'`
     */
    private fun probeFileDirWritable() {
        val base = android.os.Environment.getExternalStorageDirectory()
        val dir = java.io.File(base, "Android/data/$TARGET_PACKAGE/Tencent/QQfile_recv")
        val created = dir.exists() || runCatching { dir.mkdirs() }.getOrDefault(false)
        val writable = created && dir.canWrite()
        Log.i(TAG, "fileDirProbe: ${dir.absolutePath} exists=${dir.exists()} writable=$writable")
        if (!writable) {
            val uidGid = runCatching {
                val st = android.system.Os.stat("/data/data/$TARGET_PACKAGE")
                "chown -R " + st.st_uid + ":" + st.st_gid
            }.getOrElse { "chown -R <QQ的uid>:<gid>" }
            Log.w(
                TAG,
                "fileDirProbe: 目录不可写 → QQ 下载文件会失败(CreateDir Fail error:-5)。" +
                    "多为其他模块占用 Tencent/ 子目录属主，需 root 执行：$uidGid " +
                    base.absolutePath + "/Android/data/" + TARGET_PACKAGE + "/Tencent",
            )
        }
    }

    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        Log.i(TAG, "onPackageReady entry pkg=${param.packageName} first=${param.isFirstPackage}")
        if (param.packageName != TARGET_PACKAGE) return
        // QQ 的 :qzone / :msf / :qzone_plugin 等子进程也会走到这里；只有主进程有
        // SplashActivity。processName 为空时无法判断，按主进程处理（保持旧行为）。
        val processName = currentProcessName()
        // :map 进程单独处理：位置消息里的地图缩略图要在 QQMapActivity 所在进程截图。
        if (!processName.isNullOrEmpty() && processName == "$TARGET_PACKAGE:map") {
            hostClassLoader = param.classLoader
            runCatching { QqUiHook.installMapSnapshot(this) }
                .onFailure { Log.w(TAG, "install map snapshot hook failed: ${it.message}") }
            return
        }
        if (!processName.isNullOrEmpty() && processName != TARGET_PACKAGE) {
            Log.i(TAG, "skip non-main process $processName")
            return
        }
        Log.i(TAG, "onPackageReady ${param.packageName} first=${param.isFirstPackage}")
        hostClassLoader = param.classLoader
        runCatching { logHostVersion(param.packageName) }
            .onFailure { Log.w(TAG, "log host version failed: ${it.message}") }
        runCatching { probeFileDirWritable() }
            .onFailure { Log.w(TAG, "probe file dir failed: ${it.message}") }
        try {
            // 宿主 manifest 里默认不参与预测性返回；是否开启跟随模块设置里的
            // 「预测性返回手势」开关（enable_predictive_back，默认开启，保留开关可兼容老系统）。
            // onPackageReady 阶段设置才来得及影响后续窗口创建。
            val enabled = readHostBoolSetting(param.applicationInfo.dataDir, "enable_predictive_back", true)
            io.github.vahuaer.vahqq.ModernQQApplication.setEnableOnBackInvokedCallback(param.applicationInfo, enabled)
            Log.i(TAG, "enableOnBackInvokedCallback=$enabled for ${param.packageName}")
        } catch (t: Throwable) {
            Log.w(TAG, "enableOnBackInvokedCallback failed", t)
        }
        try {
            QqUiHook.install(this, param.classLoader)
        } catch (t: Throwable) {
            Log.e(TAG, "install hooks failed", t)
        }
    }
}
