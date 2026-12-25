package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.domain.candles
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Zum Beispiel «68-72, 97». */
private val PAGES = Regex("""\d+(-\d+)?(, \d+(-\d+)?)*""")

/** Themen, die in keinem der drei Bücher vorkommen. Alle übrigen Kapitel nennen ihre Buchseiten. */
private val OUTSIDE_BOOKS = setOf(
    "adam-eve",
    "bitcoin-dominance",
    "bump-and-run",
    "candle-bars",
    "dead-cat-bounce",
    "fib-bat-crab",
    "fib-shark-cypher",
    "halving",
    "hidden-divergence",
    "ichimoku",
    "one-two-three",
    "onchain",
    "order-book",
    "pitchfork",
    "quasimodo",
    "scams",
    "smart-money",
    "three-drives",
    "trading-hours",
    "vwap",
    "wolfe-wave",
    "wyckoff",
)

/** Prüft die mitgelieferten Regelkarten bei jedem PR. */
class CardContentTest {
    private val assets = File("src/main/assets")
    private val cards = runBlocking { ContentRepository { File(assets, it).inputStream() }.loadCards() }

    @Test
    fun jedeKarteHatEineEindeutigeId() {
        assertTrue(cards.isNotEmpty())
        assertEquals(cards.size, cards.map { it.id }.distinct().size)
        cards.forEach { card ->
            assertTrue(card.id, card.id.matches(Regex("[a-z0-9]+(-[a-z0-9]+)*")))
            assertEquals(card.id, card.checklist.size, card.checklist.map { it.id }.distinct().size)
        }
    }

    @Test
    fun jedesThemaHatDenVorgesehenenUmfang() {
        val expected = mapOf(
            Topic.BASICS to 12,
            Topic.FORMATIONS to 32,
            Topic.CANDLESTICKS to 13,
            Topic.TREND_VOLUME to 12,
            Topic.INDICATORS to 16,
            Topic.FIBONACCI to 17,
            Topic.ELLIOTT to 8,
            Topic.MARKET to 12,
            Topic.RISK to 17,
        )
        assertEquals(expected, cards.groupingBy { it.topic }.eachCount())
    }

    @Test
    fun jedeKarteIstVollstaendig() {
        cards.forEach { card ->
            assertTrue(card.id, card.checklist.size in 3..6)
            val texts = with(card) { listOf(title, summary, explanation, invalidation, commonMistake, reference) } +
                card.checklist.map { it.text }
            texts.forEach { assertTrue("${card.id}: «$it»", it.isNotBlank() && it == it.trim()) }
        }
    }

    @Test
    fun lektionenSindVollstaendig() {
        assertTrue(cards.all { it.lesson != null })
        cards.forEach { card ->
            val lesson = card.lesson ?: return@forEach
            assertTrue(card.id, lesson.sections.size >= 4)
            assertEquals(card.id, card.id in OUTSIDE_BOOKS, lesson.sources.isEmpty())
            lesson.sources.forEach { assertTrue("${card.id}: ${it.pages}", it.pages.matches(PAGES)) }
            lesson.sections.forEach { section ->
                assertTrue(card.id, section.title.isNotBlank() && section.blocks.isNotEmpty())
                section.blocks.forEach { block -> block.requireComplete("${card.id}, ${section.title}") }
            }
        }
    }

    private fun LessonBlock.requireComplete(where: String) {
        val texts = when (this) {
            is LessonBlock.Paragraph -> listOf(text)
            is LessonBlock.Points -> items.also { assertTrue(where, it.size >= 2) }
            is LessonBlock.Table -> {
                assertTrue(where, rows.isNotEmpty() && rows.all { it.size == header.size })
                header + rows.flatten()
            }
            is LessonBlock.Chart -> {
                chart.path.candles().forEach { assertTrue(where, it.low > 0) }
                listOf(caption)
            }
            is LessonBlock.Pattern -> listOf(name, text).also { assertTrue(where, candles.size in 3..8) }
        }
        texts.forEach { assertTrue("$where: «$it»", it.isNotBlank() && it == it.trim()) }
    }

    @Test
    fun texteFolgenDerSchweizerRechtschreibung() {
        assertFalse(File(assets, "content/cards.json").readText().contains('ß'))
    }

    @Test
    fun defekteDateienWerdenAbgelehnt() {
        listOf("", "{", """{"formatVersion":1}""", """{"formatVersion":2,"cards":[]}""").forEach { json ->
            assertThrows(json, IllegalArgumentException::class.java) { parseCards(json) }
        }
    }

    @Test
    fun fehlendeDateiWirdGemeldet() {
        val repository = ContentRepository { throw FileNotFoundException(it) }
        assertThrows(FileNotFoundException::class.java) { runBlocking { repository.loadCards() } }
    }
}
