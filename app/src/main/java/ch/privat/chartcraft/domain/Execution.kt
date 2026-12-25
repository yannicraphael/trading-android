package ch.privat.chartcraft.domain

/*
 * Eine Kerze zeigt Hoch und Tief, aber nicht, was zuerst kam. Grundsatz: Im Zweifel gilt der schlechtere Ausgang,
 * und er wird als unklar gekennzeichnet. Alle Fälle stehen in `docs/brief-redesign-v2.md`, Kapitel 4.2.
 */

/** Marken einer Position. */
data class Marks(
    val direction: Direction,
    val stopLoss: Double?,
    val takeProfit: Double?,
    val liquidation: Double?,
) {
    /** Ein Stop-Loss liegt zwischen Einstieg und Liquidation, ein Take-Profit auf der Gewinnseite. */
    fun isValidAt(entry: Double): Boolean {
        val s = direction.sign
        val stopOk = stopLoss == null ||
            ((entry - stopLoss) * s > 0 && (liquidation == null || (stopLoss - liquidation) * s > 0))
        return stopOk && (takeProfit == null || (takeProfit - entry) * s > 0)
    }
}

/**
 * Kurs, zu dem ein wartender Auftrag in dieser Kerze ausgeführt wird, oder null, wenn er liegen bleibt.
 * [hasGaps] ist false bei laufend verfolgten Kursen: Dann gab es [trigger] auf dem Weg auch wirklich.
 */
fun fillPrice(type: OrderType, direction: Direction, trigger: Double, candle: Candle, hasGaps: Boolean = true): Double? {
    // Limit wartet auf einen besseren, Stop auf einen schlechteren Kurs.
    val side = if (type == OrderType.LIMIT) -direction.sign else direction.sign
    return when {
        (candle.open - trigger) * side >= 0 -> if (hasGaps) candle.open else trigger
        trigger in candle.low..candle.high -> trigger
        else -> null
    }
}

/** Ein Limit wartet auf der besseren Seite des Kurses, ein Stop auf der schlechteren. */
fun isTriggerValid(type: OrderType, direction: Direction, trigger: Double, price: Double): Boolean = when (type) {
    OrderType.MARKET -> true
    OrderType.LIMIT -> (price - trigger) * direction.sign > 0
    OrderType.STOP -> (trigger - price) * direction.sign > 0
}

/**
 * Prüft eine Kerze. null = Position bleibt offen. [filledBy] ist Limit oder Stop, wenn der Einstieg erst nach der
 * Eröffnung dieser Kerze geschah. Beim Limit kam der Kurs von der Gewinnseite, beim Stop von der Verlustseite.
 */
fun Marks.exitIn(candle: Candle, filledBy: OrderType? = null, hasGaps: Boolean = true): Exit? {
    val s = direction.sign
    val worst = if (s > 0) candle.low else candle.high
    val best = if (s > 0) candle.high else candle.low
    fun lost(mark: Double?, price: Double) = mark != null && (price - mark) * s <= 0
    fun won(price: Double) = takeProfit != null && (price - takeProfit) * s >= 0
    if (filledBy == null && hasGaps) {
        if (lost(liquidation, candle.open)) return Exit(checkNotNull(liquidation), ExitReason.LIQUIDATION)
        if (lost(stopLoss, candle.open)) return Exit(candle.open, ExitReason.STOP_LOSS)
        if (won(candle.open)) return Exit(candle.open, ExitReason.TAKE_PROFIT)
    }
    // Beim Limit könnte das Hoch vor dem Einstieg liegen. Dann zählt das Ziel nur mit dem Schlusskurs.
    val reachedTarget = if (filledBy == OrderType.LIMIT) won(candle.close) else won(best)
    val lossMayBeEarlier = filledBy == OrderType.STOP && !lost(stopLoss ?: liquidation, candle.close)
    val unclear = won(best) || lossMayBeEarlier
    return when {
        stopLoss != null && lost(stopLoss, worst) -> Exit(stopLoss, ExitReason.STOP_LOSS, unclear)
        liquidation != null && lost(liquidation, worst) -> Exit(liquidation, ExitReason.LIQUIDATION, unclear)
        reachedTarget -> Exit(checkNotNull(takeProfit), ExitReason.TAKE_PROFIT)
        else -> null
    }
}
