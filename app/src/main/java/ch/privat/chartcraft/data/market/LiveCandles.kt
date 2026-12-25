package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.PriceSpan
import java.io.IOException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Um diese Zeit begann der Handel bei Bitstamp, davor gibt es keine Kerzen. */
private const val BEGIN_MS = 1_313_625_600_000L

/** Länger bleibt auch eine lange Kerze nicht ohne neuen Abruf. */
private const val MAX_AGE_MS = 5 * MINUTE_MS

/** Alle Längen, die Bitstamp selbst anbietet. */
private val ALERT_STEPS = listOf(LiveInterval.M1, LiveInterval.M5, LiveInterval.M30, LiveInterval.H4)

/**
 * Bitcoin-Kerzen in Dollar bis zurück zum Anfang. Ab vier Stunden kommt die Vergangenheit aus der mitgelieferten
 * Geschichte, feinere Kerzen holt die Klasse Seite für Seite. Alles bleibt nur im Arbeitsspeicher.
 */
internal class LiveCandles(
    private val bitstamp: Bitstamp,
    private val archive: suspend () -> CandleArchive,
    private val now: () -> Long,
) {
    private class Block(val candles: List<TimedCandle>, val loadedAt: Long, val isWhole: Boolean)

    private val blocks = mutableMapOf<Long, Block>()
    private val lock = Mutex()

    /** Die neusten [count] Kerzen. Weniger sind es nur, wenn die Geschichte nicht weiter zurückreicht. */
    suspend fun latest(interval: LiveInterval, count: Int): PriceSeries = lock.withLock {
        var block = recent(interval)
        // Eine Quellkerze mehr, damit auch die älteste zusammengefasste Kerze ganz ist.
        val oldest = interval.startOf(now()) - count * interval.stepMs
        while (!block.isWhole && block.candles.first().time > oldest) block = block.extended(interval.sourceMs)
        val used = block.candles.dropWhile { it.time < oldest }
        val series = groupCandles(used.map { it.time }, used.map { it.candle }, interval)
        PriceSeries(series.candles.takeLast(count), series.times.takeLast(count), series.stepMs)
    }

    /** Kerzen von [from] bis [to]. Beide liegen höchstens [BITSTAMP_PAGE] Kerzen auseinander. */
    suspend fun between(interval: LiveInterval, from: Long, to: Long): PriceSeries {
        val limit = ((to - from) / interval.stepMs + 1).toInt().coerceIn(1, BITSTAMP_PAGE)
        val candles = bitstamp.candles(interval.stepMs, limit, to.coerceAtMost(now()))
        return PriceSeries(candles.map { it.candle }, candles.map { it.time }, interval.stepMs)
    }

    /**
     * Kerzen ab [since], so fein wie in einem Abruf möglich. Sie zeigen auch einen Kurs, der nur kurz erreicht wurde.
     */
    suspend fun since(since: Long): PriceSeries {
        val passed = now() - since
        val step = ALERT_STEPS.firstOrNull { passed / it.stepMs < BITSTAMP_PAGE - 1 } ?: ALERT_STEPS.last()
        val count = (passed / step.stepMs + 2).coerceIn(2, BITSTAMP_PAGE.toLong()).toInt()
        val found = bitstamp.candles(step.stepMs, count)
        return PriceSeries(found.map { it.candle }, found.map { it.time }, step.stepMs)
    }

    /**
     * Verlauf seit [since] aus denselben Kerzen wie im Chart. Die Kerze, in der [since] liegt, enthält auch ältere
     * Kurse und zählt nicht. Ist sie länger als eine Minute, füllen Minutenkerzen ihren Rest.
     */
    suspend fun spans(since: Long): List<PriceSpan> {
        val series = since(since)
        val first = series.times.firstOrNull { it >= since }
        val minute = LiveInterval.M1.stepMs
        val start = if (series.stepMs == minute || first == null || first - since < minute) {
            emptyList()
        } else {
            bitstamp.candles(minute, limit = ((first - since) / minute + 1).toInt(), end = first)
                .filter { it.time in since..<first }
        }
        val rest = series.times.zip(series.candles, ::TimedCandle).filter { it.time >= since }
        return (start + rest).map { (time, candle) -> PriceSpan(time, candle.low, candle.high, candle.close) }
    }

    private suspend fun recent(interval: LiveInterval): Block {
        val step = interval.sourceMs
        val known = blocks[step] ?: if (step == ARCHIVE_STEP_MS) archived() else null
        if (known != null && now() - known.loadedAt < minOf(step, MAX_AGE_MS)) return known
        val missing = if (known == null) BITSTAMP_PAGE.toLong() else (now() - known.candles.last().time) / step + 2
        var fresh = bitstamp.candles(step, missing.coerceAtMost(BITSTAMP_PAGE.toLong()).toInt())
        if (fresh.isEmpty()) {
            // In einer ruhigen Minute gibt es noch keine neue Kerze.
            return Block(known?.candles ?: throw MarketException(MarketProblem.UNREADABLE), now(), known.isWhole)
                .also { blocks[step] = it }
        }
        // Liegt die mitgelieferte Geschichte weiter zurück, braucht es mehrere Seiten.
        while (known != null && known.isWhole && fresh.first().time > known.candles.last().time + step) {
            val page = bitstamp.candles(step, BITSTAMP_PAGE, fresh.first().time - step)
            if (page.isEmpty()) throw MarketException(MarketProblem.UNREADABLE)
            fresh = page + fresh
        }
        val start = fresh.first().time
        // Zu einer Geschichte mit Lücke gehören die alten Kerzen nicht mehr.
        val kept = known?.takeIf { it.candles.last().time + step >= start }
        val candles = kept?.candles?.takeWhile { it.time < start }.orEmpty() + fresh
        return Block(candles, now(), isWhole = kept?.isWhole == true).also { blocks[step] = it }
    }

    private suspend fun archived(): Block {
        val history = try {
            parse { archive() }
        } catch (e: IOException) {
            throw MarketException(MarketProblem.UNREADABLE, e)
        }
        return Block(
            candles = history.candles.mapIndexed { index, candle -> TimedCandle(history.openTime(index), candle) },
            loadedAt = 0,
            isWhole = true,
        )
    }

    private suspend fun Block.extended(step: Long): Block {
        val first = candles.first().time
        val older = bitstamp.candles(step, BITSTAMP_PAGE, first - step).filter { it.time < first }
        return Block(older + candles, loadedAt, isWhole = older.isEmpty() || older.first().time <= BEGIN_MS)
            .also { blocks[step] = it }
    }
}
