package ch.privat.chartcraft.data.user.backup

import androidx.room3.Room
import ch.privat.chartcraft.data.user.Account
import ch.privat.chartcraft.data.user.AccountDeposit
import ch.privat.chartcraft.data.user.CardProgress
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.PriceAlert
import ch.privat.chartcraft.data.user.QuizAnswer
import ch.privat.chartcraft.data.user.QuizSession
import ch.privat.chartcraft.data.user.ReplaySession
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.SimDrawing
import ch.privat.chartcraft.data.user.SimSession
import ch.privat.chartcraft.data.user.SimTrade
import ch.privat.chartcraft.data.user.TradeNote
import ch.privat.chartcraft.data.user.TradeOrder
import ch.privat.chartcraft.data.user.UserDatabase
import ch.privat.chartcraft.data.user.buildUserDatabase
import ch.privat.chartcraft.data.user.closed
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.OrderStatus
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.Topic
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Erfundene Daten in allen Tabellen, mit und ohne leere Felder. */
    private val data = UserData(
        cards = listOf(CardProgress("double-top", true, 10), CardProgress("fakeout", false, 20)),
        quizSessions = listOf(QuizSession("q1", """["a","b"]""", 1, 2, 2), QuizSession("q2", "[]", 3, null, 3)),
        quizAnswers = listOf(
            QuizAnswer("a1", "q1", "a", Topic.FORMATIONS, "x", true, 1),
            QuizAnswer("a2", "q1", "b", Topic.ELLIOTT, null, false, 2),
        ),
        simSessions = listOf(SimSession("s1", "scenario-04", 62, false, 1, null, 5)),
        simTrades = listOf(
            SimTrade("t1", "s1", Direction.LONG, 95.0, 110.7, 61, 100.0, 95.0, ExitReason.STOP_LOSS, true, "[]", 4),
            SimTrade("t2", "s1", Direction.SHORT, 105.0, 90.0, 62, null, null, null, false, "[]", 5),
        ),
        simDrawings = listOf(SimDrawing("d1", "s1", "TREND_LINE", "[]", 5)),
        accounts = listOf(
            Account("LIVE-1", AccountKind.LIVE, 1, Currency.CHF, 10_000.0, 0, 0),
            Account("REPLAY-1", AccountKind.REPLAY, 1, Currency.USD, 10_000.0, 0, 0),
        ),
        deposits = listOf(AccountDeposit("e1", "LIVE-1", 500.0, 3, 3)),
        replays = listOf(ReplaySession("r1", "REPLAY-1", "btcusd-4h", "4h", 100, 200, true, 1, null, 2)),
        orders = listOf(
            TradeOrder(
                "o1", "REPLAY-1", "r1", "BTC", OrderType.LIMIT, Direction.LONG, 0.5, 10, 5.05, 100.0, null, null,
                OrderStatus.PENDING, placedAt = 1, checkedUntil = 1, doneAt = null, updatedAt = 1,
            ),
        ),
        positions = listOf(
            position("t1", "REPLAY-1").closed(95.0, ExitReason.STOP_LOSS, 9),
            position("l1", "LIVE-1").copy(leverage = 25, liquidationPrice = 96.5, stopLoss = null),
            position("p1", "REPLAY-1").copy(replayId = "r1", plannedStop = 95.0, highest = 108.0, lowest = 97.0),
        ),
        drawings = listOf(
            SavedDrawing(
                "z1", "r1", "TREND_LINE", "[]", 5, "{}", "Hoch", locked = true, hidden = true, position = 2,
                haltsReplay = true,
            ),
            SavedDrawing("z2", null, "ZONE", "[]", 5),
        ),
        notes = listOf(
            TradeNote("t1", "BREAKOUT", """["TOO_EARLY"]""", "Erste Kerze", 7),
            TradeNote("p1", null, "[]", "", 8),
        ),
        alerts = listOf(
            PriceAlert("a1", "BTC", 50_000.0, above = true, createdAt = 1, checkedUntil = 2, firedAt = null, updatedAt = 1),
            PriceAlert("a2", "BTC", 40_000.0, above = false, createdAt = 1, checkedUntil = 2, firedAt = 3, updatedAt = 3),
        ),
    )

    private fun position(id: String, account: String) = Position(
        id, account, replayId = null, "BTC", Direction.LONG, quantity = 0.5, entry = 100.0, leverage = 1, margin = 50.0,
        feeRate = 0.001, liquidationPrice = null, stopLoss = 95.0, takeProfit = 110.0, openedAt = 1, checkedUntil = 1,
        exit = null, exitReason = null, ambiguous = false, closedAt = null, updatedAt = 1,
    )

    @Test
    fun sicherungStelltAlleDatenAufEinemNeuenGeraetWiederHer() {
        val file = File(folder.root, "sicherung.json")
        withDatabase("alt.db") { dao ->
            dao.merge(data)
            BackupRepository(dao).export(file::outputStream, file::inputStream)
        }
        withDatabase("neu.db") { dao ->
            val repository = BackupRepository(dao)
            repository.import(repository.read(file::inputStream))
            assertEquals(data, dao.readAll())
        }
    }

    @Test
    fun doppelterImportAendertNichts() = withDatabase("user.db") { dao ->
        dao.merge(data)
        assertTrue(BackupRepository(dao).preview(data).isEmpty)
        dao.merge(data)
        assertEquals(data, dao.readAll())
    }

    @Test
    fun importErgaenztUndDerNeuereStandGewinnt() = withDatabase("user.db") { dao ->
        dao.merge(data)
        val incoming = UserData(
            cards = listOf(
                CardProgress("double-top", false, 9),
                CardProgress("fakeout", true, 21),
                CardProgress("rectangle", true, 1),
            ),
        )
        val preview = BackupRepository(dao).preview(incoming).cards
        assertEquals(3 to 2, preview.total to preview.count)
        dao.merge(incoming)
        val expected = listOf(
            CardProgress("double-top", true, 10),
            CardProgress("fakeout", true, 21),
            CardProgress("rectangle", true, 1),
        )
        assertEquals(expected, dao.cards().sortedBy { it.cardId })
        assertEquals(data.quizAnswers, dao.quizAnswers())
    }

    @Test
    fun durchgangMitAntwortenLaesstSichAktualisieren() = withDatabase("user.db") { dao ->
        dao.merge(data)
        val finished = data.quizSessions.last().copy(finishedAt = 9, updatedAt = 9)
        val again = QuizAnswer("anders", "q1", "a", Topic.FORMATIONS, "y", false, 8)
        dao.merge(UserData(quizSessions = data.quizSessions.take(1) + finished, quizAnswers = listOf(again)))
        assertEquals(finished, dao.quizSessions().single { it.id == "q2" })
        assertEquals(data.quizAnswers, dao.quizAnswers())
    }

    @Test
    fun gescheiterterImportAendertNichts() = withDatabase("user.db") { dao ->
        dao.merge(data)
        // Die Antwort verweist auf einen Durchgang, den es nicht gibt. Die Karte davor wäre gültig.
        val broken = UserData(
            cards = listOf(CardProgress("rectangle", true, 1)),
            quizAnswers = listOf(QuizAnswer("a9", "fehlt", "a", Topic.FORMATIONS, null, false, 1)),
        )
        assertTrue(runCatching { dao.merge(broken) }.isFailure)
        assertEquals(data, dao.readAll())
    }

    @Test
    fun ungueltigeDateienWerdenErkannt() {
        val valid = encodeBackup(data, createdAt = 1)
        assertEquals(data, decodeBackup(valid))
        val orphan = encodeBackup(UserData(quizAnswers = data.quizAnswers), createdAt = 1)
        val duplicate = encodeBackup(UserData(cards = data.cards + data.cards), createdAt = 1)
        val notBackups = listOf(
            "", "Hallo", "[]", "{}", """{"app":[],"formatVersion":1}""", valid.dropLast(20),
            valid.replace("chartcraft", "andere-app"), valid.replace("\"understood\"", "\"x\""), orphan, duplicate,
            encodeBackup(UserData(positions = data.positions), 1),
            encodeBackup(data.copy(replays = emptyList()), 1),
            encodeBackup(UserData(notes = data.notes), 1),
            encodeBackup(UserData(accounts = data.accounts.map { it.copy(number = 7) }), 1),
        )
        notBackups.forEach { assertEquals(it, BackupProblem.NOT_A_BACKUP, problemOf(it)) }
        val newer = valid.replace("\"formatVersion\":9", "\"formatVersion\":10,\"neu\":true")
        assertEquals(BackupProblem.NEWER_APP_VERSION, problemOf(newer))
    }

    /** Sicherungen aus der Zeit vor dem Demokonto enthalten dessen Tabellen nicht. */
    @Test
    fun sicherungAusVersionEinsBleibtLesbar() {
        val old = UserData(
            data.cards, data.quizSessions, data.quizAnswers, data.simSessions, data.simTrades, data.simDrawings,
        )
        val text = encodeBackup(old, createdAt = 1).replace("\"formatVersion\":9", "\"formatVersion\":1")
        assertFalse("accounts" in text)
        assertEquals(old, decodeBackup(text))
    }

    @Test
    fun sicherungAusVersionDreiBleibtLesbar() {
        val old = UserData(drawings = listOf(SavedDrawing("z2", null, "ZONE", "[]", 5)))
        val text = encodeBackup(old, createdAt = 1).replace("\"formatVersion\":9", "\"formatVersion\":3")
        assertFalse("locked" in text)
        assertEquals(old, decodeBackup(text))
    }

    @Test
    fun unvollstaendigGeschriebeneSicherungWirdBemerkt() = withDatabase("user.db") { dao ->
        val written = ByteArrayOutputStream()
        val result = runCatching {
            BackupRepository(dao).export({ written }, { written.toByteArray().dropLast(1).toByteArray().inputStream() })
        }
        assertTrue(result.exceptionOrNull() is IOException)
    }

    private fun problemOf(text: String) =
        assertThrows(text, InvalidBackupException::class.java) { decodeBackup(text) }.problem

    private fun withDatabase(name: String, block: suspend (BackupDao) -> Unit) {
        val database = Room.databaseBuilder<UserDatabase>(name = File(folder.root, name).path).buildUserDatabase()
        try {
            runBlocking { block(database.backup()) }
        } finally {
            database.close()
        }
    }
}
