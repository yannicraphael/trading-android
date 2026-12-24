package ch.privat.chartcraft.data.user

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DemoDao {
    /** Besteht das Konto schon, bleibt es unverändert. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addAccount(account: DemoAccount)

    @Insert
    suspend fun addTrade(trade: DemoTrade)

    @Update
    suspend fun updateTrades(trades: List<DemoTrade>)

    @Query("SELECT * FROM demo_account ORDER BY number")
    fun observeAccounts(): Flow<List<DemoAccount>>

    @Query("SELECT * FROM demo_trade ORDER BY openedAt")
    fun observeTrades(): Flow<List<DemoTrade>>

    @Query("SELECT * FROM demo_trade WHERE id = :id")
    suspend fun trade(id: String): DemoTrade?

    /** Das Konto wird erst mit dem ersten Trade angelegt. */
    @Transaction
    suspend fun open(account: DemoAccount, trade: DemoTrade) {
        addAccount(account)
        addTrade(trade)
    }
}
