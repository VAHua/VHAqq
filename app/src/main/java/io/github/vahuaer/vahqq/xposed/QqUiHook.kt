package io.github.vahuaer.vahqq.xposed

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * QQ 侧 hook：在主框架 Activity 的生命周期节点上挂载自写 Compose 界面。
 *
 * - `Activity.onResume`：首帧进入主界面时挂载（QQ 在 `onCreate` 里完成 setContentView，
 *   `onResume` 时 decorView 已就绪）
 * - `Activity.onWindowFocusChanged(true)`：窗口获得焦点时补挂一次，防止 QQ 之后
 *   重建/替换界面导致覆盖层丢失
 *
 * 只处理 `SplashActivity`（QQ 的主框架页 / 登录页）。其它 Activity（聊天详情等）暂时保留
 * QQ 原样，后续步骤再逐步接管。
 *
 * 登录守卫：QQ 的 SplashActivity 同时承载登录页，未登录时 decorView 里还是登录视图，
 * 这时挂 Compose 会白屏（我们的数据源拿不到 uid/puin）。所以挂载前先看
 * `mqq.app.MobileQQ.sMobileQQ.peekAppRuntime()` 的 `getCurrentUid()`（或 `getCurrentUin()`），
 * 为空就保持 QQ 原生界面，并按 ≤1 次/秒 的频率重试；登录成功后下一次重试自然挂上。
 */
internal object QqUiHook {

    private const val TAG = "ModernQQ"

    /** QQ 的主框架 Activity（Manifest 里的 launcher activity）。 */
    const val MAIN_ACTIVITY = "com.tencent.mobileqq.activity.SplashActivity"

    /** 登录未完成时的重试间隔：至少 1000ms 一次，避免在登录页空转。 */
    private const val LOGIN_RETRY_INTERVAL_MS = 1000L

    /** 单轮重试上限（约 3 分钟）；宿主再触发生命周期回调时计数归零重新开始。 */
    private const val LOGIN_RETRY_MAX_ATTEMPTS = 180

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    /** 是否已排了一次延迟重试（防止 onResume + onWindowFocusChanged 同时排队）。 */
    @Volatile
    private var loginRetryScheduled = false

    /** 本轮已经重试过多少次。 */
    @Volatile
    private var loginRetryAttempts = 0

    /** 宿主是否已登录（拿不到运行时一律当未登录）。 */
    private fun isHostLoggedIn(): Boolean = runCatching {
        val cl = ModernQQModule.hostClassLoader ?: return@runCatching false
        val mobileQQClass = Class.forName("mqq.app.MobileQQ", false, cl)
        val mobileQQ = mobileQQClass.getField("sMobileQQ").get(null) ?: return@runCatching false
        val runtime = mobileQQClass.getMethod("peekAppRuntime").invoke(mobileQQ)
            ?: return@runCatching false
        val uid = runCatching {
            runtime.javaClass.getMethod("getCurrentUid").invoke(runtime) as? String
        }.getOrNull()
        val uin = runCatching {
            runtime.javaClass.getMethod("getCurrentUin").invoke(runtime) as? String
        }.getOrNull()
        !uid.isNullOrBlank() || !uin.isNullOrBlank()
    }.getOrDefault(false)

    fun install(module: ModernQQModule, classLoader: ClassLoader) {
        hookActivityResume(module)
        hookSearchPrefill(module)
        hookWindowFocus(module)
        hookLifecycle(module, "onPause") { activity -> UiHost.onActivityPause(activity) }
        hookLifecycle(module, "onStop") { activity -> UiHost.onActivityStop(activity) }
        hookLifecycle(module, "onDestroy") { activity -> UiHost.onActivityDestroyed(activity) }
        hookNewIntent(module)
        hookBackPressed(module, classLoader)
        hookKeyDown(module, classLoader)
        hookActivityResult(module, classLoader)
        hookExternalJump(module, classLoader)
        hookAnnouncementResponse(module, classLoader)
        hookGroupCardShareArk(module, classLoader)
        Log.i(TAG, "QQ lifecycle hooks installed")
    }


