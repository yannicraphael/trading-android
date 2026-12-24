package ch.privat.chartcraft.data.user.backup

import android.content.SharedPreferences

private const val KEY = "lastBackupAt"

/** Zeitpunkt der letzten Sicherung. Gehört zum Gerät und steht darum nicht in der Sicherungsdatei. */
class LastBackup(private val preferences: SharedPreferences) {
    var at: Long?
        get() = if (preferences.contains(KEY)) preferences.getLong(KEY, 0) else null
        set(value) {
            val editor = preferences.edit()
            if (value == null) editor.remove(KEY) else editor.putLong(KEY, value)
            editor.apply()
        }
}
