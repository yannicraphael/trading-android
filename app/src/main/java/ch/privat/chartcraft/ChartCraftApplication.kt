package ch.privat.chartcraft

import android.app.Application
import android.content.Context
import androidx.room3.Room
import ch.privat.chartcraft.data.content.ContentRepository
import ch.privat.chartcraft.data.user.ProgressRepository
import ch.privat.chartcraft.data.user.QuizRepository
import ch.privat.chartcraft.data.user.QuizSettings
import ch.privat.chartcraft.data.user.SimRepository
import ch.privat.chartcraft.data.user.SimulatorSettings
import ch.privat.chartcraft.data.user.UserDatabase
import ch.privat.chartcraft.data.user.backup.BackupRepository
import ch.privat.chartcraft.data.user.backup.LastBackup
import ch.privat.chartcraft.data.user.buildUserDatabase

class ChartCraftApplication : Application() {
    val container by lazy { AppContainer(this) }
}

/** Verbindet die Bausteine der App von Hand. Jeder existiert genau einmal. */
class AppContainer(application: Application) {
    private val database = Room.databaseBuilder<UserDatabase>(application, "user.db").buildUserDatabase()

    /** Einstellungen, die zum Gerät gehören und nicht in die Sicherung kommen. */
    private val devicePreferences = application.getSharedPreferences("device", Context.MODE_PRIVATE)

    val content = ContentRepository(application.assets::open)
    val progress = ProgressRepository(database.cardProgress())
    val quiz = QuizRepository(database.quiz())
    val quizSettings = QuizSettings(devicePreferences)
    val simulator = SimRepository(database.simulator())
    val simulatorSettings = SimulatorSettings(devicePreferences)
    val backup = BackupRepository(database.backup())
    val lastBackup = LastBackup(devicePreferences)
}
