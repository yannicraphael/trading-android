package ch.privat.chartcraft.data.user.backup

import androidx.room3.Room
import ch.privat.chartcraft.data.user.CardProgress
import ch.privat.chartcraft.data.user.DemoAccount
import ch.privat.chartcraft.data.user.DemoTrade
import ch.privat.chartcraft.data.user.QuizAnswer
import ch.privat.chartcraft.data.user.QuizSession
import ch.privat.chartcraft.data.user.SimDrawing
import ch.privat.chartcraft.data.user.SimSession
import ch.privat.chartcraft.data.user.SimTrade
import ch.privat.chartcraft.data.user.TradeSource
import ch.privat.chartcraft.data.user.UserDatabase
import ch.privat.chartcraft.data.user.buildUserDatabase
import ch.privat.chartcraft.data.user.closed
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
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
        demoAccounts = listOf(DemoAccount(1, 10_000.0, 0, 0)),
        demoTrades = listOf(
            demoTrade("t1", TradeSource.SIMULATOR).closed(95.0, ExitReason.STOP_LOSS, 9),
            demoTrade("l1", TradeSource.LIVE),
        ),
    )

    private fun demoTrade(id: String, source: TradeSource) = DemoTrade(
        id, account = 1, source, "BTC", Direction.LONG, stopLoss = 95.0, takeProfit = 110.0, quantity = 0.5,
        entry = 100.0, openedAt = 1, checkedUntil = 1, exit = null, exitReason = null, closedAt = null, updatedAt = 1,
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
        )
        notBackups.forEach { assertEquals(it, BackupProblem.NOT_A_BACKUP, problemOf(it)) }
        val newer = valid.replace("\"formatVersion\":2", "\"formatVersion\":3,\"neu\":true")
        assertEquals(BackupProblem.NEWER_APP_VERSION, problemOf(newer))
    }

    /** Sicherungen aus der Zeit vor dem Demokonto enthalten dessen Tabellen nicht. */
    @Test
    fun sicherungAusVersionEinsBleibtLesbar() {
        val old = data.copy(demoAccounts = emptyList(), demoTrades = emptyList())
        val text = encodeBackup(old, createdAt = 1).replace("\"formatVersion\":2", "\"formatVersion\":1")
        assertFalse("demo" in text)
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
