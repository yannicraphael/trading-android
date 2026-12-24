package ch.privat.chartcraft.data.user

import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import ch.privat.chartcraft.data.user.backup.BackupDao
import kotlinx.coroutines.Dispatchers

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
        DemoAccount::class,
        DemoTrade::class,
    ],
    version = 2,
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun simulator(): SimDao
    abstract fun demo(): DemoDao
    abstract fun backup(): BackupDao
}

/** Version 2 ergänzt die Tabellen für das Demokonto. Die bestehenden bleiben unberührt. */
private val DEMO_ACCOUNT = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `demo_account` (`number` INTEGER NOT NULL, `startBalance` REAL NOT NULL, " +
                "`openedAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`number`))",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `demo_trade` (`id` TEXT NOT NULL, `account` INTEGER NOT NULL, " +
                "`source` TEXT NOT NULL, `market` TEXT NOT NULL, `direction` TEXT NOT NULL, " +
                "`stopLoss` REAL NOT NULL, `takeProfit` REAL NOT NULL, `quantity` REAL NOT NULL, " +
                "`entry` REAL NOT NULL, `openedAt` INTEGER NOT NULL, `checkedUntil` INTEGER NOT NULL, " +
                "`exit` REAL, `exitReason` TEXT, `closedAt` INTEGER, `updatedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`), FOREIGN KEY(`account`) REFERENCES `demo_account`(`number`) " +
                "ON UPDATE NO ACTION ON DELETE NO ACTION )",
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_demo_trade_account` ON `demo_trade` (`account`)")
    }
}

/**
 * Mitgeliefertes SQLite statt jenem des Geräts: überall dieselbe Version, und eine beschädigte
 * Datei wird nicht wie beim Android-Standard automatisch gelöscht.
 */
internal fun RoomDatabase.Builder<UserDatabase>.buildUserDatabase(): UserDatabase =
    setDriver(BundledSQLiteDriver())
        .addMigrations(DEMO_ACCOUNT)
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
