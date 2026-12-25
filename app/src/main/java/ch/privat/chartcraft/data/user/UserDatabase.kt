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
        Account::class,
        AccountDeposit::class,
        ReplaySession::class,
        TradeOrder::class,
        Position::class,
        SavedDrawing::class,
        TradeNote::class,
        PriceAlert::class,
    ],
    version = 9,
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun simulator(): SimDao
    abstract fun accounts(): AccountDao
    abstract fun alerts(): AlertDao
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
 * Version 3 trennt Live und Replay und ergänzt Hebel, Aufträge, Einzahlungen, Replays und Zeichnungen. Dieselbe Regel
 * gilt beim Einlesen alter Sicherungen, siehe `LegacyBackup.kt`.
 */
internal val SEPARATE_ACCOUNTS = object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `account` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `number` " +
                "INTEGER NOT NULL, `currency` TEXT NOT NULL, `startBalance` REAL NOT NULL, `openedAt` INTEGER " +
                "NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_account_kind_number` ON `account` (`kind`, " +
                "`number`)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `account_deposit` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, " +
                "`amount` REAL NOT NULL, `at` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY " +
                "KEY(`id`), FOREIGN KEY(`accountId`) REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE " +
                "NO ACTION )",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_account_deposit_accountId` ON `account_deposit` " +
                "(`accountId`)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `replay_session` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, " +
                "`dataset` TEXT NOT NULL, `timeframe` TEXT NOT NULL, `startTime` INTEGER NOT NULL, " +
                "`currentTime` INTEGER NOT NULL, `hidden` INTEGER NOT NULL, `startedAt` INTEGER NOT NULL, " +
                "`finishedAt` INTEGER, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN " +
                "KEY(`accountId`) REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_replay_session_accountId` ON `replay_session` " +
                "(`accountId`)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `trade_order` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, " +
                "`replayId` TEXT, `market` TEXT NOT NULL, `type` TEXT NOT NULL, `direction` TEXT NOT NULL, " +
                "`quantity` REAL NOT NULL, `leverage` INTEGER NOT NULL, `reserved` REAL NOT NULL, " +
                "`triggerPrice` REAL, `stopLoss` REAL, `takeProfit` REAL, `status` TEXT NOT NULL, `placedAt` " +
                "INTEGER NOT NULL, `checkedUntil` INTEGER NOT NULL, `doneAt` INTEGER, `updatedAt` INTEGER NOT " +
                "NULL, PRIMARY KEY(`id`), FOREIGN KEY(`accountId`) REFERENCES `account`(`id`) ON UPDATE NO " +
                "ACTION ON DELETE NO ACTION , FOREIGN KEY(`replayId`) REFERENCES `replay_session`(`id`) ON " +
                "UPDATE NO ACTION ON DELETE NO ACTION )",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_trade_order_accountId_status` ON `trade_order` " +
                "(`accountId`, `status`)",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_trade_order_replayId` ON `trade_order` (`replayId`)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `position` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, " +
                "`replayId` TEXT, `market` TEXT NOT NULL, `direction` TEXT NOT NULL, `quantity` REAL NOT " +
                "NULL, `entry` REAL NOT NULL, `leverage` INTEGER NOT NULL, `margin` REAL NOT NULL, `feeRate` " +
                "REAL NOT NULL, `liquidationPrice` REAL, `stopLoss` REAL, `takeProfit` REAL, `openedAt` " +
                "INTEGER NOT NULL, `checkedUntil` INTEGER NOT NULL, `exit` REAL, `exitReason` TEXT, " +
                "`ambiguous` INTEGER NOT NULL, `closedAt` INTEGER, `updatedAt` INTEGER NOT NULL, PRIMARY " +
                "KEY(`id`), FOREIGN KEY(`accountId`) REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE " +
                "NO ACTION , FOREIGN KEY(`replayId`) REFERENCES `replay_session`(`id`) ON UPDATE NO ACTION ON " +
                "DELETE NO ACTION )",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_position_accountId_closedAt` ON `position` (`accountId`, " +
                "`closedAt`)",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_position_replayId` ON `position` (`replayId`)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `chart_drawing` (`id` TEXT NOT NULL, `replayId` TEXT, `tool` TEXT NOT " +
                "NULL, `anchorsJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN " +
                "KEY(`replayId`) REFERENCES `replay_session`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_chart_drawing_replayId` ON `chart_drawing` (`replayId`)",
        )
        // Jedes bisherige Konto wird zu zweien. Trades aus dem Simulator gehören zum Replay.
        connection.execSQL(
            "INSERT INTO `account` SELECT 'LIVE-' || `number`, 'LIVE', `number`, 'CHF', `startBalance`, " +
                "`openedAt`, `updatedAt` FROM `demo_account`",
        )
        connection.execSQL(
            "INSERT INTO `account` SELECT 'REPLAY-' || `number`, 'REPLAY', `number`, 'USD', " +
                "`startBalance`, `openedAt`, `updatedAt` FROM `demo_account`",
        )
        connection.execSQL(
            "INSERT INTO `position` SELECT t.`id`, CASE t.`source` WHEN 'LIVE' THEN 'LIVE-' ELSE " +
                "'REPLAY-' END || t.`account`, NULL, t.`market`, t.`direction`, t.`quantity`, t.`entry`, 1, " +
                "t.`quantity` * t.`entry`, 0.001, NULL, t.`stopLoss`, t.`takeProfit`, t.`openedAt`, " +
                "t.`checkedUntil`, t.`exit`, t.`exitReason`, COALESCE((SELECT s.`ambiguous` FROM `sim_trade` " +
                "s WHERE s.`id` = t.`id`), 0), t.`closedAt`, t.`updatedAt` FROM `demo_trade` t",
        )
        // Erst löschen, wenn jede Zeile angekommen ist. Ein Fehler hier lässt die alte Datenbank unverändert.
        val moved = connection.number("SELECT COUNT(*) FROM `position` p JOIN `account` a ON a.`id` = p.`accountId`")
        check(moved == connection.number("SELECT COUNT(*) FROM `demo_trade`")) { "Trades fehlen" }
        val accounts = connection.number("SELECT COUNT(*) FROM `account`")
        check(accounts == 2 * connection.number("SELECT COUNT(*) FROM `demo_account`")) { "Konten fehlen" }
        connection.execSQL("DROP TABLE `demo_trade`")
        connection.execSQL("DROP TABLE `demo_account`")
    }
}

