package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RiskRewardTest {
    @Test
    fun noetigeTrefferquoteJeVerhaeltnis() {
        val expected = mapOf(1.0 to "50.0", 1.5 to "40.0", 2.0 to "33.3", 3.0 to "25.0")
        expected.forEach { (riskReward, percent) ->
            assertEquals("$percent\u00A0%", NumberFormat.percent(breakEvenHitRate(riskReward)))
        }
    }
}
