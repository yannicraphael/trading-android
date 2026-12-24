package ch.privat.chartcraft.data.user

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import ch.privat.chartcraft.data.user.backup.UserData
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
}
