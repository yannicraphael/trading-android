package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.PriceSpan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Der aktuelle Kurs kommt mit hinterlegtem Schlüssel von Bitpanda, sonst von CoinGecko, die Kerzen immer von Bitstamp.
 * Fehler wie bei [MarketData].
 */
class MarketRepository(
    private val keys: ApiKeyStore,
    archive: suspend () -> CandleArchive,
    private val get: HttpGet = httpGet,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private var data: MarketData = dataFor(keys.read())
    private val bitstamp = Bitstamp(get)
    private val candles = LiveCandles(bitstamp, archive, now)

    /** Beginn des heutigen Tages und Schlusskurs davor. */
    private var previousDay: Pair<Long, Double>? = null

    private val _source = MutableStateFlow(data.source)
    val source: StateFlow<MarketSource> = _source.asStateFlow()

    private val _keyLost = MutableStateFlow(keys.status() == KeyStatus.UNREADABLE)

    /** Ein Schlüssel ist hinterlegt, aber nicht mehr lesbar. Die Kurse kommen darum von CoinGecko. */
    val keyLost: StateFlow<Boolean> = _keyLost.asStateFlow()

    suspend fun price(): LivePrice = data.price()

    suspend fun spans(since: Long): List<PriceSpan> = data.spans(since, now())

    /** Die neusten [count] Kerzen. Weniger sind es nur, wenn die Geschichte nicht weiter zurückreicht. */
    suspend fun candles(interval: LiveInterval, count: Int): PriceSeries = candles.latest(interval, count)

    /** Kerzen rund um einen vergangenen Zeitraum. */
    suspend fun candlesBetween(interval: LiveInterval, from: Long, to: Long): PriceSeries =
        candles.between(interval, from, to)

    /** Schlusskurs des Vortags (UTC). null, wenn er fehlt. */
    suspend fun previousClose(): Double? {
        val today = LiveInterval.D1.startOf(now())
        previousDay?.takeIf { it.first == today }?.let { return it.second }
        val close = bitstamp.candles(LiveInterval.D1.stepMs, limit = 2).lastOrNull { it.time < today }?.candle?.close
        if (close != null) previousDay = today to close
        return close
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
        _keyLost.value = false
        _source.value = next.source
    }

    private fun dataFor(apiKey: String?): MarketData =
        if (apiKey == null) CoinGecko(get) else BitpandaFusion(apiKey, get)
}
