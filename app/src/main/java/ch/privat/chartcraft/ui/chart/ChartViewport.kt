package ch.privat.chartcraft.ui.chart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable

private const val MIN_VISIBLE = 15f
private const val MAX_VISIBLE = 500f

/** So viele Kerzen zeigt ein Chart am Anfang höchstens. */
private const val START_VISIBLE = 200f

/** Sichtbarer Ausschnitt in Kerzen. Kommazahlen, damit Verschieben und Zoomen flüssig wirken. */
data class ChartViewport(val firstIndex: Float, val visibleCount: Float) {

    val lastIndex: Float get() = firstIndex + visibleCount

    /** Verschiebt den Ausschnitt um [candles] nach rechts, höchstens bis zum Rand der Daten. */
    fun panBy(candles: Float, total: Int): ChartViewport = copy(firstIndex = firstIndex + candles).within(total)

    /** Vergrössert um [factor]. Die Stelle [focus] (0 = links, 1 = rechts) bleibt unter den Fingern. */
    fun zoomBy(factor: Float, focus: Float, total: Int): ChartViewport {
        val count = (visibleCount / factor).coerceIn(minVisible(total), maxVisible(total))
        return ChartViewport(firstIndex + focus * (visibleCount - count), count).within(total)
    }

    /** Rückt die Kerze [index] in die Mitte. */
    fun centeredOn(index: Float, total: Int): ChartViewport = copy(firstIndex = index - visibleCount / 2).within(total)

    /** Rückt zur neuesten Kerze, die Vergrösserung bleibt. */
    fun toLatest(total: Int): ChartViewport = copy(firstIndex = total.toFloat()).within(total)

    private fun within(total: Int): ChartViewport {
        val count = visibleCount.coerceIn(minVisible(total), maxVisible(total))
        return ChartViewport(firstIndex.coerceIn(0f, (total - count).coerceAtLeast(0f)), count)
    }

    companion object {
        /** Zeigt die neuesten Kerzen, höchstens [limit]. */
        fun latest(total: Int, limit: Float = START_VISIBLE): ChartViewport {
            val count = minOf(maxVisible(total), limit)
            return ChartViewport((total - count).coerceAtLeast(0f), count)
        }

        private fun maxVisible(total: Int) = total.toFloat().coerceIn(1f, MAX_VISIBLE)
        private fun minVisible(total: Int) = minOf(MIN_VISIBLE, maxVisible(total))
    }
}

internal val ViewportSaver = listSaver<MutableState<ChartViewport>, Float>(
    save = { listOf(it.value.firstIndex, it.value.visibleCount) },
    restore = { (first, count) -> mutableStateOf(ChartViewport(first, count)) },
)

/** Beginnt bei neuem [key] wieder mit dem ganzen Chart. */
@Composable
fun rememberChartViewport(total: Int, key: Any): MutableState<ChartViewport> =
    rememberSaveable(key, total, saver = ViewportSaver) { mutableStateOf(ChartViewport.latest(total)) }
