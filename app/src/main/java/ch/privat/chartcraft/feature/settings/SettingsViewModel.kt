package ch.privat.chartcraft.feature.settings

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.books.BookFiles
import ch.privat.chartcraft.data.content.Book
import ch.privat.chartcraft.data.market.MarketException
import ch.privat.chartcraft.data.market.MarketRepository
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.data.user.AccountSettings
import ch.privat.chartcraft.data.user.AppOptions
import ch.privat.chartcraft.data.user.AppSettings
import ch.privat.chartcraft.data.user.TradeDefaults
import ch.privat.chartcraft.feature.trade.textRes
import java.security.GeneralSecurityException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    /** Der Schlüssel wird gerade bei Bitpanda geprüft. */
    val checkingKey: Boolean = false,
    val keyMessage: SettingsMessage? = null,
    val bookMessage: SettingsMessage? = null,
)

data class SettingsMessage(@StringRes val textRes: Int, val isError: Boolean)

class SettingsViewModel(
    private val market: MarketRepository,
    private val books: BookFiles,
    private val settings: AppSettings,
    private val accountSettings: AccountSettings,
) : ViewModel() {

    val options: StateFlow<AppOptions> = settings.options
    val defaults: StateFlow<TradeDefaults> = accountSettings.defaults

    fun setOptions(value: AppOptions) = settings.change(value)

    fun setDefaults(value: TradeDefaults) = accountSettings.setDefaults(value)

    val source: StateFlow<MarketSource> = market.source
    val keyLost: StateFlow<Boolean> = market.keyLost
    val connectedBooks: StateFlow<Set<Book>> = books.connected

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    /** Der Schlüssel steht nie im Zustand und nie im Protokoll. */
    fun saveKey(text: String) {
        val apiKey = text.trim()
        if (_state.value.checkingKey) return
        // Ein Zeilenumbruch oder Sonderzeichen wäre in der Anfrage ungültig.
        if (apiKey.isEmpty() || apiKey.any { it !in '!'..'~' }) {
            _state.update { it.copy(keyMessage = SettingsMessage(R.string.key_invalid, isError = true)) }
            return
        }
        _state.update { it.copy(checkingKey = true, keyMessage = null) }
        viewModelScope.launch {
            val message = try {
                market.useBitpanda(apiKey)
                SettingsMessage(R.string.key_saved, isError = false)
            } catch (e: MarketException) {
                SettingsMessage(e.problem.textRes, isError = true)
            } catch (_: GeneralSecurityException) {
                SettingsMessage(R.string.key_not_stored, isError = true)
            }
            _state.update { it.copy(checkingKey = false, keyMessage = message) }
        }
    }

    fun removeKey() {
        market.removeKey()
        _state.update { it.copy(keyMessage = SettingsMessage(R.string.key_removed, isError = false)) }
    }

    fun connectBook(book: Book, uri: Uri) {
        viewModelScope.launch {
            val isConnected = books.connect(book, uri)
            showBookMessage(if (isConnected) R.string.pdf_connected else R.string.pdf_unreadable, isError = !isConnected)
        }
    }

    fun disconnectBook(book: Book) {
        books.disconnect(book)
        showBookMessage(R.string.pdf_removed, isError = false)
    }

    fun showNoFilePicker() = showBookMessage(R.string.backup_no_picker, isError = true)

    private fun showBookMessage(@StringRes textRes: Int, isError: Boolean) =
        _state.update { it.copy(bookMessage = SettingsMessage(textRes, isError)) }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication).container
                SettingsViewModel(container.market, container.books, container.appSettings, container.accountSettings)
            }
        }
    }
}