/** Version 4 ergänzt Aussehen, Text, Sperre, Sichtbarkeit und Reihenfolge der Zeichnungen. */
private val DRAWING_STYLES = object : Migration(3, 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
        listOf(
            "`styleJson` TEXT",
            "`label` TEXT",
            "`locked` INTEGER NOT NULL DEFAULT 0",
            "`hidden` INTEGER NOT NULL DEFAULT 0",
            "`position` INTEGER NOT NULL DEFAULT 0",
        ).forEach { connection.execSQL("ALTER TABLE `chart_drawing` ADD COLUMN $it") }
    }
}

/** Version 5 ergänzt das Journal. Die bestehenden Tabellen bleiben unberührt. */
private val JOURNAL = object : Migration(4, 5) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `trade_note` (`positionId` TEXT NOT NULL, `setup` TEXT, " +
                "`mistakesJson` TEXT NOT NULL, `text` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`positionId`), FOREIGN KEY(`positionId`) REFERENCES `position`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE NO ACTION )",
        )
    }
}

/** Version 6 merkt sich, an welchen Linien das Replay anhält. */
private val REPLAY_HALT = object : Migration(5, 6) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `chart_drawing` ADD COLUMN `haltsReplay` INTEGER NOT NULL DEFAULT 0")
    }
}

/** Version 7 merkt sich das geplante Risiko und die Spanne jedes neuen Trades. Bei alten ist beides nicht bekannt. */
private val TRADE_RANGE = object : Migration(6, 7) {
    override suspend fun migrate(connection: SQLiteConnection) {
        listOf("plannedStop", "highest", "lowest").forEach {
            connection.execSQL("ALTER TABLE `position` ADD COLUMN `$it` REAL")
        }
    }
}

/**
 * Version 8 merkt sich das bezahlte Funding und den Wechselkurs. Alte Trades behalten so genau ihr Ergebnis. Kurse in
 * Franken rechnet erst [inDollars] um, denn hier ist der Wechselkurs nicht bekannt.
 */
private val FUNDING = object : Migration(7, 8) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `position` ADD COLUMN `funding` REAL NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `position` ADD COLUMN `rate` REAL")
        connection.execSQL("ALTER TABLE `trade_order` ADD COLUMN `rate` REAL")
        connection.execSQL("ALTER TABLE `chart_drawing` ADD COLUMN `inDollars` INTEGER NOT NULL DEFAULT 0")
    }
}

private fun SQLiteConnection.number(query: String): Long = prepare(query).use {
    it.step()
    it.getLong(0)
}

/**
 * Mitgeliefertes SQLite statt jenem des Geräts: überall dieselbe Version, und eine beschädigte
 * Datei wird nicht wie beim Android-Standard automatisch gelöscht.
 */
/** Version 9 ergänzt die Kursalarme. Die bestehenden Tabellen bleiben unberührt. */
private val ALERTS = object : Migration(8, 9) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `price_alert` (`id` TEXT NOT NULL, `market` TEXT NOT NULL, " +
                "`price` REAL NOT NULL, `above` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`checkedUntil` INTEGER NOT NULL, `firedAt` INTEGER, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
    }
}

internal fun RoomDatabase.Builder<UserDatabase>.buildUserDatabase(): UserDatabase =
    setDriver(BundledSQLiteDriver())
        .addMigrations(DEMO_ACCOUNT, SEPARATE_ACCOUNTS, DRAWING_STYLES, JOURNAL, REPLAY_HALT, TRADE_RANGE, FUNDING, ALERTS)
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
