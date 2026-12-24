package ch.privat.chartcraft.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>

    /** [details] ist der technische Text, der sich bei Bedarf kopieren lässt. */
    data class Error(val message: UiMessage, val details: String? = null) : LoadState<Nothing>

    data class Ready<T>(val data: T) : LoadState<T>
}

/** Wandelt nur geladene Daten um, Laden und Fehler bleiben unverändert. */
inline fun <T, R> LoadState<T>.map(transform: (T) -> R): LoadState<R> = when (this) {
    LoadState.Loading -> LoadState.Loading
    is LoadState.Error -> this
    is LoadState.Ready -> LoadState.Ready(transform(data))
}

/** Text aus `strings.xml`, damit ViewModels keine festen Texte enthalten. */
data class UiMessage(@StringRes val textRes: Int, val args: List<Any> = emptyList())

@Composable
fun UiMessage.text(): String = stringResource(textRes, *args.toTypedArray())
