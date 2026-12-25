package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.data.user.ReplaySession
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.PriceSeries
import kotlin.random.Random

/** Kennung der Kursgeschichte in der Datenbank. Sie ändert nie. */
const val BITCOIN_4H = "btcusd-4h"

/** Mehr Kerzen lädt der Chart im Replay nicht. Das reicht für den längsten Durchschnitt und zum Zurückblättern. */
private const val WINDOW = 1_200

/** So viele 4-Stunden-Kerzen liegen vor dem frühsten Start, damit auch der SMA 200 im Tageschart schon da ist. */
private const val HISTORY = 1_300

/** So viele 4-Stunden-Kerzen bleiben nach dem spätesten Zufallsstart, rund ein halbes Jahr. */
private const val FUTURE = 1_100

/** Die Namen stehen in der Datenbank und ändern nie. [candles] ist die Anzahl 4-Stunden-Kerzen. */
enum class Timeframe(val candles: Int, val label: String) { H4(1, "4h"), D1(6, "1T") }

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

internal fun dayEnd(index: Int): Int = index - index % Timeframe.D1.candles + Timeframe.D1.candles - 1

/** Letzte 4-Stunden-Kerze, die ein Schritt in dieser Zeiteinheit aufdeckt. */
internal fun CandleArchive.stepEnd(cursor: Int, zoom: Timeframe): Int =
    (if (zoom == Timeframe.D1) dayEnd(cursor + 1) else cursor + 1).coerceAtMost(candles.lastIndex)

/**
 * Kerzen bis und mit [cursor], nie eine spätere. Im Tageschart ist die letzte Kerze unvollständig, solange ihr Tag
 * noch läuft. Der Tag beginnt um 00:00 UTC, wie die Kursgeschichte selbst.
 */
internal fun CandleArchive.seriesUntil(cursor: Int, zoom: Timeframe): PriceSeries {
    val size = zoom.candles
    val firstGroup = maxOf(0, cursor / size - WINDOW + 1)
    val groups = firstGroup..cursor / size
    return PriceSeries(
        candles = groups.map { group ->
            candles.subList(group * size, minOf((group + 1) * size, cursor + 1)).merged()
        },
        times = groups.map { openTime(it * size) },
        stepMs = stepMs * size,
    )
}

private fun List<Candle>.merged() = singleOrNull() ?: Candle(
    open = first().open,
    high = maxOf { it.high },
    low = minOf { it.low },
    close = last().close,
    volume = sumOf { it.volume },
)
