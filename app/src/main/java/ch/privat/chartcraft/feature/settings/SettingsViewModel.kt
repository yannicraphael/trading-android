package ch.privat.chartcraft.feature.settings

import android.database.SQLException
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.market.MarketException
import ch.privat.chartcraft.data.market.MarketRepository
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.data.user.AccountRepository
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.feature.demo.textRes
import java.security.GeneralSecurityException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    /** Der Schlüssel wird gerade bei Bitpanda geprüft. */
    val checkingKey: Boolean = false,
    val keyMessage: SettingsMessage? = null,
    val accountMessage: SettingsMessage? = null,
)

data class SettingsMessage(@StringRes val textRes: Int, val isError: Boolean)

class SettingsViewModel(private val market: MarketRepository, private val accounts: AccountRepository) : ViewModel() {

    val source: StateFlow<MarketSource> = market.source
    val keyLost: StateFlow<Boolean> = market.keyLost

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

    fun restartAccount() {
        viewModelScope.launch {
            val message = try {
                AccountKind.entries.forEach { accounts.restart(accounts.ledger(it).first()) }
                SettingsMessage(R.string.restart_done, isError = false)
            } catch (e: SQLException) {
                Log.e("ChartCraft", "Demokonto nicht neu gestartet", e)
                SettingsMessage(R.string.save_error, isError = true)
            }
            _state.update { it.copy(accountMessage = message) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication).container
                SettingsViewModel(container.market, container.accounts)
            }
        }
    }
}
