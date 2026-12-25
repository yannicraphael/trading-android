package ch.privat.chartcraft

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.room3.Room
import ch.privat.chartcraft.alert.scheduleAlerts
import ch.privat.chartcraft.data.books.BookFiles
import ch.privat.chartcraft.data.content.ContentRepository
import ch.privat.chartcraft.data.market.ApiKeyStore
import ch.privat.chartcraft.data.market.MarketRepository
import ch.privat.chartcraft.data.market.MoodRepository
import ch.privat.chartcraft.data.user.AccountRepository
import ch.privat.chartcraft.data.user.AccountSettings
import ch.privat.chartcraft.data.user.AlertRepository
import ch.privat.chartcraft.data.user.AppSettings
import ch.privat.chartcraft.data.user.SimRepository
import ch.privat.chartcraft.data.user.SimulatorSettings
import ch.privat.chartcraft.data.user.UserDatabase
import ch.privat.chartcraft.data.user.backup.BackupFolder
import ch.privat.chartcraft.data.user.backup.BackupRepository
import ch.privat.chartcraft.data.user.backup.LastBackup
import ch.privat.chartcraft.data.user.buildUserDatabase

private const val STARTED_VERSION = "startedVersion"

/** Erkennt den ersten Start nach einem Update. */
class StartedVersion(private val preferences: SharedPreferences, current: Int) {
    private var same = preferences.getInt(STARTED_VERSION, 0) == current

    init {
        preferences.edit().putInt(STARTED_VERSION, current).apply()
    }

    /** Nur beim ersten Aufruf nach einem Update false, damit eine Rotation danach nichts vergisst. */
    fun isSameAsBefore(): Boolean = same.also { same = true }
}

class ChartCraftApplication : Application() {
    val container by lazy { AppContainer(this) }
}

/** Verbindet die Bausteine der App von Hand. Jeder existiert genau einmal. */
class AppContainer(application: Application) {
    private val database = Room.databaseBuilder<UserDatabase>(application, "user.db").buildUserDatabase()

    /** Einstellungen, die zum Gerät gehören und nicht in die Sicherung kommen. */
    private val devicePreferences = application.getSharedPreferences("device", Context.MODE_PRIVATE)

    val startedVersion = StartedVersion(devicePreferences, BuildConfig.VERSION_CODE)
    val appSettings = AppSettings(devicePreferences)
    val content = ContentRepository(application.assets::open)
    val simulator = SimRepository(database.simulator())
    val simulatorSettings = SimulatorSettings(devicePreferences)
    val accounts = AccountRepository(database.accounts())
    val accountSettings = AccountSettings(devicePreferences)
    val books = BookFiles(application.contentResolver, devicePreferences)
    val market = MarketRepository(ApiKeyStore(devicePreferences), content::loadBitcoin)
    val alerts = AlertRepository(database.alerts(), market::candlesSince)
    val scheduleAlerts: (Boolean) -> Unit = { isNeeded -> scheduleAlerts(application, isNeeded) }
    val mood = MoodRepository()
    val backup = BackupRepository(database.backup())
    val lastBackup = LastBackup(devicePreferences)
    val backupFolder = BackupFolder(application.contentResolver, devicePreferences)
}
