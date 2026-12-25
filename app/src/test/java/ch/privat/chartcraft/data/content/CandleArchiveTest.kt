package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.Candle
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PUBLISHED = 30_630
private const val PUBLISHED_HASH = -2_059_680_357

class CandleArchiveTest {
    private val archive = parseCandleArchive(File("src/main/assets", BITCOIN_4H_PATH).readText())

    /** Gespeicherte Replays hängen an genau diesen Kerzen. Neue Kerzen dürfen nur am Ende dazukommen. */
    @Test
    fun veroeffentlichteKerzenAendernNie() {
        assertEquals(PUBLISHED_HASH, archive.candles.take(PUBLISHED).hashCode())
    }

    @Test
    fun zeitachsePasstZuDenKerzen() {
        assertEquals(1_356_998_400_000, archive.openTime(0)) // 1.1.2013, 00:00 UTC
        assertEquals(4 * 3_600_000L, archive.stepMs)
        assertEquals(1_798_056_000_000, archive.openTime(PUBLISHED - 1)) // 23.12.2026, 20:00 UTC
        assertEquals(Candle(47026.81, 47300.00, 46799.32, 47013.31, 12440), archive.candles[PUBLISHED - 1])
    }

    @Test
    fun jedeKerzeIstInSichStimmig() {
        archive.candles.forEachIndexed { index, candle ->
            val body = listOf(candle.open, candle.close)
            assertTrue("$index $candle", candle.low > 0 && candle.low <= body.min() && body.max() <= candle.high)
            assertTrue("$index $candle", candle.volume >= 0)
        }
    }

    @Test
    fun beschaedigteDateienWerdenErkannt() {
        listOf("", "1000", "1000,60\n1,2,3,4", "1000,60\n1,2,x,4,5", "a,b").forEach {
            assertThrows(it, IllegalArgumentException::class.java) { parseCandleArchive(it) }
        }
    }
}
