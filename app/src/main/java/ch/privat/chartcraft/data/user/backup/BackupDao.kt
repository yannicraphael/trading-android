package ch.privat.chartcraft.data.user.backup

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import ch.privat.chartcraft.data.user.CardProgress
import ch.privat.chartcraft.data.user.DemoAccount
import ch.privat.chartcraft.data.user.DemoTrade
import ch.privat.chartcraft.data.user.QuizAnswer
import ch.privat.chartcraft.data.user.QuizSession
import ch.privat.chartcraft.data.user.SimDrawing
import ch.privat.chartcraft.data.user.SimSession
import ch.privat.chartcraft.data.user.SimTrade

/** Liest und ergänzt alle Tabellen. Enthält absichtlich keinen Löschbefehl. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM card_progress")
    suspend fun cards(): List<CardProgress>

    @Query("SELECT * FROM quiz_session")
    suspend fun quizSessions(): List<QuizSession>

    @Query("SELECT * FROM quiz_answer")
    suspend fun quizAnswers(): List<QuizAnswer>

    @Query("SELECT * FROM sim_session")
    suspend fun simSessions(): List<SimSession>

    @Query("SELECT * FROM sim_trade")
    suspend fun simTrades(): List<SimTrade>

    @Query("SELECT * FROM sim_drawing")
    suspend fun simDrawings(): List<SimDrawing>

    @Query("SELECT * FROM demo_account")
    suspend fun demoAccounts(): List<DemoAccount>

    @Query("SELECT * FROM demo_trade")
    suspend fun demoTrades(): List<DemoTrade>

    @Insert
    suspend fun addCards(rows: List<CardProgress>)

    @Insert
    suspend fun addQuizSessions(rows: List<QuizSession>)

    @Insert
    suspend fun addQuizAnswers(rows: List<QuizAnswer>)

    @Insert
    suspend fun addSimSessions(rows: List<SimSession>)

    @Insert
    suspend fun addSimTrades(rows: List<SimTrade>)

    @Insert
    suspend fun addSimDrawings(rows: List<SimDrawing>)

    @Insert
    suspend fun addDemoAccounts(rows: List<DemoAccount>)

    @Insert
    suspend fun addDemoTrades(rows: List<DemoTrade>)

    @Update
    suspend fun updateCards(rows: List<CardProgress>)

    @Update
    suspend fun updateQuizSessions(rows: List<QuizSession>)

    @Update
    suspend fun updateSimSessions(rows: List<SimSession>)

    @Update
    suspend fun updateSimTrades(rows: List<SimTrade>)

    @Update
    suspend fun updateSimDrawings(rows: List<SimDrawing>)

    @Update
    suspend fun updateDemoAccounts(rows: List<DemoAccount>)

    @Update
    suspend fun updateDemoTrades(rows: List<DemoTrade>)

    /** Alle Tabellen vom selben Zeitpunkt. */
    @Transaction
    suspend fun readAll() = UserData(
        cards = cards(),
        quizSessions = quizSessions(),
        quizAnswers = quizAnswers(),
        simSessions = simSessions(),
        simTrades = simTrades(),
        simDrawings = simDrawings(),
        demoAccounts = demoAccounts(),
        demoTrades = demoTrades(),
    )

    /** Ganz oder gar nicht: Scheitert ein Schritt, bleibt alles wie vorher. */
    @Transaction
    suspend fun merge(incoming: UserData) {
        val changes = changesFor(existing = readAll(), incoming = incoming)
        // Durchgänge zuerst, weil Antworten, Trades und Zeichnungen darauf verweisen.
        addCards(changes.cards.added)
        updateCards(changes.cards.updated)
        addQuizSessions(changes.quizSessions.added)
        updateQuizSessions(changes.quizSessions.updated)
        addQuizAnswers(changes.quizAnswers.added)
        addSimSessions(changes.simSessions.added)
        updateSimSessions(changes.simSessions.updated)
        addSimTrades(changes.simTrades.added)
        updateSimTrades(changes.simTrades.updated)
        addSimDrawings(changes.simDrawings.added)
        updateSimDrawings(changes.simDrawings.updated)
        addDemoAccounts(changes.demoAccounts.added)
        updateDemoAccounts(changes.demoAccounts.updated)
        addDemoTrades(changes.demoTrades.added)
        updateDemoTrades(changes.demoTrades.updated)
    }
}
