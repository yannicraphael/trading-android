package ch.privat.chartcraft.data.user

import android.content.SharedPreferences
import ch.privat.chartcraft.domain.AccountKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val APPEARANCE = "appearance"
private const val START_WITH = "startWith"
private const val VIBRATES = "vibrates"
private const val PLACE_TAB = "placeTab"
private const val PLACE_PAGE = "placePage"
private const val MODE = "chartMode"
private const val CHAPTER = "readingChapter"
private const val SCROLL = "readingScroll"

/** Hell, dunkel oder so, wie das Handy eingestellt ist. */
enum class Appearance { DEVICE, LIGHT, DARK }

/** Was die App nach dem Öffnen zeigt. */
enum class StartWith { LAST_PLACE, OVERVIEW, CHART }

/** Bereich und darin geöffnete Seite, beide als Text. Ohne [page] war der Bereich selbst offen. */
data class SavedPlace(val tab: String, val page: String?)

/** Zuletzt gelesenes Kapitel und wie weit es verschoben war, in Bildpunkten. */
data class Reading(val chapterId: String, val scroll: Int)

/** Einstellungen der ganzen App und der letzte Ort. Bleibt auf diesem Gerät und kommt nicht in die Sicherung. */
class AppSettings(private val preferences: SharedPreferences) {

    private val _appearance = MutableStateFlow(read(APPEARANCE, Appearance.entries) ?: Appearance.DEVICE)
    val appearance: StateFlow<Appearance> = _appearance.asStateFlow()

    private val _startWith = MutableStateFlow(read(START_WITH, StartWith.entries) ?: StartWith.LAST_PLACE)
    val startWith: StateFlow<StartWith> = _startWith.asStateFlow()

    private val _vibrates = MutableStateFlow(preferences.getBoolean(VIBRATES, true))
    val vibrates: StateFlow<Boolean> = _vibrates.asStateFlow()

    private val _reading = MutableStateFlow(
        preferences.getString(CHAPTER, null)?.let { Reading(it, preferences.getInt(SCROLL, 0)) },
    )
    val reading: StateFlow<Reading?> = _reading.asStateFlow()

    fun setAppearance(value: Appearance) {
        preferences.edit().putString(APPEARANCE, value.name).apply()
        _appearance.value = value
    }

    fun setStartWith(value: StartWith) {
        preferences.edit().putString(START_WITH, value.name).apply()
        _startWith.value = value
    }

    fun setVibrates(value: Boolean) {
        preferences.edit().putBoolean(VIBRATES, value).apply()
        _vibrates.value = value
    }

    fun setReading(value: Reading) {
        preferences.edit().putString(CHAPTER, value.chapterId).putInt(SCROLL, value.scroll).apply()
        _reading.value = value
    }

    var place: SavedPlace?
        get() = preferences.getString(PLACE_TAB, null)?.let { SavedPlace(it, preferences.getString(PLACE_PAGE, null)) }
        set(value) = preferences.edit().putString(PLACE_TAB, value?.tab).putString(PLACE_PAGE, value?.page).apply()

    /** Live oder Replay. */
    var mode: AccountKind
        get() = read(MODE, AccountKind.entries) ?: AccountKind.LIVE
        set(value) = preferences.edit().putString(MODE, value.name).apply()

    private fun <T : Enum<T>> read(key: String, options: List<T>): T? {
        val name = preferences.getString(key, null)
        return options.find { it.name == name }
    }
}