    /** 群名片分享：服务端 0x9409 回包里的 templateData 才是带 authSig 的整段 ARK JSON。
     *  hook `troopmanager.api.impl.a#onResult(int, String, CreateGroupProfileShareRsp)`，
     *  读到 templateName == "ark_contact" 时把 templateData 交给 QqBridge 缓存。
     */
    private fun hookGroupCardShareArk(module: ModernQQModule, classLoader: ClassLoader) {
        val clazz = runCatching {
            classLoader.loadClass("com.tencent.mobileqq.troop.troopmanager.api.impl.a")
        }.getOrNull()
        if (clazz == null) {
            Log.w(TAG, "hookGroupCardShareArk: class not found")
            return
        }
        var hooked = 0
        clazz.declaredMethods.filter { it.name == "onResult" }.forEach { method ->
            runCatching {
                module.hook(method).intercept { chain ->
                    val result = chain.proceed()
                    runCatching {
                        val rsp = chain.args?.lastOrNull() ?: return@runCatching
                        val info = rsp.javaClass.getMethod("getInfo").invoke(rsp) ?: return@runCatching
                        val templateName = info.javaClass.getMethod("getTemplateName").invoke(info) as? String
                        val resourceId = info.javaClass.getMethod("getResourceId").invoke(info) as? String
                        val templateData = rsp.javaClass.getMethod("getTemplateData").invoke(rsp) as? String
                        if (templateName == "ark_contact" && !resourceId.isNullOrBlank() && !templateData.isNullOrBlank()) {
                            Log.i(TAG, "hookGroupCardShareArk: got signed ark resource=$resourceId len=${templateData.length}")
                            QqBridge.onNativeGroupCardArk(resourceId, templateData)
                        }
                    }.onFailure { Log.w(TAG, "hookGroupCardShareArk: parse failed ${it.message}") }
                    result
                }
                hooked++
            }.onFailure { Log.w(TAG, "hookGroupCardShareArk: hook ${method.name} failed ${it.message}") }
        }
        Log.i(TAG, "hookGroupCardShareArk: hooked $hooked onResult")
    }

    /** 拦截 QQ 群公告 SSO 响应（0x8f9_14 与 0x852_48），解析全部公告。 */
    private fun hookAnnouncementResponse(module: ModernQQModule, classLoader: ClassLoader) {
        val clazz = runCatching {
            Class.forName(
                "com.tencent.mobileqq.troop.announcement.api.impl.TroopAnnouncementHandler",
                false,
                classLoader,
            )
        }.getOrNull()
        if (clazz == null) {
            // 只告警，不影响其它 hook（QQ 换版本可能改包路径）。
            Log.w(TAG, "announcement handler class not found")
            return
        }
        val k1 = clazz.declaredMethods.firstOrNull { it.name == "K1" && it.parameterCount == 3 }
        val j1 = clazz.declaredMethods.firstOrNull { it.name == "J1" && it.parameterCount == 3 }
        Log.i(TAG, "announcement hooks: K1=${k1 != null} J1=${j1 != null}")
        if (k1 != null) {
            runCatching {
                module.hook(k1).intercept { chain ->
                    QqBridge.rememberAnnouncementTag(chain.args.getOrNull(0))
                    val result = chain.proceed()
                    Log.i(TAG, "K1 hit")
                    (chain.args.getOrNull(2) as? ByteArray)?.let { QqBridge.captureFeedsResponse(it) }
                    result
                }
            }.onFailure { Log.w(TAG, "hook K1 failed: ${it.message}") }
        }
        if (j1 != null) {
            runCatching {
                module.hook(j1).intercept { chain ->
                    QqBridge.rememberAnnouncementTag(chain.args.getOrNull(0))
                    Log.i(TAG, "J1 args=${chain.args.map { it?.javaClass?.simpleName }}")
                    val result = chain.proceed()
                    Log.i(TAG, "J1 hit")
                    (chain.args.getOrNull(2) as? ByteArray)?.let { QqBridge.capture48Response(it) }
                    result
                }
            }.onFailure { Log.w(TAG, "hook J1 failed: ${it.message}") }
        }
    }

