package ch.privat.chartcraft.ui.chart

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Weitere Wege springen, sonst rast der Chart nur unlesbar vorbei. */
private const val MAX_SCREENS = 2

/** Bewegt den Ausschnitt eines Charts. Jede Berührung bricht eine laufende Fahrt ab. */
@Stable
class ChartCamera(state: MutableState<ChartViewport>, private val scope: CoroutineScope) {
    var viewport by state
        private set
    private var ride: Job? = null

    /** Beobachtet, sonst bemerkte niemand, der nur das Ziel liest, dass die Fahrt zu Ende ist. */
    private var target by mutableStateOf<ChartViewport?>(null)

    /** Wo der Ausschnitt nach der laufenden Fahrt steht. */
    val destination: ChartViewport get() = target ?: viewport

    fun jumpTo(to: ChartViewport) {
        ride?.cancel()
        target = null
        viewport = to
    }

    /** Fährt in [millis] nach [to], bei grossen Entfernungen springt sie. */
    fun moveTo(to: ChartViewport, millis: Int, easing: Easing = FastOutSlowInEasing) {
        val from = viewport
        jumpTo(from)
        if (abs(to.firstIndex - from.firstIndex) > MAX_SCREENS * from.visibleCount) {
            viewport = to
            return
        }
        target = to
        ride = scope.launch {
            animate(0f, 1f, animationSpec = tween(millis, easing = easing)) { part, _ ->
                viewport = if (part == 1f) to else from.towards(to, part)
            }
            target = null
        }
    }
}

/** Zwischenstand einer Fahrt, [part] geht von 0 bis 1. */
internal fun ChartViewport.towards(to: ChartViewport, part: Float) = ChartViewport(
    firstIndex = firstIndex + (to.firstIndex - firstIndex) * part,
    visibleCount = visibleCount + (to.visibleCount - visibleCount) * part,
)
