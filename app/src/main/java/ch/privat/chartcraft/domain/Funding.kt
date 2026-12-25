package ch.privat.chartcraft.domain

/**
 * Angenommenes Funding pro Zahlung, als Anteil am Wert der Position. Der übliche Grundwert der Börsen. Der echte Wert
 * schwankt und wird zeitweise negativ.
 */
const val FUNDING_RATE = 0.0001

/** Gezahlt wird alle acht Stunden, um 0, 8 und 16 Uhr UTC. */
private const val FUNDING_INTERVAL_MS = 8 * 60 * 60 * 1000L

private const val PAYMENTS_PER_DAY = 3

/** Ein Kauf ohne Hebel braucht kein geliehenes Geld. Short geht nur mit einem Kontrakt, darum zählt er immer. */
fun hasFunding(direction: Direction, leverage: Int): Boolean = leverage > 1 || direction == Direction.SHORT

/** Funding nach [from] bis und mit [until] beim Kurs [price]. Long zahlt, Short erhält, dann ist der Betrag negativ. */
fun fundingBetween(direction: Direction, leverage: Int, quantity: Double, price: Double, from: Long, until: Long): Double {
    if (!hasFunding(direction, leverage) || until <= from) return 0.0
    val payments = Math.floorDiv(until, FUNDING_INTERVAL_MS) - Math.floorDiv(from, FUNDING_INTERVAL_MS)
    return direction.sign * payments * quantity * price * FUNDING_RATE
}

fun fundingPerDay(direction: Direction, leverage: Int, quantity: Double, price: Double): Double =
    if (hasFunding(direction, leverage)) direction.sign * PAYMENTS_PER_DAY * quantity * price * FUNDING_RATE else 0.0