    private fun hookLifecycle(module: ModernQQModule, name: String, callback: (Activity) -> Unit) {
        val method = Activity::class.java.getDeclaredMethod(name)
        module.hook(method).intercept { chain ->
            val result = chain.proceed()
            (chain.thisObject as? Activity)?.let(callback)
            result
        }
    }

    /**
     * 主界面里按返回键时先交给 Compose 的返回处理（NavigationBackHandler），处理不了才走 QQ 原逻辑。
     *
     * QQ 的 `AppActivity.onBackPressed()` 重写后**不会调用 super**，所以 hook `Activity.onBackPressed`
     * 抓不到；必须直接 hook `mqq.app.AppActivity.onBackPressed`。
     */
    private fun hookBackPressed(module: ModernQQModule, classLoader: ClassLoader) {
        // 不能只 hook mqq.app.AppActivity：SplashActivity / QBaseActivity 可能自己重写 onBackPressed
        // 且不调用 super，那样系统返回键会直接走到 QQ 原生返回逻辑（把整个任务 finish/退后台）。
        // 沿 SplashActivity 继承链找到第一处声明 onBackPressed 的类 hook；再兜底 AppActivity / Activity。
        val seen = HashSet<String>()
        var hooked = 0
        for (startName in listOf(MAIN_ACTIVITY, "mqq.app.AppActivity")) {
            var cls: Class<*>? = runCatching { classLoader.loadClass(startName) }.getOrNull()
            while (cls != null && cls != Any::class.java) {
                val target = runCatching { cls!!.getDeclaredMethod("onBackPressed") }.getOrNull()
                if (target != null) {
                    val key = "${cls!!.name}#onBackPressed"
                    if (seen.add(key)) {
                        val hookedOk = runCatching {
                            module.hook(target).intercept { chain ->
                                val activity = chain.thisObject as? Activity
                                if (activity != null && activity.javaClass.name == MAIN_ACTIVITY &&
                                    UiHost.consumeBack(activity)
                                ) {
                                    null
                                } else {
                                    chain.proceed()
                                }
                            }
                            true
                        }.getOrDefault(false)
                        if (hookedOk) {
                            hooked++
                            Log.i(TAG, "hook onBackPressed on ${cls!!.name}")
                        }
                    }
                    // 找到最上层重写就够（子类若调 super 也会经过这里）；同一条链不再重复 hook。
                    break
                }
                cls = cls.superclass
            }
        }
        if (hooked == 0) Log.w(TAG, "onBackPressed not found; back key passthrough")
    }

    /**
     * 通知点击：QQ 主 Activity 是 singleTask，onNewIntent 才是热启动入口。
     * 取出通知带的会话 id 交给 [io.github.vahuaer.vahqq.data.source.NavigationRequests]。
     */
    private fun hookNewIntent(module: ModernQQModule) {
        val method = runCatching {
            Activity::class.java.getDeclaredMethod("onNewIntent", android.content.Intent::class.java)
        }.getOrNull() ?: return
        module.hook(method).intercept { chain ->
            val result = chain.proceed()
            val activity = chain.thisObject as? Activity
            val intent = chain.args.firstOrNull() as? android.content.Intent
            if (activity?.javaClass?.name == MAIN_ACTIVITY) {
                runCatching { QqBridge.handleNativeImageEditResultIntent(intent) }
                runCatching {
                    io.github.vahuaer.vahqq.data.source.NavigationRequests.requestFromIntent(intent)
                }
            }
            result
        }
    }

    /** 原生搜索页：onResume 之后把待填关键词写进搜索框（打开「找人/找群」时预填号码）。 */
    private fun hookSearchPrefill(module: ModernQQModule) {
        val method = runCatching { Activity::class.java.getDeclaredMethod("onResume") }.getOrNull() ?: return
        module.hook(method).intercept { chain ->
            val result = chain.proceed()
            val activity = chain.thisObject as? Activity
            if (activity != null &&
                activity.javaClass.name == "com.tencent.mobileqq.search.activity.UniteSearchActivity"
            ) {
                // 搜索页可能还会重建一次内容，连填几次直到稳定。
                listOf(300L, 900L, 1600L).forEachIndexed { index, delay ->
                    mainHandler.postDelayed({
                        runCatching { QqBridge.applyPendingSearchKeyword(activity) }
                        if (index == 2) QqBridge.clearPendingSearchKeyword()
                    }, delay)
                }
            }
            result
        }
    }

