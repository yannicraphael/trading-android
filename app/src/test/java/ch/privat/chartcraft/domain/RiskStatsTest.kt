package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RiskStatsTest {
    @Test
    fun zaehltVerlierer_dieGutImPlusLagen() {
        val stats = checkNotNull(
            riskStats(
                listOf(
                    RiskResult(result = 2.0, best = 2.5, worst = -0.4),
                    RiskResult(result = 1.0, best = 1.2, worst = -0.8),
                    RiskResult(result = -1.0, best = 1.0, worst = -1.0),
                    RiskResult(result = -1.0, best = 0.3, worst = -1.0),
                ),
            ),
        )
        assertEquals(0.25, stats.average, 1e-9)
        assertEquals(2, stats.losers)
        assertEquals(1, stats.missed)
        assertEquals(-0.6, checkNotNull(stats.winnersWorst), 1e-9)
    }

    @Test
    fun ohneTradesOderGewinnerGibtEsKeinenWert() {
        assertNull(riskStats(emptyList()))
        assertNull(checkNotNull(riskStats(listOf(RiskResult(-1.0, 0.0, -1.0)))).winnersWorst)
    }
}
