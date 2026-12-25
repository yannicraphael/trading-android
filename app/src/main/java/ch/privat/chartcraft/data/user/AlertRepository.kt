package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.data.market.MarketException
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.PriceSeries
import java.util.UUID
import kotlinx.coroutines.flow.Flow

/** Nach einer kürzeren Pause genügt der aktuelle Kurs, danach zählt auch der Verlauf dazwischen. */
private const val GAP_MS = 2 * 60_000L

internal fun PriceAlert.isReachedBy(low: Double, high: Double): Boolean = if (above) high >= price else low <= price

/** Beginn der ersten Kerze, die den Alarm auslöst. Eine Kerze von vor der letzten Prüfung zählt nicht. */
internal fun PriceAlert.reachedIn(series: PriceSeries): Long? {
    fun hits(candle: Candle) = isReachedBy(candle.low, candle.high)
    return series.times.indices.firstOrNull { series.times[it] >= checkedUntil && hits(series.candles[it]) }
        ?.let(series.times::get)
}

/** [candlesSince] liefert die Kerzen ab einem Zeitpunkt und wirft bei einem Fehler [MarketException]. */
class AlertRepository(
    private val dao: AlertDao,
    private val candlesSince: suspend (Long) -> PriceSeries,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    val alerts: Flow<List<PriceAlert>> = dao.observe()

    suspend fun hasOpen(): Boolean = dao.open().isNotEmpty()

    /** [current] ist der Kurs von jetzt. Er bestimmt, ob der Alarm beim Steigen oder beim Fallen kommt. */
    suspend fun add(price: Double, current: Double) = save(newId(), price, current, createdAt = now())

    /** Ein schon ausgelöster Alarm wartet danach wieder. */
    suspend fun change(alert: PriceAlert, price: Double, current: Double) =
        save(alert.id, price, current, alert.createdAt)

    private suspend fun save(id: String, price: Double, current: Double, createdAt: Long) {
        val at = now()
        dao.save(PriceAlert(id, BITCOIN, price, above = price > current, createdAt, at, firedAt = null, updatedAt = at))
    }

    suspend fun remove(id: String) = dao.remove(id)

    /**
     * Prüft alle wartenden Alarme und liefert jene, die gerade ausgelöst haben. Mit dem aktuellen Kurs [price] geht das
     * auch ohne Verlauf, ohne ihn wirft ein Fehler beim Abruf [MarketException].
     */
    suspend fun check(price: Double? = null): List<PriceAlert> {
        val open = dao.open()
        val since = open.minOfOrNull { it.checkedUntil } ?: return emptyList()
        val at = now()
        val series = if (price != null && at - since < GAP_MS) {
            null
        } else {
            try {
                candlesSince(since)
            } catch (e: MarketException) {
                if (price == null) throw e
                null
            }
        }
        // Die laufende Kerze kommt beim nächsten Mal nochmals dran.
        val until = series?.times?.lastOrNull()
        return open.mapNotNull { alert ->
            val reachedAt = series?.let(alert::reachedIn) ?: at.takeIf { price != null && alert.isReachedBy(price, price) }
            when {
                reachedAt != null ->
                    alert.copy(firedAt = reachedAt).takeIf { dao.fire(alert.id, alert.updatedAt, reachedAt, at) == 1 }
                until != null && until > alert.checkedUntil -> {
                    dao.checked(alert.id, alert.updatedAt, until)
                    null
                }
                else -> null
            }
        }
    }
}