    private var locProbeDone = false




    private fun hookActivityResume(module: ModernQQModule) {
        val method = Activity::class.java.getDeclaredMethod("onResume")
        module.hook(method).intercept { chain ->
            val result = chain.proceed()
            if (!locProbeDone && (chain.thisObject as? Activity)?.javaClass?.name ==
                "com.tencent.mobileqq.activity.SplashActivity"
            ) {
                locProbeDone = true
            }
            (chain.thisObject as? Activity)?.let { activity ->
                onActivityEvent(module, activity, hostEvent = true)
                if (isNativeMapPage(activity)) {
                    scheduleLocationSnapshot(activity, QqBridge.pendingLocationSnap)
                }
                if (isNativeLocationPicker(activity)) {
                    schedulePickerSnapshot(activity)
                }
            }
            result
        }
    }

    /**
     * 位置卡片缩略图：宿主 QQMapActivity 渲染完成后，把这扇窗口截成一张图存到缓存目录，
     * 我们的「位置卡片」下次渲染时就会带上真实的地图画面（与原生卡片一致）。
     */
    /** 位置详情页（宿主地图页）：两种候选类名，缩略图截图对它们都生效。 */
    private fun isNativeMapPage(activity: Activity): Boolean {
        val name = activity.javaClass.name
        return name == "com.tencent.biz.PoiMapActivity" ||
            name == "com.tencent.mobileqq.activity.QQMapActivity"
    }


    /** :map 进程里的轻量安装：只做「位置卡片缩略图」截图，不挂任何 UI hook。 */
    fun installMapSnapshot(module: ModernQQModule) {
        val method = Activity::class.java.getDeclaredMethod(
            "onWindowFocusChanged",
            Boolean::class.javaPrimitiveType,
        )
        module.hook(method).intercept { chain ->
            val result = chain.proceed()
            val hasFocus = chain.args.firstOrNull() as? Boolean == true
            val activity = chain.thisObject as? Activity
            if (hasFocus && activity != null && isNativeMapPage(activity)) {
                val path = activity.intent?.getStringExtra("modernqq_loc_snap")
                if (!path.isNullOrBlank()) {
                    scheduleLocationSnapshot(activity, java.io.File(path))
                }
            }
            result
        }
        Log.i(TAG, "map process snapshot hook installed")
    }

    private fun scheduleLocationSnapshot(activity: Activity, pending: java.io.File?) {
        val target = pending
        if (target == null) {
            Log.i(TAG, "location snapshot skipped: no pending target")
            return
        }
        if (target.isFile && target.length() > 0L) return
        mainHandler.postDelayed({
            runCatching {
                if (activity.isFinishing || activity.isDestroyed) return@postDelayed
                val window = activity.window ?: return@postDelayed
                val width = window.decorView.width
                val height = window.decorView.height
                if (width <= 0 || height <= 0) return@postDelayed
                val bitmap = android.graphics.Bitmap.createBitmap(
                    width,
                    height,
                    android.graphics.Bitmap.Config.ARGB_8888,
                )
                android.view.PixelCopy.request(
                    window,
                    bitmap,
                    { result ->
                        if (result == android.view.PixelCopy.SUCCESS) {
                            Thread {
                                runCatching {
                                    // 截中间一条 2:1 的地图区域，去掉顶部标题栏与底部按钮。
                                    val cropHeight = (width / 2).coerceAtMost(height)
                                    val top = ((height - cropHeight) / 2).coerceAtLeast(0)
                                    val cropped = android.graphics.Bitmap.createBitmap(
                                        bitmap,
                                        0,
                                        top,
                                        width,
                                        cropHeight,
                                    )
                                    target.parentFile?.mkdirs()
                                    java.io.FileOutputStream(target).use { output ->
                                        cropped.compress(
                                            android.graphics.Bitmap.CompressFormat.PNG,
                                            90,
                                            output,
                                        )
                                    }
                                    Log.i(TAG, "location snapshot saved: ${target.name}")
                                }.onFailure {
                                    Log.w(TAG, "location snapshot write failed: ${it.message}")
                                }
                            }.start()
                        } else {
                            Log.w(TAG, "location snapshot PixelCopy result=$result")
                        }
                    },
                    android.os.Handler(android.os.Looper.getMainLooper()),
                )
            }.onFailure { Log.w(TAG, "location snapshot failed: ${it.message}") }
        }, 1_600L)
    }

