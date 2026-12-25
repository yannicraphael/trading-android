package ch.privat.chartcraft.data.user

import android.content.SharedPreferences
import ch.privat.chartcraft.data.market.ChartRange
import ch.privat.chartcraft.domain.AccountKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val APPEARANCE = "appearance"
private const val CANDLE_COLORS = "candleColors"
private const val START_WITH = "startWith"
private const val KEEPS_AWAKE = "keepsAwake"
private const val START_RANGE = "startRange"
private const val SHOWS_GRID = "showsGrid"
private const val SHOWS_LOUPE = "showsLoupe"
private const val ASKS_TO_CLOSE = "asksToClose"
private const val VIBRATES = "vibrates"
private const val PLACE_TAB = "placeTab"
private const val PLACE_PAGE = "placePage"
private const val MODE = "chartMode"
private const val CHAPTER = "readingChapter"
private const val SCROLL = "readingScroll"

/** Hell, dunkel oder so, wie das Handy eingestellt ist. */
enum class Appearance { DEVICE, LIGHT, DARK }

/** Farben für steigend und fallend. Blau und Orange lassen sich auch bei einer Rot-Grün-Schwäche unterscheiden. */
enum class CandleColors { GREEN_RED, BLUE_ORANGE }

/** Was die App nach dem Öffnen zeigt. */
enum class StartWith { LAST_PLACE, OVERVIEW, CHART }

/** Alles, was man in den Einstellungen für die ganze App wählt. */
data class AppOptions(
    val appearance: Appearance = Appearance.DEVICE,
    val candleColors: CandleColors = CandleColors.GREEN_RED,
    val startWith: StartWith = StartWith.LAST_PLACE,
    /** Im Replay geht der Bildschirm nicht von selbst aus. */
    val keepsAwake: Boolean = true,
    /** Zeitraum des Live-Charts nach dem Öffnen der App. */
    val startRange: ChartRange = ChartRange.MONTH,
    val showsGrid: Boolean = true,
    /** Vergrössert beim Zeichnen die Stelle unter dem Finger. */
    val showsLoupe: Boolean = true,
    /** Eine Position schliesst erst nach dem zweiten Tipp. */
    val asksToClose: Boolean = true,
    val vibrates: Boolean = true,
)

/** Bereich und darin geöffnete Seite, beide als Text. Ohne [page] war der Bereich selbst offen. */
data class SavedPlace(val tab: String, val page: String?)

/** Zuletzt gelesenes Kapitel und wie weit es verschoben war, in Bildpunkten. */
data class Reading(val chapterId: String, val scroll: Int)

/** Einstellungen der ganzen App und der letzte Ort. Bleibt auf diesem Gerät und kommt nicht in die Sicherung. */
class AppSettings(private val preferences: SharedPreferences) {

    private val _options = MutableStateFlow(
        AppOptions(
            appearance = read(APPEARANCE, Appearance.entries) ?: Appearance.DEVICE,
            candleColors = read(CANDLE_COLORS, CandleColors.entries) ?: CandleColors.GREEN_RED,
            startWith = read(START_WITH, StartWith.entries) ?: StartWith.LAST_PLACE,
            keepsAwake = preferences.getBoolean(KEEPS_AWAKE, true),
            startRange = read(START_RANGE, ChartRange.entries) ?: ChartRange.MONTH,
            showsGrid = preferences.getBoolean(SHOWS_GRID, true),
            showsLoupe = preferences.getBoolean(SHOWS_LOUPE, true),
            asksToClose = preferences.getBoolean(ASKS_TO_CLOSE, true),
            vibrates = preferences.getBoolean(VIBRATES, true),
        ),
    )
    val options: StateFlow<AppOptions> = _options.asStateFlow()

    private val _reading = MutableStateFlow(
        preferences.getString(CHAPTER, null)?.let { Reading(it, preferences.getInt(SCROLL, 0)) },
    )
    val reading: StateFlow<Reading?> = _reading.asStateFlow()

    fun change(options: AppOptions) {
        preferences.edit()
            .putString(APPEARANCE, options.appearance.name)
            .putString(CANDLE_COLORS, options.candleColors.name)
            .putString(START_WITH, options.startWith.name)
            .putBoolean(KEEPS_AWAKE, options.keepsAwake)
            .putString(START_RANGE, options.startRange.name)
            .putBoolean(SHOWS_GRID, options.showsGrid)
            .putBoolean(SHOWS_LOUPE, options.showsLoupe)
            .putBoolean(ASKS_TO_CLOSE, options.asksToClose)
            .putBoolean(VIBRATES, options.vibrates)
            .apply()
        _options.value = options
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
