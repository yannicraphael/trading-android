package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PointFigureTest {
    @Test
    fun drehtErstNachDreiKaestchen() {
        val closes = listOf(100.0, 104.0, 102.0, 105.5, 102.0, 101.0, 103.9, 104.0)
        val columns = pointAndFigure(closes, box = 1.0, reversal = 3)
        assertEquals(
            listOf(FigureColumn(true, 100, 105), FigureColumn(false, 101, 104), FigureColumn(true, 102, 104)),
            columns,
        )
    }

    @Test
    fun beginntAuchFallend() {
        val columns = pointAndFigure(listOf(100.0, 97.0, 96.2, 95.0), box = 1.0, reversal = 3)
        assertEquals(listOf(FigureColumn(false, 95, 100)), columns)
    }

    @Test
    fun ohneKurseKeineSaeulen() = assertEquals(emptyList<FigureColumn>(), pointAndFigure(emptyList(), 1.0, 3))
}