    /** 选点页（a3）：`QPublicFragmentActivity` + `PoiMapPartFragment`。 */
    private fun isNativeLocationPicker(activity: Activity): Boolean {
        if (activity.javaClass.name != "com.tencent.mobileqq.activity.QPublicFragmentActivity") return false
        val cls = activity.intent?.getStringExtra("public_fragment_class").orEmpty()
        return cls == "com.tencent.biz.map.poi.PoiMapPartFragment"
    }

    /**
     * 选点页截图：地图区占窗口上半部分，截一条 2:1 出来先存成 `_picker_pending.png`，
     * 等 `onActivityResult` 拿到坐标后由 `QqBridge` 改名成正式缩略图 —— 这样发送出去的位置卡片
     * 第一帧就带底图，不必等用户手动点开地图。
     */
    private fun schedulePickerSnapshot(activity: Activity) {
        val target = QqBridge.pickerSnapshotTarget() ?: return
        mainHandler.postDelayed({
            runCatching {
                if (activity.isFinishing || activity.isDestroyed) return@postDelayed
                val window = activity.window ?: return@postDelayed
                val width = window.decorView.width
                val height = window.decorView.height
                if (width <= 0 || height <= 0) return@postDelayed
                val bitmap = android.graphics.Bitmap.createBitmap(
                    width,
                    height,
                    android.graphics.Bitmap.Config.ARGB_8888,
                )
                android.view.PixelCopy.request(
                    window,
                    bitmap,
                    { result ->
                        if (result == android.view.PixelCopy.SUCCESS) {
                            Thread {
                                runCatching {
                                    val cropHeight = (width / 2).coerceAtMost(height)
                                    val top = ((height / 8).coerceAtLeast(0))
                                        .coerceAtMost((height - cropHeight).coerceAtLeast(0))
                                    val cropped = android.graphics.Bitmap.createBitmap(
                                        bitmap,
                                        0,
                                        top,
                                        width,
                                        cropHeight,
                                    )
                                    target.parentFile?.mkdirs()
                                    java.io.FileOutputStream(target).use { output ->
                                        cropped.compress(
                                            android.graphics.Bitmap.CompressFormat.PNG,
                                            90,
                                            output,
                                        )
                                    }
                                    Log.i(TAG, "picker snapshot saved")
                                }.onFailure {
                                    Log.w(TAG, "picker snapshot write failed: ${it.message}")
                                }
                            }.start()
                        } else {
                            Log.w(TAG, "picker snapshot PixelCopy result=$result")
                        }
                    },
                    android.os.Handler(android.os.Looper.getMainLooper()),
                )
            }.onFailure { Log.w(TAG, "picker snapshot failed: ${it.message}") }
        }, 1_200L)
    }

    private fun hookWindowFocus(module: ModernQQModule) {
        val method = Activity::class.java.getDeclaredMethod(
            "onWindowFocusChanged",
            Boolean::class.javaPrimitiveType,
        )
        module.hook(method).intercept { chain ->
            val result = chain.proceed()
            val hasFocus = chain.args.firstOrNull() as? Boolean == true
            if (hasFocus) {
                (chain.thisObject as? Activity)?.let { activity ->
                    onActivityEvent(module, activity, hostEvent = true)
                    if (activity.javaClass.name == "com.tencent.mobileqq.activity.QQMapActivity") {
                        scheduleLocationSnapshot(activity, QqBridge.pendingLocationSnap)
                    }
                }
            }
            result
        }
    }

