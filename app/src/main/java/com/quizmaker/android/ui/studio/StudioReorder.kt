package com.quizmaker.android.ui.studio

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal fun <T> moveStudioItem(items: List<T>, from: Int, to: Int): List<T> =
    if (from !in items.indices || to !in items.indices || from == to) items
    else items.toMutableList().apply { add(to, removeAt(from)) }

internal class StudioReorderState(private val list: LazyListState) {
    private data class Drag(val key: String, val position: Float)

    private var drag by mutableStateOf<Drag?>(null)

    val targetKey: String?
        get() = drag?.let { current ->
            list.layoutInfo.visibleItemsInfo.filter { it.key is String }
                .minByOrNull { abs(it.offset + it.size / 2f - current.position) }?.key as? String
        }

    fun start(key: String) {
        val row = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        drag = Drag(key, row.offset + row.size / 2f)
    }

    fun moveBy(amount: Float) { drag = drag?.let { it.copy(position = it.position + amount) } }
    fun cancel() { drag = null }

    fun finish(): Pair<String, String>? {
        val from = drag?.key
        val target = targetKey
        drag = null
        return if (from != null && target != null && from != target) from to target else null
    }
}

@Composable
internal fun StudioReorderHandle(
    key: String,
    label: String,
    state: StudioReorderState,
    onMove: (String, String) -> Unit
) {
    val move by rememberUpdatedState(onMove)
    Box(
        modifier = Modifier.size(48.dp).semantics { contentDescription = label }.pointerInput(key, state) {
            detectDragGestures(
                onDragStart = { state.start(key) },
                onDragCancel = state::cancel,
                onDragEnd = { state.finish()?.let { (source, target) -> move(source, target) } }
            ) { change, amount ->
                change.consume()
                state.moveBy(amount.y)
            }
        },
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Default.DragHandle, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
}
