package io.github.vahuaer.vahqq.data.repository

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import io.github.vahuaer.vahqq.appContext
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/**
 * 服务器侧「+1」同步的抽象层。
 *
 * 现实约束（别忘）：QQ 没有给第三方开放「往服务器写 +1/表情回应」的接口。我们已经确认过
 * `sendPlusOne` 只能做到「在本地会话里重发一次 / 转发一次」，这条消息在服务器上并没有被标记。
 * 所以这里做的是**可替换的同步骨架**：把「想同步什么」定义清楚（幂等键、冲突策略、失败回退），
 * 真接上服务端时只需要实现 [PlusOneTransport] 并替换 [PlusOneSync.transport]。
 *
 * 三条语义：
 * - **幂等键**：[PlusOneOp.key] = `chatId|msgId|action` 的 MD5。同一操作重复提交会被服务端认为是同一条，
 *   重试、重复点击、进程重启后的重放都不会产生额外效果。
 * - **冲突策略**：同一 (chatId, msgId) 以 `updatedAtMs` 大的为准；时间相同则 **Unmark 赢**
 *   （宁可少显示一个 +1，也不要错误地把没点过的消息标成点过）。
 * - **失败回退**：同步不可用/失败时**本地照常生效**（[PlusOneMarks] 已经是 UI 的唯一真相），
 *   操作进 outbox 排队，下次 [PlusOneSync.flush] 再推；服务端明确拒绝（[PushOutcome.Partial]）的条目
 *   直接丢弃并记日志，不无限重试。
 */
enum class PlusOneAction { Mark, Unmark }

/** 一条待同步的 +1 操作。[key] 是幂等键，[updatedAtMs] 参与冲突消解。 */
data class PlusOneOp(
    val chatId: String,
    val msgId: Long,
    val action: PlusOneAction,
    val updatedAtMs: Long,
    val key: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("chatId", chatId)
        .put("msgId", msgId)
        .put("action", action.name)
        .put("updatedAtMs", updatedAtMs)
        .put("key", key)

    companion object {
        /** 幂等键：同一会话同一条消息的同一种操作，永远得到同一个键。 */
        fun keyOf(chatId: String, msgId: Long, action: PlusOneAction): String {
            val raw = "$chatId|$msgId|${action.name}"
            val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun create(
            chatId: String,
            msgId: Long,
            action: PlusOneAction,
            updatedAtMs: Long = System.currentTimeMillis(),
        ): PlusOneOp = PlusOneOp(chatId, msgId, action, updatedAtMs, keyOf(chatId, msgId, action))

        fun fromJson(json: JSONObject): PlusOneOp? = runCatching {
            PlusOneOp(
                chatId = json.getString("chatId"),
                msgId = json.getLong("msgId"),
                action = PlusOneAction.valueOf(json.getString("action")),
                updatedAtMs = json.getLong("updatedAtMs"),
                key = json.getString("key"),
            )
        }.getOrNull()
    }
}

/** 推送结果。区分「暂时不可用（可重试）」和「明确拒绝（丢弃）」。 */
sealed interface PushOutcome {
    /** 全部接受。 */
    data object Ok : PushOutcome

    /** 服务端接受一部分、明确拒绝一部分（拒绝原因随 key 返回，永久失败）。 */
    data class Partial(val rejected: Map<String, String>) : PushOutcome

    /** 暂时不可用（无网络 / 未接入服务端）：保留 outbox，稍后重试。 */
    data class Unavailable(val reason: String) : PushOutcome

    /** 整批失败（服务端 5xx 等）：保留 outbox，稍后重试。 */
    data class Failed(val reason: String) : PushOutcome
}

/**
 * 服务端传输层。真接服务端时实现这个接口即可，UI 与本地记录都不用改。
 *
 * 约定：`push` 必须对同一 [PlusOneOp.key] 幂等；`pull` 返回 `sinceMs` 之后的所有操作，
 * 调用方用 [resolveConflict] 合并。
 */
interface PlusOneTransport {
    /** 传输层标识，仅用于日志。 */
    val kind: String

    suspend fun push(ops: List<PlusOneOp>): PushOutcome

    suspend fun pull(sinceMs: Long): List<PlusOneOp>
}

/** 没有服务端时的实现：一律返回不可用，于是所有操作都留在 outbox 里。 */
object NoopPlusOneTransport : PlusOneTransport {
    override val kind: String = "none"

    override suspend fun push(ops: List<PlusOneOp>): PushOutcome =
        PushOutcome.Unavailable("no-server-transport")

    override suspend fun pull(sinceMs: Long): List<PlusOneOp> = emptyList()
}

/** 冲突消解：同一 (chatId,msgId) 取 `updatedAtMs` 更大者；时间相同 Unmark 赢。 */
fun resolveConflict(current: PlusOneOp?, incoming: PlusOneOp): PlusOneOp = when {
    current == null -> incoming
    incoming.updatedAtMs > current.updatedAtMs -> incoming
    incoming.updatedAtMs < current.updatedAtMs -> current
    incoming.action == PlusOneAction.Unmark -> incoming
    else -> current
}

/** 本地 outbox：待推送的操作队列（进程重启后仍在）。 */
object PlusOneOutbox {

    private const val PREFS = "modernqq_plus_one_outbox"
    private const val KEY_OPS = "pending"
    private const val MAX_OPS = 500

    private fun prefs() = appContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun pending(): List<PlusOneOp> = runCatching {
        val raw = prefs().getString(KEY_OPS, null) ?: return emptyList()
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                PlusOneOp.fromJson(array.optJSONObject(i) ?: continue)?.let(::add)
            }
        }
    }.getOrDefault(emptyList())

    /** 入队；同一幂等键只保留最新一条（重放安全）。 */
    fun enqueue(op: PlusOneOp) {
        runCatching {
            val merged = LinkedHashMap<String, PlusOneOp>()
            pending().forEach { merged[it.key] = it }
            merged[op.key] = op
            val trimmed = merged.values.toList().takeLast(MAX_OPS)
            prefs().edit { putString(KEY_OPS, JSONArray().apply { trimmed.forEach { put(it.toJson()) } }.toString()) }
        }
    }

    /** 确认已被服务端接受（或明确拒绝）的条目，从队列移除。 */
    fun ack(keys: Collection<String>) {
        if (keys.isEmpty()) return
        runCatching {
            val rest = pending().filterNot { it.key in keys }
            prefs().edit { putString(KEY_OPS, JSONArray().apply { rest.forEach { put(it.toJson()) } }.toString()) }
        }
    }

    fun size(): Int = pending().size
}