    /**
     * QQ 的 QBaseActivity 把 startActivityForResult 交给
     * `JefsClass.checkAndDoSync(activity, intent, TeleScreenRunnable)` 做「离开 QQ」安全确认，
     * 会弹确认框且让结果拿不到。我们自己发起的照片/拍照/文件选择：
     * 直接把 TeleScreenRunnable 跑掉（它内部调用 startActivityForResultOriginal，
     * requestCode 保留），跳过确认框。
     */
    private fun hookExternalJump(module: ModernQQModule, classLoader: ClassLoader) {
        val method = runCatching {
            Class.forName("com.tencent.mobileqq.haoliyou.JefsClass", false, classLoader)
                .methods
                .firstOrNull { it.name == "checkAndDoSync" && it.parameterCount == 3 }
        }.getOrNull()
        if (method == null) {
            Log.w(TAG, "JefsClass.checkAndDoSync not found, external jump confirm stays")
            return
        }
        runCatching {
            module.hook(method).intercept { chain ->
                if (UiHost.consumeExternalLaunchExpectation()) {
                    val todo = chain.args[2] as? Runnable
                    if (todo != null) {
                        runCatching { todo.run() }
                            .onFailure { Log.w(TAG, "direct launch failed: ${it.message}") }
                        return@intercept null
                    }
                }
                chain.proceed()
            }
        }.onFailure { Log.w(TAG, "hook JefsClass failed: ${it.message}") }
    }

    /**
     * 照片选择 / 拍照 / 文件选择需要 Activity 结果：QQ 的返回结果最终会走到
     * `mqq.app.AppActivity.doOnActivityResult`（SplashActivity 重写后也调 super），
     * 这里把结果转发给 [UiHost.dispatchActivityResult]。
     */
    private fun hookActivityResult(module: ModernQQModule, classLoader: ClassLoader) {
        val intentClass = android.content.Intent::class.java
        val appActivityResult = runCatching {
            Class.forName("mqq.app.AppActivity", false, classLoader)
                .getDeclaredMethod(
                    "doOnActivityResult",
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                    intentClass,
                )
        }.getOrNull()
        appActivityResult?.let { method ->
            runCatching {
                module.hook(method).intercept { chain ->
                    val activity = chain.thisObject as? Activity
                    val args = chain.args
                    if (activity != null && args.size >= 3) {
                        UiHost.dispatchActivityResult(
                            activity,
                            (args[0] as? Number)?.toInt() ?: 0,
                            (args[1] as? Number)?.toInt() ?: 0,
                            args[2] as? android.content.Intent,
                        )
                    }
                    chain.proceed()
                }
            }
        }
        // 新增：位置选点页（QQMapActivity）返回结果 → 组装位置消息发出。
        runCatching {
            val baseMethod = Activity::class.java.getDeclaredMethod(
                "onActivityResult",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                intentClass,
            )
            module.hook(baseMethod).intercept { chain ->
                val args = chain.args
                if (args.size >= 3) {
                    QqBridge.handleLocationPickerResult(
                        (args[0] as? Number)?.toInt() ?: 0,
                        (args[1] as? Number)?.toInt() ?: 0,
                        args[2],
                    )
                }
                chain.proceed()
            }
        }

        // 兜底：Activity.onActivityResult（部分路径可能不经过 doOnActivityResult）
        runCatching {
            val baseMethod = Activity::class.java.getDeclaredMethod(
                "onActivityResult",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                intentClass,
            )
            module.hook(baseMethod).intercept { chain ->
                val activity = chain.thisObject as? Activity
                val args = chain.args
                if (activity != null && args.size >= 3) {
                    UiHost.dispatchActivityResult(
                        activity,
                        (args[0] as? Number)?.toInt() ?: 0,
                        (args[1] as? Number)?.toInt() ?: 0,
                        args[2] as? android.content.Intent,
                    )
                }
                chain.proceed()
            }
        }
    }

