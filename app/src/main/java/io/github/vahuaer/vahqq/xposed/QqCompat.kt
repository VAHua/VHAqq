package io.github.vahuaer.vahqq.xposed

import android.util.Log
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * QQ 版本兼容层：把「按混淆名猜方法」换成「按接口 + 按签名 + 分层回退」。
 *
 * 背景（QQ 9.3.75 实测）：QQ 时代的代码在 recentContactService wrapper 上直接找
 * `name == "a" && parameterCount == 0 && 返回 List`。QQ 上同名方法确实存在（`a()Ljava/util/List;`），
 * 但方法体读的是 `RecentContactService.o`（int → RecentContactListChangedInfo 的 map）后取
 * `getChangedList()`——**返回的是「变化列表」而不是全量最近会话**，冷启动通常为 null。
 * 所以按名字猜在 QQ 上必然踩空，这里改成：
 *
 * - **L1 公共内核接口**：`com.tencent.qqnt.kernel.nativeinterface.IKernelRecentContactService`
 *   的 `getRecentContactListSync()` / `getRecentContactListSyncLimit(int)` /
 *   `getRecentContactInfos(callback)`（同步快照最可靠，回调次之）；
 * - **L2 wrapper 泛扫**：按「返回可赋给 List」+「参数数 0..2 且只含 int/long/String/boolean」
 *   的签名特征找候选，优先无参，取第一个能调用成功的；
 * - **L3**：全失败返回 null，节流打日志（调用方 120ms 轮询，不能刷屏）。
 *
 * 约定：本对象所有方法**不抛异常**，失败返回 null/false 并打 `qqcompat:` 前缀日志。
 * 不做业务改写——混淆点的类存在性探测（[findClassOrNull]）只用于「缺失就降级」。
 */
internal object QqCompat {

    private const val TAG = "ModernQQ"
    private const val P = "qqcompat:"

    // ---- 已知的 QQ 内核类型（QQ 9.3.75 dexdump 实测） ----

    /** 最近会话原生服务接口（$CppProxy 实现）。 */
    private const val IFACE_RECENT =
        "com.tencent.qqnt.kernel.nativeinterface.IKernelRecentContactService"

    /** 最近会话异步回调：`onResult(int code, String msg, ArrayList<RecentContactInfo>)`。 */
    private const val IFACE_RECENT_GET_CB =
        "com.tencent.qqnt.kernel.nativeinterface.IKernelRecentGetContactCallback"

    /** 同步快照返回体（errCode/errMsg/sortedContactList/changedList）。 */
    private const val CLS_COMPLETE_RECENT =
        "com.tencent.qqnt.kernel.nativeinterface.CompleteRecentContactInfo"

    /** 最近会话拉取上限（与 QQ 侧 `PlatformRecentContactsDataSource` 的 count=200 对齐）。 */
    private const val RECENT_LIMIT = 200

    /** 单次回调等待预算：超过就当这一档失败，继续下一档（总体由调用方 2s 预算兜住）。 */
    private const val RECENT_CALLBACK_WAIT_MS = 600L

    /** 失败日志节流窗口（调用方 120ms 一轮，1.5s 一条足够定位问题）。 */
    private const val MISS_LOG_INTERVAL_MS = 1_500L

    /**
     * 已知会被 QQ 版本改写映射的混淆点：只探测存在性，缺失就降级打日志，不在这里重写业务。
     * `troop.h/e/b/c` 是群操作回调链路，`avatar.api.impl.a` 是 legacy 头像路径助手。
     */
    private val KNOWN_OBFUSCATED_CLASSES = listOf(
        "com.tencent.qqnt.troop.h",
        "com.tencent.qqnt.troop.e",
        "com.tencent.qqnt.troop.b",
        "com.tencent.qqnt.troop.c",
        "com.tencent.mobileqq.avatar.api.impl.a",
    )

