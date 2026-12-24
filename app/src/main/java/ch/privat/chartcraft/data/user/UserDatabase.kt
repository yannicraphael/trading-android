package ch.privat.chartcraft.data.user

import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import ch.privat.chartcraft.data.user.backup.BackupDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow

/**
 * Enthält nur Nutzerdaten, nie Lerninhalte. `fallbackToDestructiveMigration` ist verboten,
 * weil es bei einer fehlenden Migration alle Nutzerdaten löschen würde.
 */
@Database(
    entities = [
        CardProgress::class,
        QuizSession::class,
        QuizAnswer::class,
        SimSession::class,
        SimTrade::class,
        SimDrawing::class,
    ],
    version = 1,
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun cardProgress(): CardProgressDao
    abstract fun quiz(): QuizDao
    abstract fun simulator(): SimDao
    abstract fun backup(): BackupDao
}

@Dao
interface CardProgressDao {
    @Query("SELECT cardId FROM card_progress WHERE understood = 1")
    fun observeUnderstoodIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(progress: CardProgress)
}

/**
 * Mitgeliefertes SQLite statt jenem des Geräts: überall dieselbe Version, und eine beschädigte
 * Datei wird nicht wie beim Android-Standard automatisch gelöscht.
 */
internal fun RoomDatabase.Builder<UserDatabase>.buildUserDatabase(): UserDatabase =
    setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