    /**
     * QQ 的返回键实际走 `SplashActivity.doOnKeyDown(KEYCODE_BACK)` → `MainFragment.doOnKeyDown`，
     * 根本不会到 `onBackPressed`。这里在 SplashActivity 这一层截住，先交给我们的 Compose 返回处理。
     */
    private fun hookKeyDown(module: ModernQQModule, classLoader: ClassLoader) {
        val method = runCatching {
            classLoader.loadClass(MAIN_ACTIVITY).getDeclaredMethod(
                "doOnKeyDown",
                Int::class.javaPrimitiveType,
                android.view.KeyEvent::class.java,
            )
        }.getOrNull()
        if (method == null) {
            Log.w(TAG, "SplashActivity.doOnKeyDown not found")
            return
        }
        module.hook(method).intercept { chain ->
            val keyCode = chain.getArg(0) as? Int ?: -1
            val activity = chain.thisObject as? Activity
            val consumed = keyCode == android.view.KeyEvent.KEYCODE_BACK && activity != null &&
                UiHost.consumeBack(activity)
            if (consumed) {
                true
            } else {
                chain.proceed()
            }
        }
    }

    /**
     * @param hostEvent true 表示来自宿主自己的生命周期回调（不是我们排的重试），
     *   此时把登录重试计数归零 —— 宿主再次 resume/focus 说明登录态可能变了。
     */
    private fun onActivityEvent(module: ModernQQModule, activity: Activity, hostEvent: Boolean = false) {
        if (activity.javaClass.name != MAIN_ACTIVITY) return
        if (activity.isFinishing) return
        if (hostEvent) {
            loginRetryAttempts = 0
            // QQ 图片编辑器可能把调用方 Activity 重新拉起并带 PhotoConst.SINGLE_PHOTO_PATH。
            runCatching { QqBridge.handleNativeImageEditResultIntent(activity.intent) }
            // 冷启动：从通知点进来时 launcher intent 带会话 id（热启动走 hookNewIntent）。
            // 只在宿主自己的生命周期回调里读：读一次就会 removeExtra，重试时不必再碰。
            runCatching {
                io.github.vahuaer.vahqq.data.source.NavigationRequests.requestFromIntent(activity.intent)
            }
        }
        // 用户主动切到 QQ 原生界面后不要再补挂（UiHost 内部也会挡，这里省一次反射）。
        if (UiHost.isNativeUiMode()) return
        if (!isHostLoggedIn()) {
            scheduleLoginRetry(module, activity)
            return
        }
        loginRetryAttempts = 0
        UiHost.ensureHosted(module, activity)
    }

    /**
     * 未登录：把挂载推迟到下一次重试。
     *
     * 节流：同一时刻只排一个延迟任务，间隔固定 [LOGIN_RETRY_INTERVAL_MS]，
     * 单轮最多 [LOGIN_RETRY_MAX_ATTEMPTS] 次（宿主再触发 onResume 会重新开始计数）。
     */
    private fun scheduleLoginRetry(module: ModernQQModule, activity: Activity) {
        synchronized(this) {
            if (loginRetryScheduled) return
            if (loginRetryAttempts >= LOGIN_RETRY_MAX_ATTEMPTS) {
                if (loginRetryAttempts == LOGIN_RETRY_MAX_ATTEMPTS) {
                    loginRetryAttempts++
                    Log.w(TAG, "host still not logged in after $LOGIN_RETRY_MAX_ATTEMPTS retries; wait for next host event")
                }
                return
            }
            loginRetryScheduled = true
            loginRetryAttempts++
            if (loginRetryAttempts == 1) {
                Log.i(TAG, "host not logged in yet; keep native ui and retry every ${LOGIN_RETRY_INTERVAL_MS}ms")
            }
        }
        mainHandler.postDelayed(
            {
                synchronized(this) { loginRetryScheduled = false }
                if (activity.isFinishing) return@postDelayed
                runCatching { onActivityEvent(module, activity) }
                    .onFailure { Log.w(TAG, "login retry failed: ${it.message}") }
            },
            LOGIN_RETRY_INTERVAL_MS,
        )
    }
}
