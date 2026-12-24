package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.Drawing
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenarioContentTest {
    private val folder = File("src/main/assets/content")
    private val scenarios = scenarioPaths().map { parseScenario(File(folder.parentFile, it).readText()) }

    /** Gespeicherte Trades hängen an genau diesen Kerzen. Ein roter Test heisst: neue Übung statt Änderung. */
    @Test
    fun kerzenVeroeffentlichterUebungenAendernNie() {
        val expected = mapOf(
            "bitcoin-01" to 958936272,
            "bitcoin-02" to 381523722,
            "bitcoin-03" to -791725315,
            "bitcoin-04" to -1045893338,
            "bitcoin-05" to -1760309470,
            "bitcoin-06" to 470752274,
            "bitcoin-07" to 50112006,
            "bitcoin-08" to -2128097956,
            "bitcoin-09" to -953206254,
            "bitcoin-10" to 487310458,
            "bitcoin-11" to 1044253178,
            "bitcoin-12" to -1462974517,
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
        assertEquals(expected, scenarios.associate { it.id to it.candles().joinToString().hashCode() })
    }

    @Test
    fun jedeUebungHat140KerzenUndBeginntMit60() = scenarios.forEach { scenario ->
        val kind = if (scenario.history != null) "bitcoin" else "uebung"
        assertEquals("$kind-${scenario.number.toString().padStart(2, '0')}", scenario.id)
        assertEquals(scenario.id, 140, scenario.candles().size)
        assertEquals(scenario.id, 60, scenario.start)
        scenario.candles().forEach {
            assertTrue(scenario.id, it.high >= maxOf(it.open, it.close) && it.low <= minOf(it.open, it.close))
            assertTrue(scenario.id, it.low > 0 && it.volume > 0)
        }
    }

    @Test
    fun echteKurseBeginnenBei100UndErgebenDollar() {
        val bitcoin = scenarios.mapNotNull { it.history }
        assertEquals(BITCOIN_COUNT, bitcoin.size)
        bitcoin.forEach {
            assertEquals(it.period, 100.0, it.candles().first().close, 0.0)
            assertEquals(it.period, it.lastDollars, it.candles().last().close * it.firstDollars / 100, it.firstDollars / 10_000)
        }
        assertEquals("10. November 2017 bis 29. März 2018", bitcoin[1].period)
        assertEquals(6_588.18, bitcoin[1].firstDollars, 0.0)
        assertEquals(7_088.38, bitcoin[1].lastDollars, 0.0)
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
