package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.candles
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenarioContentTest {
    private val folder = File("src/main/assets/content")
    private val scenarios = (1..SCENARIO_COUNT).map {
        parseScenario(File(folder.parentFile, scenarioPath(it)).readText())
    }

    /** Gespeicherte Trades hängen an genau diesen Kerzen. Ein roter Test heisst: neue Übung statt Änderung. */
    @Test
    fun kerzenVeroeffentlichterUebungenAendernNie() {
        val expected = mapOf(
            "uebung-01" to -575892757,
            "uebung-02" to -1753720137,
            "uebung-03" to 1142149027,
            "uebung-04" to -1714416061,
            "uebung-05" to 622910445,
            "uebung-06" to 1098960028,
            "uebung-07" to 2121319364,
            "uebung-08" to -490532225,
            "uebung-09" to -1863561573,
            "uebung-10" to 176419302,
            "uebung-11" to 1755461701,
            "uebung-12" to 634246141,
        )
        assertEquals(expected, scenarios.associate { it.id to it.path.candles().joinToString().hashCode() })
    }

    @Test
    fun jedeUebungHat140KerzenUndBeginntMit60() = scenarios.forEachIndexed { index, scenario ->
        assertEquals(index + 1, scenario.number)
        assertEquals(scenario.id, 140, scenario.path.candles().size)
        assertEquals(scenario.id, 60, scenario.start)
        scenario.path.candles().forEach {
            assertTrue(scenario.id, it.high >= maxOf(it.open, it.close) && it.low <= minOf(it.open, it.close))
            assertTrue(scenario.id, it.low > 0 && it.volume > 0)
        }
    }

    @Test
    fun aufloesungIstVollstaendig() {
        val cards = parseCards(File(folder, "cards.json").readText()).map { it.id }
        scenarios.forEach { scenario ->
            assertEquals(scenario.id, 0, scenario.trends.first().from)
            assertEquals(scenario.id, scenario.trends.sortedBy { it.from }, scenario.trends)
            assertTrue(scenario.id, scenario.solution.text.isNotBlank() && scenario.solution.title.isNotBlank())
            assertTrue(scenario.id, scenario.solution.cardIds.isNotEmpty())
            assertTrue(scenario.id, cards.containsAll(scenario.solution.cardIds))
            assertFalse(scenario.id, 'ß' in scenario.solution.text + scenario.solution.title)
            val ids = scenario.solution.drawings.map(Drawing::id)
            assertEquals(scenario.id, ids.size, ids.distinct().size)
        }
    }
}
