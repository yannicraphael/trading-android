package ch.privat.chartcraft

import android.app.Application
import android.content.Context
import androidx.room3.Room
import ch.privat.chartcraft.data.content.ContentRepository
import ch.privat.chartcraft.data.user.ProgressRepository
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

    val content = ContentRepository(application.assets::open)
    val progress = ProgressRepository(database.cardProgress())
    val backup = BackupRepository(database.backup())
    val lastBackup = LastBackup(application.getSharedPreferences("device", Context.MODE_PRIVATE))
}
