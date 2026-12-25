package ch.privat.chartcraft.data.user

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SimDao {
    @Insert
    suspend fun addSession(session: SimSession)

    @Update
    suspend fun updateSession(session: SimSession)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveTrade(trade: SimTrade)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveBooking(position: Position)

    @Insert
    suspend fun addDrawing(drawing: SimDrawing)

    @Query("DELETE FROM sim_drawing WHERE id = :id")
    suspend fun removeDrawing(id: String)

    /** Der Stand der Kerzen, der Trade und seine Buchung im Replay-Konto gehören zusammen: ganz oder gar nicht. */
    @Transaction
    suspend fun saveStep(session: SimSession, trade: SimTrade?, booking: Position?) {
        updateSession(session)
        if (trade != null) saveTrade(trade)
        if (booking != null) saveBooking(booking)
    }

    @Query("SELECT COUNT(*) FROM sim_session WHERE scenarioId = :scenarioId")
    suspend fun sessionCount(scenarioId: String): Int

    @Query("SELECT * FROM sim_drawing WHERE sessionId = :sessionId ORDER BY updatedAt")
    suspend fun drawings(sessionId: String): List<SimDrawing>

    @Query("SELECT * FROM sim_session ORDER BY startedAt")
    fun observeSessions(): Flow<List<SimSession>>

    @Query("SELECT * FROM sim_trade ORDER BY decisionIndex")
    fun observeTrades(): Flow<List<SimTrade>>
}
