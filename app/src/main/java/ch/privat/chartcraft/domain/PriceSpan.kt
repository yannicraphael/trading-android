package ch.privat.chartcraft.domain

/** Tiefster, höchster und letzter Kurs eines Zeitabschnitts, der bei [time] beginnt. */
data class PriceSpan(val time: Long, val low: Double, val high: Double, val close: Double) {
    constructor(time: Long, price: Double) : this(time, price, price, price)

    /** Die Eröffnung ist nicht bekannt und zählt bei laufend verfolgten Kursen auch nicht. */
    fun toCandle(): Candle = Candle(open = close, high = high, low = low, close = close, volume = 0)
}
