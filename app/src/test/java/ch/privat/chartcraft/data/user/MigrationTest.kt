package ch.privat.chartcraft.data.user

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import ch.privat.chartcraft.data.user.backup.UserData
import ch.privat.chartcraft.data.user.backup.changesFor
import ch.privat.chartcraft.data.user.backup.decodeBackup
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.Topic
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Öffnet eine Datenbank, wie sie eine alte App-Version hinterlassen hat. */
class MigrationTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content

    private fun createVersion(version: Int, file: File, rows: List<String>) {
        val schema = File("schemas/${UserDatabase::class.qualifiedName}/$version.json").readText()
        val database = Json.parseToJsonElement(schema).jsonObject.getValue("database").jsonObject
        val connection = BundledSQLiteDriver().open(file.path)
        database.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
            val indices = entity["indices"]?.jsonArray.orEmpty().map { it.jsonObject }
            (listOf(entity) + indices).forEach {
                connection.execSQL(it.text("createSql").replace("\${TABLE_NAME}", entity.text("tableName")))
            }
        }
        database.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
        rows.forEach(connection::execSQL)
        connection.execSQL("PRAGMA user_version = $version")
        connection.close()
    }

    /** Room prüft beim Öffnen zudem, ob die Tabellen danach genau dem neuen Schema entsprechen. */
    @Test
    fun updateVonVersionEinsBehaeltAlleDaten() = runBlocking {
        val file = File(folder.root, "user.db")
        createVersion(
            version = 1,
            file = file,
            rows = listOf(
                "INSERT INTO card_progress VALUES ('double-top', 1, 10)",
                "INSERT INTO quiz_session VALUES ('q1', '[\"a\"]', 1, NULL, 2)",
                "INSERT INTO quiz_answer VALUES ('a1', 'q1', 'a', 'FORMATIONS', NULL, 0, 3)",
                "INSERT INTO sim_session VALUES ('s1', 'uebung-01', 62, 0, 1, NULL, 5)",
                "INSERT INTO sim_trade VALUES " +
                    "('t1', 's1', 'LONG', 95.0, 110.0, 61, 100.0, 95.0, 'STOP_LOSS', 1, '[]', 4)",
                "INSERT INTO sim_drawing VALUES ('d1', 's1', 'TREND_LINE', '[]', 5)",
            ),
        )
        val database = Room.databaseBuilder<UserDatabase>(name = file.path).buildUserDatabase()
        val expected = UserData(
            cards = listOf(CardProgress("double-top", true, 10)),
            quizSessions = listOf(QuizSession("q1", """["a"]""", 1, null, 2)),
            quizAnswers = listOf(QuizAnswer("a1", "q1", "a", Topic.FORMATIONS, null, false, 3)),
            simSessions = listOf(SimSession("s1", "uebung-01", 62, false, 1, null, 5)),
            simTrades = listOf(
                SimTrade("t1", "s1", Direction.LONG, 95.0, 110.0, 61, 100.0, 95.0, ExitReason.STOP_LOSS, true, "[]", 4),
            ),
            simDrawings = listOf(SimDrawing("d1", "s1", "TREND_LINE", "[]", 5)),
        )
        try {
            assertEquals(expected, database.backup().readAll())
        } finally {
            database.close()
        }
    }

    private val versionTwo = listOf(
        "INSERT INTO card_progress VALUES ('double-top', 1, 10)",
        "INSERT INTO sim_session VALUES ('s1', 'uebung-01', 62, 0, 1, NULL, 5)",
        "INSERT INTO sim_trade VALUES ('t1', 's1', 'LONG', 95.0, 110.0, 61, 100.0, 95.0, 'STOP_LOSS', 1, '[]', 4)",
        "INSERT INTO demo_account VALUES (1, 10000.0, 0, 0)",
        "INSERT INTO demo_account VALUES (2, 10000.0, 50, 50)",
        "INSERT INTO demo_trade VALUES ('t1', 1, 'SIMULATOR', 'uebung-01', 'LONG', 95.0, 110.0, 20.0, 100.0, 3, 3, " +
            "95.0, 'STOP_LOSS', 4, 4)",
        "INSERT INTO demo_trade VALUES ('l1', 1, 'LIVE', 'BTC', 'SHORT', 105.0, 90.0, 0.123, 100.0, 5, 6, " +
            "90.0, 'TAKE_PROFIT', 6, 7)",
        "INSERT INTO demo_trade VALUES ('l2', 2, 'LIVE', 'BTC', 'LONG', 95.0, 110.0, 0.5, 100.0, 51, 60, " +
            "NULL, NULL, NULL, 61)",
    )

    /** Dieselben Daten, wie sie die App vor dem Umbau gesichert hat. */
    private val versionTwoBackup = """{"app":"chartcraft","formatVersion":2,"createdAt":1,"data":{
        "cards":[{"cardId":"double-top","understood":true,"updatedAt":10}],
        "simSessions":[{"id":"s1","scenarioId":"uebung-01","visibleCount":62,"isRepeat":false,"startedAt":1,
            "finishedAt":null,"updatedAt":5}],
        "simTrades":[{"id":"t1","sessionId":"s1","direction":"LONG","stopLoss":95.0,"takeProfit":110.0,
            "decisionIndex":61,"entry":100.0,"exit":95.0,"exitReason":"STOP_LOSS","ambiguous":true,
            "checkedItems":"[]","updatedAt":4}],
        "demoAccounts":[{"number":1,"startBalance":10000.0,"openedAt":0,"updatedAt":0},
            {"number":2,"startBalance":10000.0,"openedAt":50,"updatedAt":50}],
        "demoTrades":[
            {"id":"t1","account":1,"source":"SIMULATOR","market":"uebung-01","direction":"LONG","stopLoss":95.0,
             "takeProfit":110.0,"quantity":20.0,"entry":100.0,"openedAt":3,"checkedUntil":3,"exit":95.0,
             "exitReason":"STOP_LOSS","closedAt":4,"updatedAt":4},
            {"id":"l1","account":1,"source":"LIVE","market":"BTC","direction":"SHORT","stopLoss":105.0,
             "takeProfit":90.0,"quantity":0.123,"entry":100.0,"openedAt":5,"checkedUntil":6,"exit":90.0,
             "exitReason":"TAKE_PROFIT","closedAt":6,"updatedAt":7},
            {"id":"l2","account":2,"source":"LIVE","market":"BTC","direction":"LONG","stopLoss":95.0,
             "takeProfit":110.0,"quantity":0.5,"entry":100.0,"openedAt":51,"checkedUntil":60,"exit":null,
             "exitReason":null,"closedAt":null,"updatedAt":61}]}}"""

    private fun position(id: String, account: String, market: String, direction: Direction, quantity: Double) = Position(
        id, account, replayId = null, market, direction, quantity, entry = 100.0, leverage = 1, margin = quantity * 100.0,
        feeRate = 0.001, liquidationPrice = null, stopLoss = 95.0, takeProfit = 110.0, openedAt = 3, checkedUntil = 3,
        exit = null, exitReason = null, ambiguous = false, closedAt = null, updatedAt = 4,
    )

    /** M1 und B3: Update und alte Sicherung ergeben genau dieselben Zeilen. */
    @Test
    fun updateVonVersionZweiTrenntLiveUndReplay() = runBlocking {
        val file = File(folder.root, "user.db")
        createVersion(version = 2, file = file, rows = versionTwo)
        val database = Room.databaseBuilder<UserDatabase>(name = file.path).buildUserDatabase()
        try {
            val backup = database.backup()
            val data = backup.readAll()
            val expected = setOf(
                position("t1", "REPLAY-1", "uebung-01", Direction.LONG, 20.0)
                    .copy(exit = 95.0, exitReason = ExitReason.STOP_LOSS, ambiguous = true, closedAt = 4),
                position("l1", "LIVE-1", "BTC", Direction.SHORT, 0.123).copy(
                    stopLoss = 105.0, takeProfit = 90.0, openedAt = 5, checkedUntil = 6, exit = 90.0,
                    exitReason = ExitReason.TAKE_PROFIT, closedAt = 6, updatedAt = 7,
                ),
                position("l2", "LIVE-2", "BTC", Direction.LONG, 0.5)
                    .copy(openedAt = 51, checkedUntil = 60, updatedAt = 61),
            )
            assertEquals(expected, data.positions.toSet())
            assertEquals(-103.9, checkNotNull(data.positions.single { it.id == "t1" }.result), 1e-9)
            val ids = data.accounts.map { Triple(it.id, it.currency.name, it.updatedAt) }.toSet()
            val live = listOf(Triple("LIVE-1", "CHF", 0L), Triple("LIVE-2", "CHF", 50L))
            val replay = listOf(Triple("REPLAY-1", "USD", 0L), Triple("REPLAY-2", "USD", 50L))
            assertEquals((live + replay).toSet(), ids)
            assertEquals(1, data.simTrades.size)

            val old = decodeBackup(versionTwoBackup)
            assertEquals(data.positions.toSet(), old.positions.toSet())
            assertEquals(data.accounts.toSet(), old.accounts.toSet())
            assertTrue(changesFor(existing = data, incoming = old).isEmpty)
        } finally {
            database.close()
        }
    }

    /** M3 */
    @Test
    fun updateOhneDemokonto() = runBlocking {
        val file = File(folder.root, "user.db")
        createVersion(version = 2, file = file, rows = versionTwo.take(1))
        val database = Room.databaseBuilder<UserDatabase>(name = file.path).buildUserDatabase()
        try {
            assertEquals(UserData(cards = listOf(CardProgress("double-top", true, 10))), database.backup().readAll())
        } finally {
            database.close()
        }
    }

    /** Zeichnungen aus Version 3 behalten Ort und Aussehen und sind weder gesperrt noch ausgeblendet. */
    @Test
    fun updateVonVersionDreiBehaeltAlleZeichnungen() = runBlocking {
        val file = File(folder.root, "user.db")
        val anchors = """[{"time":1,"price":95.0},{"time":2,"price":99.5}]"""
        createVersion(
            version = 3,
            file = file,
            rows = listOf(
                "INSERT INTO account VALUES ('REPLAY-1', 'REPLAY', 1, 'USD', 10000.0, 0, 0)",
                "INSERT INTO replay_session VALUES ('r1', 'REPLAY-1', 'btc', 'FOUR_HOURS', 1, 2, 0, 1, NULL, 2)",
                "INSERT INTO chart_drawing VALUES ('z1', 'r1', 'TREND_LINE', '$anchors', 5)",
                "INSERT INTO chart_drawing VALUES ('z2', NULL, 'RAY', '$anchors', 6)",
            ),
        )
        val database = Room.databaseBuilder<UserDatabase>(name = file.path).buildUserDatabase()
        try {
            val data = database.backup().readAll()
            val expected = setOf(
                SavedDrawing("z1", "r1", "TREND_LINE", anchors, updatedAt = 5),
                SavedDrawing("z2", null, "RAY", anchors, updatedAt = 6),
            )
            assertEquals(expected, data.drawings.toSet())
            assertEquals(1, data.replays.size)
            assertEquals(1, data.accounts.size)
        } finally {
            database.close()
        }
    }

    /** Das Journal beginnt leer und nimmt Einträge zu alten Trades an. */
    @Test
    fun updateVonVersionVierBehaeltAlleTrades() = runBlocking {
        val file = File(folder.root, "user.db")
        val drawing = "'TREND_LINE', '[]', 5, '{}', 'Hoch', 1, 0, 2"
        createVersion(
            version = 4,
            file = file,
            rows = listOf(
                "INSERT INTO account VALUES ('LIVE-1', 'LIVE', 1, 'CHF', 10000.0, 0, 0)",
                "INSERT INTO position VALUES ('l1', 'LIVE-1', NULL, 'BTC', 'LONG', 0.5, 100.0, 1, 50.0, 0.001, NULL, " +
                    "95.0, 110.0, 3, 3, NULL, NULL, 0, NULL, 4)",
                "INSERT INTO chart_drawing VALUES ('z1', NULL, $drawing)",
            ),
        )
        val database = Room.databaseBuilder<UserDatabase>(name = file.path).buildUserDatabase()
        try {
            val note = TradeNote("l1", "BREAKOUT", """["TOO_EARLY"]""", "Zu hastig", 9)
            database.accounts().saveNote(note)
            val data = database.backup().readAll()
            assertEquals(listOf(position("l1", "LIVE-1", "BTC", Direction.LONG, 0.5)), data.positions)
            val saved = SavedDrawing("z1", null, "TREND_LINE", "[]", 5, "{}", "Hoch", locked = true, position = 2)
            assertEquals(listOf(saved), data.drawings)
            assertEquals(listOf(note), data.notes)
        } finally {
            database.close()
        }
    }

    /** An bestehenden Linien läuft das Replay weiter wie bisher. */
    @Test
    fun updateVonVersionFuenfBehaeltZeichnungenUndJournal() = runBlocking {
        val file = File(folder.root, "user.db")
        createVersion(
            version = 5,
            file = file,
            rows = listOf(
                "INSERT INTO account VALUES ('LIVE-1', 'LIVE', 1, 'CHF', 10000.0, 0, 0)",
                "INSERT INTO position VALUES ('l1', 'LIVE-1', NULL, 'BTC', 'LONG', 0.5, 100.0, 1, 50.0, 0.001, NULL, " +
                    "95.0, 110.0, 3, 3, NULL, NULL, 0, NULL, 4)",
                "INSERT INTO chart_drawing VALUES ('z1', NULL, 'TREND_LINE', '[]', 5, '{}', 'Hoch', 1, 0, 2)",
                "INSERT INTO trade_note VALUES ('l1', 'BREAKOUT', '[]', 'Notiz', 9)",
            ),
        )
        val database = Room.databaseBuilder<UserDatabase>(name = file.path).buildUserDatabase()
        try {
            val saved = SavedDrawing("z1", null, "TREND_LINE", "[]", 5, "{}", "Hoch", locked = true, position = 2)
            database.accounts().saveDrawing(saved.copy(id = "z2", haltsReplay = true))
            val data = database.backup().readAll()
            assertEquals(setOf(saved, saved.copy(id = "z2", haltsReplay = true)), data.drawings.toSet())
            assertEquals(listOf(TradeNote("l1", "BREAKOUT", "[]", "Notiz", 9)), data.notes)
            assertEquals(1, data.positions.size)
        } finally {
            database.close()
        }
    }

    /** Für alte Trades ist das geplante Risiko nicht bekannt, geraten wird es nicht. */
    @Test
    fun updateVonVersionSechsBehaeltTradesOhneSpanne() = runBlocking {
        val file = File(folder.root, "user.db")
        createVersion(
            version = 6,
            file = file,
            rows = listOf(
                "INSERT INTO account VALUES ('LIVE-1', 'LIVE', 1, 'CHF', 10000.0, 0, 0)",
                "INSERT INTO position VALUES ('l1', 'LIVE-1', NULL, 'BTC', 'LONG', 0.5, 100.0, 1, 50.0, 0.001, NULL, " +
                    "95.0, 110.0, 3, 3, NULL, NULL, 0, NULL, 4)",
                "INSERT INTO chart_drawing VALUES ('z1', NULL, 'TREND_LINE', '[]', 5, '{}', 'Hoch', 1, 0, 2, 1)",
            ),
        )
        val database = Room.databaseBuilder<UserDatabase>(name = file.path).buildUserDatabase()
        try {
            val data = database.backup().readAll()
            assertEquals(listOf(position("l1", "LIVE-1", "BTC", Direction.LONG, 0.5)), data.positions)
            assertEquals(listOf(true), data.drawings.map { it.haltsReplay })
            assertEquals(listOf(false), data.drawings.map { it.inDollars })
        } finally {
            database.close()
        }
    }

    /** Das Ergebnis alter Trades ändert sich durch das Funding nicht. */
    @Test
    fun updateVonVersionSiebenBehaeltErgebnisse() = runBlocking {
        val file = File(folder.root, "user.db")
        createVersion(
            version = 7,
            file = file,
            rows = listOf(
                "INSERT INTO account VALUES ('LIVE-1', 'LIVE', 1, 'CHF', 10000.0, 0, 0)",
                "INSERT INTO position VALUES ('l1', 'LIVE-1', NULL, 'BTC', 'LONG', 0.5, 100.0, 1, 50.0, 0.001, NULL, " +
                    "95.0, 110.0, 3, 3, 110.0, 'TAKE_PROFIT', 0, 4, 4, 95.0, 111.0, 99.0)",
            ),
        )
        val database = Room.databaseBuilder<UserDatabase>(name = file.path).buildUserDatabase()
        try {
            val trade = database.backup().readAll().positions.single()
            assertEquals(0.0, trade.funding, 0.0)
            assertTrue("Kurse bleiben in Franken", trade.isInFrancs)
            assertEquals(5 - 0.05 - 0.055, checkNotNull(trade.result), 1e-9)
            assertEquals(111.0, checkNotNull(trade.highest), 0.0)
        } finally {
            database.close()
        }
    }

    @Test
    fun updateVonVersionAchtErgaenztKursalarme() = runBlocking {
        val file = File(folder.root, "user.db")
        createVersion(
            version = 8,
            file = file,
            rows = listOf(
                "INSERT INTO account VALUES ('LIVE-1', 'LIVE', 1, 'CHF', 10000.0, 0, 0)",
                "INSERT INTO chart_drawing VALUES ('z1', NULL, 'TREND_LINE', '[]', 5, '{}', 'Hoch', 1, 0, 2, 1, 1)",
            ),
        )
        val database = Room.databaseBuilder<UserDatabase>(name = file.path).buildUserDatabase()
        try {
            val alert = PriceAlert("a1", "BTC", 50_000.0, true, createdAt = 1, checkedUntil = 1, firedAt = null, updatedAt = 1)
            database.alerts().save(alert)
            assertEquals(0, database.alerts().fire("a1", updatedAt = 9, at = 5, now = 6))
            assertEquals(1, database.alerts().fire("a1", updatedAt = 1, at = 5, now = 6))
            assertEquals("Ein Alarm meldet sich nur einmal", 0, database.alerts().fire("a1", 6, 7, 8))
            val data = database.backup().readAll()
            assertEquals(listOf(alert.copy(firedAt = 5, updatedAt = 6)), data.alerts)
            assertEquals(listOf("Hoch"), data.drawings.map { it.label })
            assertEquals(1, data.accounts.size)
        } finally {
            database.close()
        }
    }

    /** M4: Ein Trade ohne Konto lässt sich nicht übernehmen. Die alte Datenbank bleibt, wie sie war. */
    @Test
    fun gescheitertesUpdateLaesstDieAlteDatenbankStehen() {
        val file = File(folder.root, "user.db")
        val orphan = versionTwo.last().replace("'l2', 2", "'l9', 9")
        createVersion(version = 2, file = file, rows = versionTwo + "PRAGMA foreign_keys = OFF" + orphan)
        val database = Room.databaseBuilder<UserDatabase>(name = file.path).buildUserDatabase()
        assertTrue(runCatching { runBlocking { database.backup().readAll() } }.isFailure)
        database.close()
        val connection = BundledSQLiteDriver().open(file.path)
        fun number(query: String) = connection.prepare(query).use {
            it.step()
            it.getLong(0)
        }
        assertEquals(2L, number("PRAGMA user_version"))
        assertEquals(4L, number("SELECT COUNT(*) FROM demo_trade"))
        assertEquals(2L, number("SELECT COUNT(*) FROM demo_account"))
        assertEquals(0L, number("SELECT COUNT(*) FROM sqlite_master WHERE name = 'position'"))
        connection.close()
    }
}
