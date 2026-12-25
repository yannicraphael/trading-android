package ch.privat.chartcraft.domain

/** Veränderung in der Währung des Kurses und als Anteil. */
data class PriceChange(val amount: Double, val share: Double)

fun priceChange(from: Double?, to: Double?): PriceChange? =
    if (from == null || to == null || from <= 0) null else PriceChange(to - from, to / from - 1)

/**
 * Trägt den Kurs [price] von [time] in die laufende Kerze ein, damit Chart und Kopf denselben Kurs zeigen. Hat inzwischen
 * eine neue Kerze begonnen, kommt sie dazu. Ein älterer Kurs ändert nichts.
 */
fun PriceSeries.withPrice(price: Double, time: Long): PriceSeries {
    val last = candles.lastOrNull() ?: return this
    val start = times.last()
    if (time < start) return this
    if (time >= start + stepMs) {
        val next = Candle(last.close, maxOf(last.close, price), minOf(last.close, price), price, 0)
        return copy(candles = candles + next, times = times + (start + (time - start) / stepMs * stepMs))
    }
    val current = last.copy(high = maxOf(last.high, price), low = minOf(last.low, price), close = price)
    return copy(candles = candles.dropLast(1) + current)
}
