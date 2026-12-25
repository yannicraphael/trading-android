package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.domain.KeyLevels
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.PriceSpan
import ch.privat.chartcraft.domain.highLow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val DAYS_PER_WEEK = 7

/** Alle Längen, die Bitstamp selbst anbietet. */
private val ALERT_STEPS = listOf(LiveInterval.M1, LiveInterval.M5, LiveInterval.M30, LiveInterval.H4)

/** [close] ist der Schlusskurs des Vortags. null, wenn er fehlt. */
data class PastDays(val close: Double? = null, val levels: KeyLevels = KeyLevels())

/** Wertet ganze Tageskerzen vor [today] aus. Eine lückenhafte Vorwoche zählt nicht, ihr Hoch könnte fehlen. */
internal fun pastDays(days: List<TimedCandle>, today: Long): PastDays {
    val yesterday = days.lastOrNull()?.takeIf { it.time == today - LiveInterval.D1.stepMs }?.candle
    val thisWeek = LiveInterval.W1.startOf(today)
    val week = days.filter { it.time in thisWeek - LiveInterval.W1.stepMs..<thisWeek }.map { it.candle }
    return PastDays(
        close = days.lastOrNull()?.candle?.close,
        levels = KeyLevels(
            day = listOfNotNull(yesterday).highLow(),
            week = week.takeIf { it.size == DAYS_PER_WEEK }?.highLow(),
        ),
    )
}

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

    /** Beginn des heutigen Tages und was davor war. */
    private var past: Pair<Long, PastDays>? = null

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

    /**
     * Kerzen ab [since], so fein wie in einem Abruf möglich. Sie zeigen auch einen Kurs, der nur kurz erreicht wurde.
     */
    suspend fun candlesSince(since: Long): PriceSeries {
        val passed = now() - since
        val step = ALERT_STEPS.firstOrNull { passed / it.stepMs < BITSTAMP_PAGE - 1 } ?: ALERT_STEPS.last()
        val count = (passed / step.stepMs + 2).coerceIn(2, BITSTAMP_PAGE.toLong()).toInt()
        val found = bitstamp.candles(step.stepMs, count)
        return PriceSeries(found.map { it.candle }, found.map { it.time }, step.stepMs)
    }

    /** Vortag und Vorwoche (UTC). Während eines Tages ändern sie nicht mehr. */
    suspend fun pastDays(): PastDays {
        val today = LiveInterval.D1.startOf(now())
        past?.takeIf { it.first == today }?.let { return it.second }
        val days = bitstamp.candles(LiveInterval.D1.stepMs, limit = 2 * DAYS_PER_WEEK).filter { it.time < today }
        val result = pastDays(days, today)
        if (result.close != null) past = today to result
        return result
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
