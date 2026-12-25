package ch.privat.chartcraft.data.user.backup

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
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

    @Query("SELECT * FROM account")
    suspend fun accounts(): List<Account>

    @Query("SELECT * FROM account_deposit")
    suspend fun deposits(): List<AccountDeposit>

    @Query("SELECT * FROM replay_session")
    suspend fun replays(): List<ReplaySession>

    @Query("SELECT * FROM trade_order")
    suspend fun orders(): List<TradeOrder>

    @Query("SELECT * FROM position")
    suspend fun positions(): List<Position>

    @Query("SELECT * FROM chart_drawing")
    suspend fun drawings(): List<SavedDrawing>

    @Query("SELECT * FROM trade_note")
    suspend fun notes(): List<TradeNote>

    @Query("SELECT * FROM price_alert")
    suspend fun alerts(): List<PriceAlert>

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
    suspend fun addAccounts(rows: List<Account>)

    @Insert
    suspend fun addDeposits(rows: List<AccountDeposit>)

    @Insert
    suspend fun addReplays(rows: List<ReplaySession>)

    @Insert
    suspend fun addOrders(rows: List<TradeOrder>)

    @Insert
    suspend fun addPositions(rows: List<Position>)

    @Insert
    suspend fun addDrawings(rows: List<SavedDrawing>)

    @Insert
    suspend fun addNotes(rows: List<TradeNote>)

    @Insert
    suspend fun addAlerts(rows: List<PriceAlert>)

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
    suspend fun updateAccounts(rows: List<Account>)

    @Update
    suspend fun updateDeposits(rows: List<AccountDeposit>)

    @Update
    suspend fun updateReplays(rows: List<ReplaySession>)

    @Update
    suspend fun updateOrders(rows: List<TradeOrder>)

    @Update
    suspend fun updatePositions(rows: List<Position>)

    @Update
    suspend fun updateDrawings(rows: List<SavedDrawing>)

    @Update
    suspend fun updateNotes(rows: List<TradeNote>)

    @Update
    suspend fun updateAlerts(rows: List<PriceAlert>)

    /** Alle Tabellen vom selben Zeitpunkt. */
    @Transaction
    suspend fun readAll() = UserData(
        cards = cards(),
        quizSessions = quizSessions(),
        quizAnswers = quizAnswers(),
        simSessions = simSessions(),
        simTrades = simTrades(),
        simDrawings = simDrawings(),
        accounts = accounts(),
        deposits = deposits(),
        replays = replays(),
        orders = orders(),
        positions = positions(),
        drawings = drawings(),
        notes = notes(),
        alerts = alerts(),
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
        // Konten und Replays vor allem, was auf sie verweist.
        addAccounts(changes.accounts.added)
        updateAccounts(changes.accounts.updated)
        addDeposits(changes.deposits.added)
        updateDeposits(changes.deposits.updated)
        addReplays(changes.replays.added)
        updateReplays(changes.replays.updated)
        addOrders(changes.orders.added)
        updateOrders(changes.orders.updated)
        addPositions(changes.positions.added)
        updatePositions(changes.positions.updated)
        addDrawings(changes.drawings.added)
        updateDrawings(changes.drawings.updated)
        addNotes(changes.notes.added)
        updateNotes(changes.notes.updated)
        addAlerts(changes.alerts.added)
        updateAlerts(changes.alerts.updated)
    }
}
