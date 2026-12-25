package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.Candle
import kotlin.math.roundToLong

internal const val BITCOIN_4H_PATH = "market/btcusd-4h.csv"
private const val FIELDS = 5

/**
 * Lückenlose Kursgeschichte. Die Zeit einer Kerze ergibt sich aus [firstOpen] und ihrer Nummer, in UTC-Millisekunden.
 * Veröffentlichte Kerzen ändern nie, neue kommen nur am Ende dazu. Sonst passen gespeicherte Replays nicht mehr.
 */
class CandleArchive(val firstOpen: Long, val stepMs: Long, val candles: List<Candle>) {
    fun openTime(index: Int): Long = firstOpen + index * stepMs
}

/**
 * Aufbau der Datei: siehe `werkzeuge/kerzen_4h.sh`. Das Volumen steht in Hundertstel-Bitcoin.
 * @throws IllegalArgumentException wenn eine Zeile nicht lesbar ist
 */
internal fun parseCandleArchive(text: String): CandleArchive {
    val lines = text.lineSequence().filter { it.isNotEmpty() }.iterator()
    require(lines.hasNext()) { "Datei ist leer" }
    val (first, step) = lines.next().split(',').map { it.toLong() }.also { require(it.size == 2) { "Kopfzeile fehlt" } }
    val candles = lines.asSequence().mapIndexed { index, line ->
        val fields = line.split(',')
        require(fields.size == FIELDS) { "Kerze $index hat ${fields.size} Felder" }
        val (open, high, low, close, volume) = fields.map { it.toDouble() }
        Candle(open, high, low, close, (volume * 100).roundToLong())
    }.toList()
    return CandleArchive(first * 1000, step * 1000, candles)
}
