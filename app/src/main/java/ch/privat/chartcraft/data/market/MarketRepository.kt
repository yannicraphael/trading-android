package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.PriceSpan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val CANDLES_MAX_AGE_MS = 5 * 60_000L

/** Mit hinterlegtem Schlüssel kommen die Kurse von Bitpanda, sonst von CoinGecko. Fehler wie bei [MarketData]. */
class MarketRepository(
    private val keys: ApiKeyStore,
    private val get: HttpGet = httpGet,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private class Cached(val time: Long, val candles: List<Candle>)

    private var data: MarketData = dataFor(keys.read())
    private val cache = mutableMapOf<ChartRange, Cached>()

    private val _source = MutableStateFlow(data.source)
    val source: StateFlow<MarketSource> = _source.asStateFlow()

    private val _keyLost = MutableStateFlow(keys.status() == KeyStatus.UNREADABLE)

    /** Ein Schlüssel ist hinterlegt, aber nicht mehr lesbar. Die Kurse kommen darum von CoinGecko. */
    val keyLost: StateFlow<Boolean> = _keyLost.asStateFlow()

    suspend fun price(): LivePrice = data.price()

    suspend fun spans(since: Long): List<PriceSpan> = data.spans(since, now())

    /** Fragt denselben Zeitraum höchstens alle fünf Minuten neu ab. */
    suspend fun candles(range: ChartRange): List<Candle> {
        cache[range]?.takeIf { now() - it.time < CANDLES_MAX_AGE_MS }?.let { return it.candles }
        val from = data
        val candles = from.candles(range)
        // Wurde inzwischen die Quelle gewechselt, gehört die Antwort nicht mehr in den Zwischenspeicher.
        if (from === data) cache[range] = Cached(now(), candles)
        return candles
    }

    /** Speichert den Schlüssel erst, wenn Bitpanda damit einen Kurs geliefert hat. */
    suspend fun useBitpanda(apiKey: String) {
        val bitpanda = BitpandaFusion(apiKey, get)
        bitpanda.checkPair()
        bitpanda.price()
        keys.save(apiKey)
        use(bitpanda)
    }

    fun removeKey() {
        keys.remove()
        use(dataFor(null))
    }

    private fun use(next: MarketData) {
        data = next
        cache.clear()
        _keyLost.value = false
        _source.value = next.source
    }

    private fun dataFor(apiKey: String?): MarketData =
        if (apiKey == null) CoinGecko(get) else BitpandaFusion(apiKey, get)
}
