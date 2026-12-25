package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.Mistake
import ch.privat.chartcraft.domain.ResultGroup
import ch.privat.chartcraft.domain.Setup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TradeNotesTest {
    @Test
    fun eintragUeberstehtDasSpeichern() {
        val entry = JournalEntry(Setup.BREAKOUT, setOf(Mistake.MOVED_STOP, Mistake.TOO_EARLY), "Zu hastig")
        assertEquals(entry, entry.copy(text = "  Zu hastig\n").toNote("a", 5).toEntry())
        val note = entry.toNote("a", 5)
        val reordered = entry.copy(mistakes = setOf(Mistake.TOO_EARLY, Mistake.MOVED_STOP)).toNote("a", 5)
        assertEquals(note, reordered)
    }

    @Test
    fun unbekanntesAusNeuererVersionStoertNicht() {
        val entry = TradeNote("a", "NEUES_SETUP", """["TOO_LATE","NEU"]""", "x", 1).toEntry()
        assertEquals(JournalEntry(null, setOf(Mistake.TOO_LATE), "x"), entry)
        assertTrue(TradeNote("a", null, "kaputt", "", 1).toEntry().isEmpty)
    }

    @Test
    fun ergebnisseNachFehlerUndSetup() {
        val journal = mapOf(
            "a" to JournalEntry(Setup.TREND),
            "b" to JournalEntry(Setup.TREND, setOf(Mistake.TOO_EARLY, Mistake.TOO_LARGE)),
            "c" to JournalEntry(null, setOf(Mistake.TOO_EARLY)),
            "offen" to JournalEntry(Setup.CANDLE),
            "fremd" to JournalEntry(Setup.PATTERN),
        )
        val positions = listOf(
            position("a").closed(130.0, ExitReason.TAKE_PROFIT, 2),
            position("b").closed(90.0, ExitReason.STOP_LOSS, 3),
            position("c").closed(80.0, ExitReason.STOP_LOSS, 4),
            position("ohne").closed(50.0, ExitReason.STOP_LOSS, 5),
            position("offen"),
        )
        val account = Account("LIVE-1", AccountKind.LIVE, 1, Currency.CHF, 10_000.0, 0, 0)
        val ledger = Ledger(account, positions = positions, journal = journal)
        assertEquals(listOf(ResultGroup(Setup.TREND, 2, 20.0)), ledger.setups)
        val expected = listOf(ResultGroup(Mistake.TOO_EARLY, 2, -30.0), ResultGroup(Mistake.TOO_LARGE, 1, -10.0))
        assertEquals(expected, ledger.mistakes)
    }

    private fun position(id: String) = Position(
        id, "LIVE-1", replayId = null, BITCOIN, Direction.LONG, quantity = 1.0, entry = 100.0, leverage = 1,
        margin = 100.0, feeRate = 0.0, liquidationPrice = null, stopLoss = null, takeProfit = null, openedAt = 1,
        checkedUntil = 1, exit = null, exitReason = null, ambiguous = false, closedAt = null, updatedAt = 1,
    )
}
