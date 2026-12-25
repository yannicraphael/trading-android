package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.data.user.ReplaySession
import ch.privat.chartcraft.domain.HighLow
import ch.privat.chartcraft.domain.KeyLevels
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.highLow
import ch.privat.chartcraft.domain.merged
import kotlin.random.Random

/** Kennung der Kursgeschichte in der Datenbank. Sie ändert nie. */
const val BITCOIN_4H = "btcusd-4h"

/** Mehr Kerzen lädt der Chart im Replay nicht. Das reicht für den längsten Durchschnitt und zum Zurückblättern. */
private const val WINDOW = 1_200

/** So viele 4-Stunden-Kerzen liegen vor dem frühsten Start, damit auch der SMA 200 im Tageschart schon da ist. */
private const val HISTORY = 1_300

/** So viele 4-Stunden-Kerzen nach dem 01.01.1970, einem Donnerstag, beginnt der erste Montag. */
private const val FIRST_MONDAY = 24L

/** So viele 4-Stunden-Kerzen bleiben nach dem spätesten Zufallsstart, rund ein halbes Jahr. */
private const val FUTURE = 1_100

/** Die Namen stehen in der Datenbank und ändern nie. [candles] ist die Anzahl 4-Stunden-Kerzen. */
enum class Timeframe(val candles: Int, val label: String) { H4(1, "4h"), D1(6, "1T"), W1(42, "1W") }

/** Kerzen pro Sekunde. */
enum class ReplaySpeed(val perSecond: Int) { SLOW(1), NORMAL(2), FAST(4), FASTEST(10) }

internal val ReplaySession.zoom: Timeframe get() = Timeframe.entries.find { it.name == timeframe } ?: Timeframe.H4

/** Nummer der Kerze, die bei [time] beginnt oder in der [time] liegt. */
internal fun CandleArchive.indexAt(time: Long): Int =
    ((time - firstOpen) / stepMs).toInt().coerceIn(0, candles.lastIndex)

/** Zeitpunkt, zu dem die Kerze [index] schliesst. Danach ist ihr Verlauf bekannt. */
internal fun CandleArchive.closeTime(index: Int): Long = openTime(index + 1)

/** Früheste und späteste Kerze, ab der ein Replay beginnen kann. */
internal val CandleArchive.startRange: IntRange get() = HISTORY..candles.lastIndex - FUTURE

/** Beginnt immer mit einem ganzen Tag, damit der Tageschart keine halbe Kerze zeigt. */
internal fun CandleArchive.randomStart(random: Random = Random): Int = dayEnd(startRange.random(random))

/** So viele 4-Stunden-Kerzen fehlen der ersten Kerze einer Zeiteinheit. Die Kursgeschichte beginnt mitten in einer Woche. */
private fun CandleArchive.missing(zoom: Timeframe): Int =
    if (zoom == Timeframe.W1) (firstOpen / stepMs - FIRST_MONDAY).mod(zoom.candles) else 0

private fun CandleArchive.groupOf(index: Int, zoom: Timeframe): Int = (index + missing(zoom)) / zoom.candles

internal fun CandleArchive.dayEnd(index: Int): Int = groupEnd(index, Timeframe.D1)

/** Letzte 4-Stunden-Kerze des Tages oder der Woche von [index]. */
private fun CandleArchive.groupEnd(index: Int, zoom: Timeframe): Int =
    (groupOf(index, zoom) + 1) * zoom.candles - missing(zoom) - 1

/** Schluss des Tages vor der Kerze [cursor]. */
internal fun CandleArchive.previousClose(cursor: Int): Double? =
    candles.getOrNull(dayEnd(cursor) - Timeframe.D1.candles)?.close

/** Vortag und Vorwoche der Kerze [cursor], nie eine spätere Kerze. */
internal fun CandleArchive.keyLevels(cursor: Int): KeyLevels {
    fun before(zoom: Timeframe): HighLow? {
        val end = groupEnd(cursor, zoom) - zoom.candles
        val start = end - zoom.candles + 1
        return if (start < 0) null else candles.subList(start, end + 1).highLow()
    }
    return KeyLevels(day = before(Timeframe.D1), week = before(Timeframe.W1))
}

/** Letzte 4-Stunden-Kerze, die ein Schritt in dieser Zeiteinheit aufdeckt. */
internal fun CandleArchive.stepEnd(cursor: Int, zoom: Timeframe): Int =
    groupEnd(cursor + 1, zoom).coerceAtMost(candles.lastIndex)

/**
 * Kerzen bis und mit [cursor], nie eine spätere. Im Tages- und Wochenchart ist die letzte Kerze unvollständig,
 * solange ihr Tag oder ihre Woche noch läuft. Der Tag beginnt um 00:00 UTC, die Woche am Montag.
 */
internal fun CandleArchive.seriesUntil(cursor: Int, zoom: Timeframe): PriceSeries {
    val size = zoom.candles
    val missing = missing(zoom)
    val last = groupOf(cursor, zoom)
    val groups = maxOf(0, last - WINDOW + 1)..last
    return PriceSeries(
        candles = groups.map { group ->
            candles.subList(maxOf(0, group * size - missing), minOf((group + 1) * size - missing, cursor + 1)).merged()
        },
        times = groups.map { openTime(it * size - missing) },
        stepMs = stepMs * size,
    )
}
