package ch.privat.chartcraft.data.user

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    /** Besteht das Konto schon, bleibt es unverändert. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addAccount(account: Account)

    @Insert
    suspend fun addDeposit(deposit: AccountDeposit)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addReplay(replay: ReplaySession)

    @Update
    suspend fun updateReplay(replay: ReplaySession)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addOrders(orders: List<TradeOrder>)

    @Update
    suspend fun updateOrders(orders: List<TradeOrder>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addPositions(positions: List<Position>)

    @Update
    suspend fun updatePositions(positions: List<Position>)

    @Upsert
    suspend fun saveDrawing(drawing: SavedDrawing)

    @Query("DELETE FROM chart_drawing WHERE id = :id")
    suspend fun removeDrawing(id: String)

    @Upsert
    suspend fun saveNote(note: TradeNote)

    @Query("SELECT * FROM account ORDER BY number")
    fun observeAccounts(): Flow<List<Account>>

    @Query("SELECT * FROM account_deposit ORDER BY at")
    fun observeDeposits(): Flow<List<AccountDeposit>>

    @Query("SELECT * FROM trade_order ORDER BY placedAt")
    fun observeOrders(): Flow<List<TradeOrder>>

    @Query("SELECT * FROM position ORDER BY openedAt")
    fun observePositions(): Flow<List<Position>>

    @Query("SELECT * FROM trade_note")
    fun observeNotes(): Flow<List<TradeNote>>

    @Query("SELECT * FROM position WHERE id = :id")
    suspend fun position(id: String): Position?

    /** Das zuletzt benutzte Replay eines Kontos, solange es nicht beendet ist. */
    @Query(
        "SELECT * FROM replay_session WHERE accountId = :accountId AND finishedAt IS NULL " +
            "ORDER BY updatedAt DESC LIMIT 1",
    )
    suspend fun openReplay(accountId: String): ReplaySession?

    @Query("SELECT * FROM chart_drawing WHERE replayId IS :replayId ORDER BY position, updatedAt")
    suspend fun drawings(replayId: String?): List<SavedDrawing>

    /** Das Konto wird erst mit der ersten Buchung angelegt. */
    @Transaction
    suspend fun deposit(account: Account, deposit: AccountDeposit) {
        addAccount(account)
        addDeposit(deposit)
    }

    /** Eine Kerze im Replay und alles, was sie auslöst, gehören zusammen: ganz oder gar nicht. */
    @Transaction
    suspend fun save(account: Account, replay: ReplaySession?, orders: List<TradeOrder>, positions: List<Position>) {
        addAccount(account)
        if (replay != null) {
            addReplay(replay)
            updateReplay(replay)
        }
        // Neue Zeilen kommen dazu, bestehende werden danach aktualisiert.
        addOrders(orders)
        updateOrders(orders)
        addPositions(positions)
        updatePositions(positions)
    }

    @Transaction
    suspend fun switchReplay(
        account: Account,
        previous: ReplaySession?,
        next: ReplaySession,
        orders: List<TradeOrder>,
        positions: List<Position>,
    ) {
        save(account, previous, orders, positions)
        addReplay(next)
    }
}
