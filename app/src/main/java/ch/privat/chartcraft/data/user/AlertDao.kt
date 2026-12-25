package ch.privat.chartcraft.data.user

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertDao {
    @Query("SELECT * FROM price_alert ORDER BY price DESC")
    fun observe(): Flow<List<PriceAlert>>

    @Query("SELECT * FROM price_alert WHERE firedAt IS NULL")
    suspend fun open(): List<PriceAlert>

    @Upsert
    suspend fun save(alert: PriceAlert)

    @Query("DELETE FROM price_alert WHERE id = :id")
    suspend fun remove(id: String)

    /**
     * Liefert 1, wenn der Alarm damit ausgelöst ist. Prüfen App und Hintergrund gleichzeitig, meldet ihn so nur eine
     * Seite. [updatedAt] schützt einen Alarm, der inzwischen geändert wurde.
     */
    @Query(
        "UPDATE price_alert SET firedAt = :at, updatedAt = :now " +
            "WHERE id = :id AND firedAt IS NULL AND updatedAt = :updatedAt",
    )
    suspend fun fire(id: String, updatedAt: Long, at: Long, now: Long): Int

    @Query("UPDATE price_alert SET checkedUntil = :until WHERE id = :id AND firedAt IS NULL AND updatedAt = :updatedAt")
    suspend fun checked(id: String, updatedAt: Long, until: Long)
}
