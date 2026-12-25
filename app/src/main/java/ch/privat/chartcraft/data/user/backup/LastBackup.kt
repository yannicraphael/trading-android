package ch.privat.chartcraft.data.user.backup

import android.content.SharedPreferences

private const val KEY = "lastBackupAt"
private const val REMIND_FROM = "remindOfBackupFrom"

/** So lange darf die letzte Sicherung zurückliegen, bevor die App daran erinnert. */
internal const val BACKUP_AGE_MS = 30L * 24 * 60 * 60 * 1000

/** Zeitpunkt der letzten Sicherung. Gehört zum Gerät und steht darum nicht in der Sicherungsdatei. */
class LastBackup(private val preferences: SharedPreferences) {
    var at: Long?
        get() = if (preferences.contains(KEY)) preferences.getLong(KEY, 0) else null
        set(value) {
            val editor = preferences.edit()
            if (value == null) editor.remove(KEY) else editor.putLong(KEY, value)
            editor.apply()
        }

    /** Erinnert 30 Tage nach der letzten Sicherung. Ohne Sicherung zählt die erste Abfrage, sonst das Wegwischen. */
    fun isDue(now: Long): Boolean {
        if (!preferences.contains(REMIND_FROM)) remindLater(now)
        return now - maxOf(preferences.getLong(REMIND_FROM, now), at ?: 0) >= BACKUP_AGE_MS
    }

    fun remindLater(now: Long) = preferences.edit().putLong(REMIND_FROM, now).apply()
}
