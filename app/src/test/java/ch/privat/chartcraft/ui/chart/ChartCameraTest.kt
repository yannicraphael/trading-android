package ch.privat.chartcraft.ui.chart

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartCameraTest {
    private val end = ChartViewport(firstIndex = 40f, visibleCount = 60f)

    /** Jedes Bild kommt 16 ms nach dem vorherigen. */
    private val frames = object : MonotonicFrameClock {
        private var time = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            yield()
            time += 16_000_000
            return onFrame(time)
        }
    }

    @Test
    fun `Nach einer Fahrt ans Ende fällt auch das nächste Verschieben auf`() = runBlocking {
        val viewport = mutableStateOf(end.copy(firstIndex = 0f))
        lateinit var camera: ChartCamera
        val isBehind by derivedStateOf { camera.destination.lastIndex < 100 }
        withContext(frames) {
            camera = ChartCamera(viewport, this)
            assertTrue(isBehind)
            camera.moveTo(end, millis = 100)
            // Schon während der Fahrt zählt das Ziel.
            assertFalse(isBehind)
        }
        assertEquals(end, camera.viewport)
        assertFalse(isBehind)
        camera.jumpTo(end.copy(firstIndex = 10f))
        assertTrue(isBehind)
    }
}
