package at.casperzielinski.macrotracker.ui.home

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import at.casperzielinski.macrotracker.domain.DayRow
import at.casperzielinski.macrotracker.domain.blockOf
import at.casperzielinski.macrotracker.domain.move
import at.casperzielinski.macrotracker.domain.neighbourOf
import kotlin.math.abs

/**
 * Verschieben per langem Druck. Ein Eintrag bewegt sich allein, eine Section mit allen Einträgen.
 * Gilt für genau eine gespeicherte Reihenfolge [source]: Ändert sie sich, wird ein neuer State angelegt.
 */
@Stable
class DayReorderState(private val listState: LazyListState, private val source: List<DayRow>) {
    /** Reihenfolge auf dem Bildschirm, während und kurz nach dem Ziehen. */
    var rows by mutableStateOf(source)
        private set

    private var draggedKey by mutableStateOf<String?>(null)
    private var pointerY by mutableFloatStateOf(0f)

    /** Abstand vom Finger zur Oberkante der gezogenen Zeile. */
    private var grabOffset = 0f

    /** Zuletzt gemessene Höhen, auch von Zeilen, die gerade nicht sichtbar sind. */
    private val heights = mutableMapOf<String, Int>()

    val isDragging: Boolean get() = draggedKey != null

    fun isDragged(row: DayRow): Boolean {
        val block = draggedKey?.let { rows.blockOf(it) } ?: return false
        return rows.indexOf(row) in block
    }

    /** So weit liegt der gezogene Block von seinem Platz in der Liste entfernt. */
    fun dragOffset(): Float {
        val item = draggedItem() ?: return 0f
        return pointerY - grabOffset - top(item)
    }

    /** Beginnt das Ziehen, wenn bei [y] ein Eintrag oder eine Section liegt. */
    fun start(y: Float): Boolean {
        val item = listState.layoutInfo.visibleItemsInfo.find { y >= top(it) && y < top(it) + it.size } ?: return false
        val key = item.key as? String ?: return false
        if (rows.blockOf(key) == null) return false
        pointerY = y
        grabOffset = y - top(item)
        draggedKey = key
        return true
    }

    fun dragTo(y: Float) {
        pointerY = y
    }

    /** Gibt die neue Reihenfolge zurück oder null, wenn sich nichts geändert hat. */
    fun drop(): List<DayRow>? {
        draggedKey = null
        return rows.takeIf { it != source }
    }

    fun cancel() {
        draggedKey = null
        rows = source
    }

    /** Einmal pro Frame: am Rand scrollen und höchstens um einen Platz verschieben. */
    fun onFrame(edge: Float, scrollStep: Float) {
        val key = draggedKey ?: return
        val height = listState.layoutInfo.viewportSize.height
        when {
            pointerY < edge -> listState.dispatchRawDelta(-scrollStep)
            pointerY > height - edge -> listState.dispatchRawDelta(scrollStep)
        }
        listState.layoutInfo.visibleItemsInfo.forEach { item -> (item.key as? String)?.let { heights[it] = item.size } }

        val offset = dragOffset()
        val down = offset > 0
        val neighbour = rows.neighbourOf(key, down) ?: return
        // Erst ab der halben Höhe tauschen, dann springt der Block nicht gleich wieder zurück.
        if (abs(offset) > heightOf(neighbour) / 2f) {
            // Sonst hält die Liste die oberste sichtbare Zeile fest und scrollt beim Tauschen mit.
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
            rows = rows.move(key, down)
        }
    }

    private fun heightOf(range: IntRange): Int {
        val unknown = heights.values.average().takeIf { !it.isNaN() }?.toInt() ?: 0
        return range.sumOf { (heights[rows[it].key] ?: unknown) + listState.layoutInfo.mainAxisItemSpacing }
    }

    private fun draggedItem() = listState.layoutInfo.visibleItemsInfo.find { it.key == draggedKey }

    /** In Koordinaten der Liste, also inklusive Innenabstand. */
    private fun top(item: LazyListItemInfo): Float = (item.offset - listState.layoutInfo.viewportStartOffset).toFloat()
}

/** Gehört an die Liste und nicht an die Zeilen, damit das Ziehen beim Umsortieren weiterläuft. */
fun Modifier.dragToReorder(state: DayReorderState, onStart: () -> Unit, onDrop: (List<DayRow>) -> Unit): Modifier =
    pointerInput(state) {
        detectDragGesturesAfterLongPress(
            onDragStart = { if (state.start(it.y)) onStart() },
            onDrag = { change, _ ->
                change.consume()
                state.dragTo(change.position.y)
            },
            onDragEnd = { state.drop()?.let(onDrop) },
            onDragCancel = state::cancel,
        )
    }
