package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TradeStatsTest {
    @Test
    fun rechnetAlleKennzahlenAusDenErgebnissen() {
        val stats = checkNotNull(tradeStats(1000.0, listOf(20.0, -10.0, -10.0, 30.0, 0.0)))
        assertEquals(5, stats.count)
        assertEquals(0.4, stats.hitRate, 1e-9)
        assertEquals(6.0, stats.average, 1e-9)
        assertEquals(2.5, checkNotNull(stats.profitFactor), 1e-9)
        assertEquals(20.0, stats.maxDrawdown, 1e-9)
        assertEquals(listOf(1000.0, 1020.0, 1010.0, 1000.0, 1030.0, 1030.0), stats.curve)
    }

    @Test
    fun ohneTradesOderVerlusteFehlenWerteStattFalscherZahlen() {
        assertNull(tradeStats(1000.0, emptyList()))
        val onlyWins = checkNotNull(tradeStats(1000.0, listOf(1.0)))
        assertNull(onlyWins.profitFactor)
        assertEquals(0.0, onlyWins.maxDrawdown, 0.0)
    }

    /** Verliert schon der erste Trade, zählt der Rückgang ab dem Startbetrag. */
    @Test
    fun rueckgangZaehltAbDemStart() {
        assertEquals(20.0, checkNotNull(tradeStats(1000.0, listOf(-10.0, -10.0))).maxDrawdown, 1e-9)
    }
}
