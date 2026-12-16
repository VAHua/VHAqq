package io.github.vahuaer.vahqq.ui.screen.chat

import android.content.Context
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalContext

/**
 * 附件面板的排序。
 *
 * 顺序按枚举名存进 SharedPreferences（`modernqq_attach_order`，逗号分隔），
 * 读到未知项直接忽略，新增的枚举项自动补到末尾，保证升级后不会丢项。
 */
internal object AttachOrder {
    private const val PREFS = "modernqq_attach_order"
    private const val KEY = "order"

    fun load(context: Context): List<ChatAttachAction> {
        val all = ChatAttachAction.entries
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
            .orEmpty()
        if (raw.isBlank()) return all.toList()
        val saved = raw.split(',')
            .mapNotNull { name -> all.firstOrNull { it.name == name } }
            .distinct()
        // 补上本次版本新增、但存档里没有的动作。
        return saved + all.filterNot { it in saved }
    }

    fun save(context: Context, order: List<ChatAttachAction>) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, order.joinToString(",") { it.name })
            .apply()
    }
}

/** 面板里用：读取顺序 + 移动一项（并落盘）。 */
@Composable
internal fun rememberAttachOrder(): Pair<List<ChatAttachAction>, (Int, Int) -> Unit> {
    val context = LocalContext.current
    var order by remember { mutableStateOf(AttachOrder.load(context)) }
    val move: (Int, Int) -> Unit = { from, to ->
        if (from != to && from in order.indices && to in order.indices) {
            val next = order.toMutableList()
            val item = next.removeAt(from)
            next.add(to, item)
            order = next
            AttachOrder.save(context, next)
        }
    }
    return order to move
}

/**
 * 长按拖动排序：按下后按「跨过多少格」把当前项移动到目标下标。
 *
 * [index] 是这一项在**整个顺序表**里的下标（不是行/列），[columns] 是每行列数，
 * 所以竖直拖动 1 格 = 下标 ±columns、水平拖动 1 格 = ±1。
 */
@Composable
internal fun Modifier.attachReorder(
    index: Int,
    columns: Int,
    total: Int,
    cellWidthPx: Float,
    cellHeightPx: Float,
    onDraggingChange: (Boolean) -> Unit,
    onMove: (Int, Int) -> Unit,
    onDragDelta: (Offset) -> Unit = {},
): Modifier {
    val currentIndex by rememberUpdatedState(index)
    val draggingChange by rememberUpdatedState(onDraggingChange)
    val move by rememberUpdatedState(onMove)
    val dragDelta by rememberUpdatedState(onDragDelta)
    return this.pointerInput(columns, total) {
        var accum = Offset.Zero
        detectDragGesturesAfterLongPress(
            onDragStart = {
                accum = Offset.Zero
                draggingChange(true)
                dragDelta(Offset.Zero)
            },
            onDragEnd = {
                draggingChange(false)
                dragDelta(Offset.Zero)
            },
            onDragCancel = {
                draggingChange(false)
                dragDelta(Offset.Zero)
            },
            onDrag = { change, dragAmount ->
                change.consume()
                accum += dragAmount
                dragDelta(accum)
                val colStep = (accum.x / cellWidthPx.coerceAtLeast(1f)).roundToInt()
                val rowStep = (accum.y / cellHeightPx.coerceAtLeast(1f)).roundToInt()
                val target = (currentIndex + rowStep * columns + colStep)
                    .coerceIn(0, (total - 1).coerceAtLeast(0))
                if (target != currentIndex) {
                    move(currentIndex, target)
                    accum = Offset.Zero
                    dragDelta(Offset.Zero)
                }
            },
        )
    }
}

/**
 * 排序变化时的位移动画：每项记住自己上一次的槽位，顺序一变就按「旧槽位 − 新槽位」
 * 的像素差把内容先摆到旧位置，再动画回到 0，看起来就是整块滑动换位。
 *
 * [index] 必须是这一项在当前顺序表里的下标（配合 `key(action)` 使用，状态才能跟着项走）。
 */
@Composable
internal fun Modifier.attachPlacement(
    index: Int,
    columns: Int,
    cellWidthPx: Float,
    cellHeightPx: Float,
): Modifier {
    var previousIndex by remember { mutableStateOf(index) }
    val shift = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    androidx.compose.runtime.LaunchedEffect(index) {
        val old = previousIndex
        if (old != index && cellWidthPx > 0f && cellHeightPx > 0f && columns > 0) {
            val dx = ((old % columns) - (index % columns)) * cellWidthPx
            val dy = ((old / columns) - (index / columns)) * cellHeightPx
            if (dx != 0f || dy != 0f) {
                shift.snapTo(Offset(dx, dy))
                shift.animateTo(
                    targetValue = Offset.Zero,
                    animationSpec = spring(
                        stiffness = Spring.StiffnessMediumLow,
                        dampingRatio = Spring.DampingRatioNoBouncy,
                    ),
                )
            }
        }
        previousIndex = index
    }
    return this.offset {
        androidx.compose.ui.unit.IntOffset(
            shift.value.x.roundToInt(),
            shift.value.y.roundToInt(),
        )
    }
}
