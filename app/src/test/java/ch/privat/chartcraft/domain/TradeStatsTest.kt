package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TradeStatsTest {
    private fun trade(result: Double, isClean: Boolean = true) = ClosedTrade(result, fees = 0.1, isClean = isClean)

    @Test
    fun rechnetAlleKennzahlenAusDenErgebnissen() {
        val stats = checkNotNull(
            tradeStats(listOf(trade(2.0), trade(-1.0), trade(-1.0, isClean = false), trade(3.0), trade(0.0))),
        )
        assertEquals(5, stats.count)
        assertEquals(3.0, stats.sum, 1e-9)
        assertEquals(2.5, stats.sumAfterFees, 1e-9)
        assertEquals(0.4, stats.hitRate, 1e-9)
        assertEquals(0.6, stats.average, 1e-9)
        assertEquals(2.5, checkNotNull(stats.profitFactor), 1e-9)
        assertEquals(2.0, stats.maxDrawdown, 1e-9)
        assertEquals(listOf(0.0, 2.0, 1.0, 0.0, 3.0, 3.0), stats.curve)
        assertEquals(TradeGroup(4, 1.0), stats.clean)
        assertEquals(TradeGroup(1, -1.0), stats.withGaps)
    }

    @Test
    fun ohneTradesOderVerlusteFehlenWerteStattFalscherZahlen() {
        assertNull(tradeStats(emptyList()))
        val onlyWins = checkNotNull(tradeStats(listOf(trade(1.0))))
        assertNull(onlyWins.profitFactor)
        assertNull(onlyWins.withGaps)
        assertEquals(0.0, onlyWins.maxDrawdown, 0.0)
    }

    /** Verliert schon der erste Trade, zählt der Rückgang ab dem Start bei 0. */
    @Test
    fun rueckgangZaehltAbDemStart() {
        assertEquals(2.0, checkNotNull(tradeStats(listOf(trade(-1.0), trade(-1.0)))).maxDrawdown, 1e-9)
    }

    @Test
    fun gebuehrenWiegenBeiEngemStopLossSchwerer() {
        assertEquals(0.042, TradePlan(Direction.LONG, 95.0, 110.0).feesInR(entry = 100.0, exit = 110.0), 1e-9)
        assertEquals(0.21, TradePlan(Direction.LONG, 99.0, 110.0).feesInR(entry = 100.0, exit = 110.0), 1e-9)
    }
}