/**
 * 「+1」同步编排：[record] 先落本地（UI 立刻生效），再尝试推送；推送不了的留在 outbox。
 *
 * 调用方：`ChatDetailScreen` 的 +1 成功分支调 [record]；页面 ON_RESUME 调 [flush] 补推。
 */
object PlusOneSync {

    private const val TAG = "ModernQQ"

    @Volatile
    var transport: PlusOneTransport = NoopPlusOneTransport

    /** 记录一次 +1（或撤销）。本地立即生效，返回是否本地状态有变化。 */
    fun record(chatId: String, msgId: Long, action: PlusOneAction = PlusOneAction.Mark): Boolean {
        if (chatId.isBlank() || msgId <= 0L) return false
        val changed = when (action) {
            PlusOneAction.Mark -> {
                val before = PlusOneMarks.marks(chatId)
                PlusOneMarks.mark(chatId, msgId)
                msgId !in before
            }

            PlusOneAction.Unmark -> PlusOneMarks.unmark(chatId, msgId)
        }
        if (!changed) return false
        PlusOneOutbox.enqueue(PlusOneOp.create(chatId, msgId, action))
        return true
    }

    /** 把 outbox 里的操作推给服务端。不可用/失败时保留队列并返回原因。 */
    suspend fun flush(): String {
        val ops = PlusOneOutbox.pending()
        if (ops.isEmpty()) return "empty"
        val result = runCatching { transport.push(ops) }
            .getOrElse { PushOutcome.Failed(it.message ?: it::class.java.simpleName) }
        return when (result) {
            is PushOutcome.Ok -> {
                PlusOneOutbox.ack(ops.map { it.key })
                Log.i(TAG, "plusOneSync: pushed=${ops.size} transport=${transport.kind}")
                "ok:${ops.size}"
            }

            is PushOutcome.Partial -> {
                PlusOneOutbox.ack(result.rejected.keys)
                Log.w(TAG, "plusOneSync: rejected=${result.rejected}")
                "partial:${result.rejected.size}"
            }

            is PushOutcome.Unavailable -> {
                Log.i(TAG, "plusOneSync: unavailable(${result.reason}) pending=${ops.size}")
                "unavailable:${result.reason}"
            }

            is PushOutcome.Failed -> {
                Log.w(TAG, "plusOneSync: failed(${result.reason}) pending=${ops.size}")
                "failed:${result.reason}"
            }
        }
    }

    /** 拉服务端操作并合并进本地（冲突策略见 [resolveConflict]）。 */
    suspend fun pullAndMerge(sinceMs: Long): Int {
        val incoming = runCatching { transport.pull(sinceMs) }.getOrDefault(emptyList())
        if (incoming.isEmpty()) return 0
        val current = HashMap<String, PlusOneOp>()
        var applied = 0
        incoming.forEach { op ->
            val merged = resolveConflict(current[op.key], op)
            current[op.key] = merged
            when (merged.action) {
                PlusOneAction.Mark -> PlusOneMarks.mark(merged.chatId, merged.msgId)
                PlusOneAction.Unmark -> PlusOneMarks.unmark(merged.chatId, merged.msgId)
            }
            applied++
        }
        Log.i(TAG, "plusOneSync: pulled=$applied transport=${transport.kind}")
        return applied
    }
}