    /**
     * wrapper 泛扫允许的参数类型：只看标量（含包装类）。
     * 有标量约束才不会误调「一个对象参数」的业务方法（如 d(List, callback)）。
     */
    private val SIMPLE_PARAM_TYPES: Set<Class<*>> = buildSet {
        Int::class.javaPrimitiveType?.let { add(it) }
        add(Int::class.javaObjectType)
        Long::class.javaPrimitiveType?.let { add(it) }
        add(Long::class.javaObjectType)
        Boolean::class.javaPrimitiveType?.let { add(it) }
        add(Boolean::class.javaObjectType)
        add(String::class.java)
    }

    private val loggedMissingClasses: MutableSet<String> =
        java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())
    private val loggedNotes: MutableSet<String> =
        java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())

    @Volatile
    private var lastMissLogAt = 0L

    /** 命中结果 + 通道标识（日志里直接说明是哪一档、哪个签名命中的）。 */
    private class RecentHit(val list: List<Any?>, val channel: String)

    // ---------------------------------------------------------------------
    // 对外：最近会话
    // ---------------------------------------------------------------------

    /**
     * 读取最近会话（阻塞，需在 IO 线程调用）。
     *
     * @return 非空列表 = 拿到会话；空列表 = 通道可用但确实没有会话（新账号/刚清空）；
     *         null = 所有通道都不可用（调用方可继续等下一轮）。
     */
    fun recentContacts(kernelService: Any?, classLoader: ClassLoader?): List<Any?>? {
        if (kernelService == null) {
            logMiss("kernel service null")
            return null
        }
        val wrapper = runCatching {
            kernelService.javaClass.getMethod("getRecentContactService").invoke(kernelService)
        }.getOrNull()

        // 原生服务存在与否决定 L1 能不能用，也决定 L2 命中的结果是否可信（见下方注释）。
        val native = runCatching { nativeRecentService(kernelService, wrapper) }.getOrNull()

        // L1：公共内核接口（同步快照 → 限长快照 → 异步回调）。
        if (native != null) {
            runCatching { l1Native(native, classLoader) }
                .getOrElse { t ->
                    logNote("l1-throw", "$P L1 threw ${t.javaClass.simpleName} ${t.message}")
                    null
                }
                ?.let { hit ->
                    logHit(hit)
                    return hit.list
                }
        } else {
            logNote("l1-no-native", "$P L1 native recent service unavailable")
        }

        // L2：wrapper 泛扫（按签名，不按名字）。
        if (wrapper != null) {
            runCatching { l2WrapperScan(wrapper) }
                .getOrElse { t ->
                    logNote("l2-throw", "$P L2 threw ${t.javaClass.simpleName} ${t.message}")
                    null
                }
                ?.let { hit ->
                    // 原生服务在、但 L1 三档都空 → L2 拿到的很可能是「变化列表」而非全量，
                    // 这里如实标注，真机上看到这行就去查 sync 快照为什么空（errCode 见上文日志）。
                    if (native != null) {
                        logNote(
                            "l2-partial",
                            "$P L2 fallback while native service exists: ${hit.channel} count=${hit.list.size} " +
                                "(may be changed-list, not full snapshot)",
                        )
                    }
                    logHit(hit)
                    return hit.list
                }
        } else {
            logNote("no-wrapper", "$P kernel has no getRecentContactService()")
        }

        // L3：全失败。
        logMiss("no channel (wrapper=${wrapper?.javaClass?.simpleName ?: "null"})")
        return null
    }

    /**
     * 按 listType 读「分表」最近会话缓存（QQ 上是 `c0(I)`/`h5(I)`，QQ 上是 `x(I)`）。
     *
     * 与 [recentContacts] 同思路：只按签名找（非静态、返回 List、单个 int 参数），不认混淆名。
     * 多个候选逐个试，取第一个非空结果；全失败返回空列表（调用方本身还有内核/网络兜底）。
     */
    fun recentContactsByListType(wrapper: Any?, listType: Int): List<Any> {
        if (wrapper == null) return emptyList()
        val methods = runCatching {
            wrapper.javaClass.methods.asSequence()
                .filter { m ->
                    !java.lang.reflect.Modifier.isStatic(m.modifiers) && !m.isSynthetic &&
                        List::class.java.isAssignableFrom(m.returnType) &&
                        m.parameterCount == 1 &&
                        (m.parameterTypes[0] == Int::class.javaPrimitiveType ||
                            m.parameterTypes[0] == Int::class.javaObjectType)
                }
                .sortedWith(compareBy({ it.name.length }, { it.name }))
                .toList()
        }.getOrNull().orEmpty()
        for (m in methods) {
            val out = runCatching { m.invoke(wrapper, listType) }.getOrNull() as? List<*> ?: continue
            val items = out.filterNotNull()
            if (items.isNotEmpty()) {
                logNote("listtype-hit", "$P listType=$listType hit ${m.name}(int) count=${items.size}")
                return items
            }
        }
        return emptyList()
    }

    // ---------------------------------------------------------------------
    // L1：公共内核接口
    // ---------------------------------------------------------------------

    private fun l1Native(native: Any, cl: ClassLoader?): RecentHit? {
        // 1) 同步全量快照：无回调、无等待，最可靠。
        syncSnapshot(native, "getRecentContactListSync", emptyArray())?.let {
            return RecentHit(it, "L1:${IFACE_RECENT.substringAfterLast('.')}.getRecentContactListSync()")
        }
        // 2) 限长同步快照：会话很多时避免超大列表拖慢首屏。
        syncSnapshot(native, "getRecentContactListSyncLimit", arrayOf<Any?>(RECENT_LIMIT))?.let {
            return RecentHit(
                it,
                "L1:IKernelRecentContactService.getRecentContactListSyncLimit($RECENT_LIMIT)",
            )
        }
        // 3) 异步回调：部分版本同步接口未预热会返回空，回调通道反倒有数据。
        asyncRecentInfos(native, cl)?.let {
            return RecentHit(
                it,
                "L1:IKernelRecentContactService.getRecentContactInfos(IKernelRecentGetContactCallback)",
            )
        }
        return null
    }

    /**
     * 找原生的最近会话服务：优先 `kernel.getWrapperSession().getRecentContactService()`，
     * 其次 wrapper 自身就是原生实现，最后 `wrapper.getService()`（BaseService → native）。
     * **按接口名判定**，不按类名猜混淆。
     */
    private fun nativeRecentService(kernelService: Any, wrapper: Any?): Any? {
        val fromSession = runCatching {
            val session = kernelService.javaClass.getMethod("getWrapperSession").invoke(kernelService)
            session?.javaClass?.getMethod("getRecentContactService")?.invoke(session)
        }.getOrNull()
        if (fromSession != null && implementsInterface(fromSession, IFACE_RECENT)) return fromSession

        if (wrapper != null && implementsInterface(wrapper, IFACE_RECENT)) return wrapper

        val fromWrapper = wrapper?.let {
            runCatching { it.javaClass.getMethod("getService").invoke(it) }.getOrNull()
        }
        if (fromWrapper != null && implementsInterface(fromWrapper, IFACE_RECENT)) return fromWrapper
        return null
    }

    /** 类（含父类）是否直接实现/继承指定接口名。 */
    private fun implementsInterface(target: Any, ifaceName: String): Boolean {
        var c: Class<*>? = target.javaClass
        var guard = 0
        while (c != null && guard++ < 32) {
            if (c.name == ifaceName) return true
            if (c.interfaces.any { it.name == ifaceName }) return true
            c = c.superclass
        }
        return false
    }

    /** 调 `getRecentContactListSync*` 并从 CompleteRecentContactInfo 里取排序后的会话列表。 */
    private fun syncSnapshot(service: Any, name: String, args: Array<Any?>): List<Any?>? {
        val method = service.javaClass.methods.firstOrNull {
            it.name == name && it.parameterCount == args.size
        } ?: return null
        val snapshot = runCatching { method.invoke(service, *args) }.getOrElse { t ->
            logNote("sync-fail:$name", "$P $name invoke failed ${t.javaClass.simpleName} ${t.message}")
            return null
        } ?: return null
        val code = (invokeGetter(snapshot, "getErrCode") as? Number)?.toInt() ?: 0
        if (code != 0) {
            logNote("sync-code:$name", "$P $name errCode=$code errMsg=${invokeGetter(snapshot, "getErrMsg")}")
            return null
        }
        // sortedContactList 是完整排序列表；changedList 只是增量，仅在前者缺失时兜底。
        val list = extractList(snapshot, "getSortedContactList")
            ?: extractList(snapshot, "getChangedList")
            ?: return null
        logNote("sync-ok:$name", "$P $name count=${list.size}")
        return list.takeIf { it.isNotEmpty() }
    }

    /** 异步 `getRecentContactInfos(callback)`：Proxy + CountDownLatch，超时即放弃。 */
    private fun asyncRecentInfos(service: Any, cl: ClassLoader?): List<Any?>? {
        val cbClass = findClassOrNull(IFACE_RECENT_GET_CB, cl) ?: return null
        val method = service.javaClass.methods.firstOrNull {
            it.name == "getRecentContactInfos" && it.parameterCount == 1 &&
                it.parameterTypes[0].isAssignableFrom(cbClass)
        } ?: return null
        val loader = cbClass.classLoader ?: cl ?: return null
        val holder = AtomicReference<List<Any?>?>(null)
        val latch = CountDownLatch(1)
        val callback = runCatching {
            Proxy.newProxyInstance(loader, arrayOf(cbClass)) { _, m, a ->
                when (m.name) {
                    "onResult" -> {
                        val code = (a?.getOrNull(0) as? Number)?.toInt() ?: -1
                        val raw = a?.getOrNull(2) as? List<*>
                        if (code == 0 && raw != null) {
                            val out = toAnyList(raw)
                            if (out.isNotEmpty()) holder.compareAndSet(null, out)
                        } else if (code != 0) {
                            logNote("async-code", "$P getRecentContactInfos errCode=$code")
                        }
                        latch.countDown()
                        null
                    }
                    "hashCode" -> System.identityHashCode(cbClass)
                    "equals" -> false
                    "toString" -> "modernqq:recentContactCallback"
                    else -> null
                }
            }
        }.getOrNull() ?: return null
        val invoked = runCatching { method.invoke(service, callback) }.isSuccess
        if (!invoked) {
            logNote("async-invoke", "$P getRecentContactInfos invoke failed")
            return null
        }
        if (!latch.await(RECENT_CALLBACK_WAIT_MS, TimeUnit.MILLISECONDS)) {
            logNote("async-timeout", "$P getRecentContactInfos timeout ${RECENT_CALLBACK_WAIT_MS}ms")
            return null
        }
        return holder.get()?.takeIf { it.isNotEmpty() }
    }

    // ---------------------------------------------------------------------
    // L2：wrapper 泛扫（按签名特征）
    // ---------------------------------------------------------------------

    private fun l2WrapperScan(wrapper: Any): RecentHit? {
        val candidates = wrapper.javaClass.methods.filter { m ->
            !Modifier.isStatic(m.modifiers) && !m.isSynthetic &&
                List::class.java.isAssignableFrom(m.returnType) &&
                m.parameterCount in 0..2 &&
                m.parameterTypes.all { isSimpleParam(it) }
        }.sortedWith(compareBy({ it.parameterCount }, { it.name }))
        if (candidates.isEmpty()) return null
        for (m in candidates) {
            val args = Array<Any?>(m.parameterCount) { i -> simpleArg(m.parameterTypes[i]) }
            val value = runCatching { m.invoke(wrapper, *args) }.getOrNull() as? List<*> ?: continue
            val out = toAnyList(value)
            // 空列表说明「方法调通了但没有数据」，继续找下一个候选，同时留一条线索日志。
            if (out.isEmpty()) {
                logNote("l2-empty:${m.name}/${m.parameterCount}", "$P L2 wrapper.${m.name}() returned empty")
                continue
            }
            return RecentHit(out, "L2:wrapper.${m.name}(${paramDesc(m)})")
        }
        return null
    }

    private fun isSimpleParam(t: Class<*>): Boolean = t in SIMPLE_PARAM_TYPES

    /** 用「中性值」调用候选方法：纯读取语义（listType=0 / 空字符串），不改宿主状态。 */
    private fun simpleArg(t: Class<*>): Any? = when (t) {
        Long::class.javaPrimitiveType, Long::class.javaObjectType -> 0L
        Boolean::class.javaPrimitiveType, Boolean::class.javaObjectType -> false
        String::class.java -> ""
        else -> 0
    }

    private fun paramDesc(m: Method): String =
        m.parameterTypes.joinToString(",") { it.simpleName.ifBlank { it.name } }

    // ---------------------------------------------------------------------
    // 对外：启动能力探测
    // ---------------------------------------------------------------------

    /**
     * 一次性能力报告，供启动时打一行日志：
     * `ModernQQ capabilities: kernel=ready recent=ready msg=ready buddy=ready ... classes=ok`
     *
     * 只做「服务是否拿到」与「已知混淆类是否存在」的探测，不发起任何业务请求。
     */
    fun capabilityReport(kernelService: Any?, classLoader: ClassLoader?): String = runCatching {
        val sb = StringBuilder("ModernQQ capabilities:")
        sb.append(" kernel=").append(if (kernelService != null) "ready" else "missing")
        val probes = listOf(
            "getRecentContactService" to "recent",
            "getMsgService" to "msg",
            "getBuddyService" to "buddy",
            "getProfileService" to "profile",
            "getAvatarService" to "avatar",
            "getEmojiService" to "emoji",
            "getGroupService" to "group",
        )
        var wrapper: Any? = null
        for ((getter, label) in probes) {
            val service = kernelService?.let { kernel ->
                runCatching { kernel.javaClass.getMethod(getter).invoke(kernel) }.getOrNull()
            }
            if (label == "recent") wrapper = service
            sb.append(' ').append(label).append('=').append(if (service != null) "ready" else "missing")
        }
        // 最近会话再标注一档：有原生同步服务说明会话列表能拿全量，否则只能靠 wrapper 泛扫。
        val native = kernelService?.let { nativeRecentService(it, wrapper) }
        sb.append(" recentSync=").append(if (native != null) "ready" else "missing")
        if (findClassOrNull(CLS_COMPLETE_RECENT, classLoader) == null) {
            sb.append(" completeInfo=missing")
        }
        val missing = KNOWN_OBFUSCATED_CLASSES.filter { findClassOrNull(it, classLoader) == null }
        sb.append(" classes=")
        sb.append(
            if (missing.isEmpty()) "ok"
            else missing.joinToString(",") { it.substringAfterLast('.') } + "=missing",
        )
        sb.toString()
    }.getOrElse { t ->
        "ModernQQ capabilities: probe failed ${t.javaClass.simpleName} ${t.message}"
    }

    // ---------------------------------------------------------------------
    // 对外：安全探测工具
    // ---------------------------------------------------------------------

    /**
     * 安全取类：不存在返回 null 并（按类名去重）记一次缺失日志。
     * 调用方据此降级，不要当成异常。
     */
    fun findClassOrNull(name: String, classLoader: ClassLoader? = null): Class<*>? {
        val cl = classLoader ?: ModernQQModule.hostClassLoader
        if (cl == null) {
            logMissingClass(name, "no host classloader")
            return null
        }
        val found = runCatching { Class.forName(name, false, cl) }.getOrNull()
        if (found == null) logMissingClass(name, "not found")
        return found
    }

    /** 类是否存在（不加载初始化，不抛异常）。 */
    fun hasClass(name: String, classLoader: ClassLoader? = null): Boolean =
        findClassOrNull(name, classLoader) != null

    // ---------------------------------------------------------------------
    // 内部工具
    // ---------------------------------------------------------------------

    private fun invokeGetter(target: Any, name: String): Any? =
        runCatching { target.javaClass.getMethod(name).invoke(target) }.getOrNull()

    private fun extractList(target: Any, getter: String): List<Any?>? {
        val raw = invokeGetter(target, getter) as? List<*> ?: return null
        return toAnyList(raw).takeIf { it.isNotEmpty() }
    }

    private fun toAnyList(raw: List<*>): ArrayList<Any?> {
        val out = ArrayList<Any?>(raw.size)
        for (item in raw) if (item != null) out.add(item)
        return out
    }

    private fun logHit(hit: RecentHit) {
        Log.i(TAG, "$P recentContacts hit channel=${hit.channel} count=${hit.list.size}")
    }

    private fun logMiss(reason: String) {
        val now = android.os.SystemClock.uptimeMillis()
        val last = lastMissLogAt
        if (now - last < MISS_LOG_INTERVAL_MS) return
        lastMissLogAt = now
        Log.w(TAG, "$P recentContacts miss: $reason")
    }


    // ------------------------------------------------------------------
    // 头像服务
    // ------------------------------------------------------------------

    /** QQ 内核里名字没变的头像原生接口（`getAvatarPath` / `forceDownloadAvatar` 等都在这里）。 */
    private const val IFACE_NATIVE_AVATAR =
        "com.tencent.qqnt.kernel.nativeinterface.IKernelAvatarService"

    /**
     * 拿 QQ 的 [IFACE_NATIVE_AVATAR] 实例。
     *
     * 为什么不是 `kernel.getAvatarService().getService()`：QQ 9.2/9.3 上 `getAvatarService()`
     * 返回的是混淆接口 `com.tencent.qqnt.kernel.api.h`（只有 getAvatarPath/getGroupAvatarPath 两个方法），
     * 实现类 `api.impl.c` **没有** `getService()`，所以旧写法永远拿不到原生接口——
     * 结果是「查得到路径但从不触发下载」，没缓存过的会话头像就一直是空的。
     *
     * 真正的入口是 `IKernelService.getWrapperSession()` → `IQQNTWrapperSession.getAvatarService()`。
     * 三档回退，失败返回 null：
     * 1. wrapper session 的 getAvatarService()；
     * 2. 旧的 `avatarService.getService()`（保留给结构没变的版本）；
     * 3. 在 kernel 上按返回类型扫一遍。
     */
    fun nativeAvatarService(kernelService: Any?, classLoader: ClassLoader? = null): Any? {
        if (kernelService == null) return null
        cachedNativeAvatar?.let { return it }

        // 1) kernel.getWrapperSession().getAvatarService()
        runCatching {
            val session = kernelService.javaClass.getMethod("getWrapperSession").invoke(kernelService)
            val service = session?.javaClass
                ?.getMethod("getAvatarService")
                ?.invoke(session)
            if (service != null) {
                logNote("avatar:via-session", "$P avatar service via wrapperSession")
                cachedNativeAvatar = service
                return service
            }
        }.onFailure { logNote("avatar:session-fail", "$P avatar session path failed: ${it.javaClass.simpleName}") }

        // 2) 旧路径：kernel.getAvatarService().getService()
        runCatching {
            val wrapper = kernelService.javaClass.getMethod("getAvatarService").invoke(kernelService)
            val service = wrapper?.javaClass?.getMethod("getService")?.invoke(wrapper)
            if (service != null) {
                logNote("avatar:via-getService", "$P avatar service via getService()")
                cachedNativeAvatar = service
                return service
            }
        }.onFailure { logNote("avatar:getService-fail", "$P avatar getService path failed: ${it.javaClass.simpleName}") }

        // 3) 按返回类型在 kernel 上泛扫（兜住 getter 改名）
        runCatching {
            val iface = findClassOrNull(IFACE_NATIVE_AVATAR, classLoader) ?: return null
            kernelService.javaClass.methods.firstOrNull { m ->
                m.parameterCount == 0 && iface.isAssignableFrom(m.returnType)
            }?.let { m ->
                val service = m.invoke(kernelService)
                if (service != null) {
                    logNote("avatar:via-scan", "$P avatar service via ${m.name}()")
                    cachedNativeAvatar = service
                    return service
                }
            }
        }.onFailure { logNote("avatar:scan-fail", "$P avatar scan failed: ${it.javaClass.simpleName}") }

        logNote("avatar:none", "$P avatar native service not found")
        return null
    }

    @Volatile
    private var cachedNativeAvatar: Any? = null

    /** 同一 key 只打一次（通道探测失败的原始异常/错误码）。 */
    private fun logNote(key: String, message: String) {
        if (!loggedNotes.add(key)) return
        Log.i(TAG, message)
    }

    private fun logMissingClass(name: String, why: String) {
        if (!loggedMissingClasses.add(name)) return
        Log.w(TAG, "$P class missing $name ($why)")
    }
}
