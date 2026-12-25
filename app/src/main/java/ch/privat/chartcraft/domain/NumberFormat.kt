package ch.privat.chartcraft.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Einheitliche Schreibweise aller Werte, unabhängig von der Sprache des Geräts.
 * Gerundet wird nur hier in der Anzeige, nie in der Rechnung.
 */
object NumberFormat {
    const val MISSING = "–"
    const val PLUS = '+'
    const val MINUS = '−'

    private const val WHOLE_PRICES_FROM = 10_000
    private const val BILLION = 1_000_000_000.0
    private const val THOUSANDS = '\''
    private const val FIXED_SPACE = '\u00A0'
    private val PRICE_INPUT = Regex("""\d+([.,]\d*)?|[.,]\d+""")

    /** `1'234.50` */
    fun price(value: Double?): String = format(value, decimals = 2)

    /** Kurs in der Preisspalte. Ab 10'000 sagen Rappen nichts mehr und kosten nur Breite: `84'457`. */
    fun axisPrice(value: Double): String =
        format(value, decimals = if (abs(value) >= WHOLE_PRICES_FROM) 0 else 2)

    /** `+1'234.50` */
    fun signedPrice(value: Double?): String = format(value, decimals = 2, signed = true)

    /** Anteil als Prozent mit Vorzeichen: 0.024 wird zu `+2.4 %`. */
    fun signedPercent(fraction: Double?): String =
        format(fraction, decimals = 1, shift = 2, signed = true, unit = "%")

    /** Anteil als Prozent ohne Vorzeichen: 0.333 wird zu `33.3 %`. */
    fun percent(fraction: Double?): String = format(fraction, decimals = 1, shift = 2, unit = "%")

    /** Grober Anteil, zum Beispiel aus wenigen Trades: 0.667 wird zu `67 %`. */
    fun wholePercent(fraction: Double?): String = format(fraction, decimals = 0, shift = 2, unit = "%")

    /** Funding-Satz mit vier Stellen, weil er so klein ist: 0.00005 wird zu `+0.0050 %`. */
    fun funding(fraction: Double?): String = format(fraction, decimals = 4, shift = 2, signed = true, unit = "%")

    /** Betrag in Milliarden Dollar: `41.2 Mrd. USD`. */
    fun billions(value: Double?): String =
        format(value?.div(BILLION), decimals = 1, unit = "Mrd.${FIXED_SPACE}USD")

    /** Fibonacci-Verhältnis ohne Vorzeichen: 0.618 wird zu `61.8 %`. */
    fun fibLevel(ratio: Double?): String = percent(ratio)

    /** Chance im Verhältnis zum Risiko: 2.5 wird zu `1:2.5`. */
    fun riskReward(value: Double?): String {
        val text = format(value, decimals = 1)
        return if (text == MISSING) MISSING else "1:$text"
    }

    /** Vielfaches: `1.4`. */
    fun multiple(value: Double?): String = format(value, decimals = 1)

    /** Ergebnis in R: 1.8 wird zu `+1.8 R`. */
    fun resultInR(value: Double?): String = format(value, decimals = 1, signed = true, unit = "R")

    /** Schnitt mehrerer Trades in R, genauer als ein einzelnes Ergebnis: `+0.21 R`. */
    fun averageInR(value: Double?): String = format(value, decimals = 2, signed = true, unit = "R")

    /** Betrag: `1'234.50 CHF`. */
    fun money(value: Double?, currency: Currency): String = format(value, decimals = 2, unit = currency.name)

    /** Gewinn oder Verlust: `+12.50 CHF`. */
    fun signedMoney(value: Double?, currency: Currency): String =
        format(value, decimals = 2, signed = true, unit = currency.name)

    /** Anzahl Bitcoin: `0.05432 BTC`. */
    fun bitcoin(value: Double?): String = format(value, decimals = 5, unit = "BTC")

    /** Dieselbe Menge für ein Eingabefeld: `0.01908`. */
    fun quantity(value: Double): String = format(value, decimals = 5)

    /** Liest eine Kurseingabe mit Punkt oder Komma. null, wenn es kein gültiger Kurs ist. */
    fun parsePrice(text: String): Double? {
        val cleaned = text.filterNot { it.isWhitespace() || it == THOUSANDS || it == '’' }
        if (!PRICE_INPUT.matches(cleaned)) return null
        return cleaned.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    /** Zahl ohne unnötige Stellen: `14`, `0.02`, `−100`. */
    fun plain(value: Double): String {
        val digits = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).abs().stripTrailingZeros().toPlainString()
        return if (value < 0) "$MINUS$digits" else digits
    }

    /** Liest eine Zahl, auch mit Minuszeichen. null, wenn es keine ist. */
    fun parseNumber(text: String): Double? {
        val trimmed = text.trim()
        val isNegative = trimmed.startsWith('-') || trimmed.startsWith(MINUS)
        return parsePrice(if (isNegative) trimmed.drop(1) else trimmed)?.let { if (isNegative) -it else it }
    }

    private fun format(
        value: Double?,
        decimals: Int,
        shift: Int = 0,
        signed: Boolean = false,
        unit: String? = null,
    ): String {
        if (value == null || !value.isFinite()) return MISSING
        val rounded = BigDecimal.valueOf(value).movePointRight(shift).setScale(decimals, RoundingMode.HALF_UP)
        val digits = rounded.abs().toPlainString()
        val whole = digits.substringBefore('.').reversed().chunked(3).joinToString(THOUSANDS.toString()).reversed()
        return buildString {
            // signum() ist nach dem Runden 0, darum entsteht nie «−0.0».
            if (rounded.signum() < 0) append(MINUS)
            if (rounded.signum() > 0 && signed) append(PLUS)
            append(whole)
            if (decimals > 0) append('.').append(digits.substringAfter('.'))
            if (unit != null) append(FIXED_SPACE).append(unit)
        }
    }
}
