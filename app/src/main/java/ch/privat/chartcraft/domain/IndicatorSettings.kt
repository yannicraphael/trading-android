package ch.privat.chartcraft.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Einstellbare Zahl eines Indikators mit ihren Grenzen. Die Namen stehen in den Einstellungen und ändern nie. */
enum class IndicatorField(val min: Double, val max: Double, val step: Double) {
    LENGTH(2.0, 500.0, 1.0),
    FAST(2.0, 200.0, 1.0),
    SLOW(2.0, 500.0, 1.0),
    SIGNAL(1.0, 100.0, 1.0),
    SMOOTHING(1.0, 50.0, 1.0),
    DEVIATION(0.5, 5.0, 0.1),
    START_STEP(0.01, 0.1, 0.01),
    MAX_STEP(0.1, 0.5, 0.05),
    UPPER_LEVEL(-300.0, 300.0, 5.0),
    LOWER_LEVEL(-300.0, 300.0, 5.0),
    MULTIPLIER(0.5, 10.0, 0.5),
    RANGE_LENGTH(2.0, 100.0, 1.0),
    ROWS(10.0, 100.0, 5.0),

    /** In Prozent. */
    VALUE_AREA(50.0, 95.0, 5.0),

    /** In Prozent des üblichen Volumens. */
    CLIMAX(110.0, 1000.0, 10.0),
    RAISED(110.0, 1000.0, 10.0),
}

/** Grenzlinien ändern nur die Hilfslinien, nicht die Rechnung, und stehen darum nicht im Namen. */
val IndicatorField.isLevel: Boolean get() = this == IndicatorField.UPPER_LEVEL || this == IndicatorField.LOWER_LEVEL

/** Längen sind ganze Zahlen, alle anderen Werte haben höchstens zwei Stellen. */
fun IndicatorField.rounded(value: Double): Double {
    val factor = if (step >= 1) 1.0 else 100.0
    return (Math.round(value * factor) / factor).coerceIn(min, max)
}

/** Nächster Wert nach oben oder unten. [direction] ist 1 oder -1. */
fun IndicatorField.stepped(value: Double, direction: Int): Double = rounded(value + direction * step)

/** Kurs einer Kerze, mit dem gerechnet wird. */
enum class PriceSource(val shortName: String) {
    CLOSE("C"),
    OPEN("O"),
    HIGH("H"),
    LOW("L"),
    MIDDLE("HL2"),
    TYPICAL("HLC3"),
}

fun PriceSource.of(candle: Candle): Double = when (this) {
    PriceSource.CLOSE -> candle.close
    PriceSource.OPEN -> candle.open
    PriceSource.HIGH -> candle.high
    PriceSource.LOW -> candle.low
    PriceSource.MIDDLE -> (candle.high + candle.low) / 2
    PriceSource.TYPICAL -> (candle.high + candle.low + candle.close) / 3
}

/** Eigene Einstellungen eines Indikators. Was fehlt oder null ist, gilt wie vorgegeben. */
@Serializable
data class IndicatorSettings(
    val values: Map<IndicatorField, Double> = emptyMap(),
    val source: PriceSource = PriceSource.CLOSE,
    val color: DrawingColor? = null,
    /** Stärke in dp. */
    val width: Int? = null,
    val dash: LineDash? = null,
) {
    /** Die Vorgabe wird nicht gespeichert. So gilt sie weiter, falls die App sie einmal ändert. */
    fun with(indicator: Indicator, field: IndicatorField, value: Double): IndicatorSettings =
        copy(values = if (value == indicator.fields[field]) values - field else values + (field to value))
}

/** Einstellbare Zahlen mit ihrer Vorgabe, in der Reihenfolge, in der sie im Namen stehen. */
val Indicator.fields: Map<IndicatorField, Double>
    get() = when (this) {
        Indicator.SMA_10 -> mapOf(IndicatorField.LENGTH to 10.0)
        Indicator.SMA_20 -> mapOf(IndicatorField.LENGTH to 20.0)
        Indicator.SMA_50, Indicator.EMA_50 -> mapOf(IndicatorField.LENGTH to 50.0)
        Indicator.SMA_200, Indicator.EMA_200 -> mapOf(IndicatorField.LENGTH to 200.0)
        Indicator.BOLLINGER -> mapOf(IndicatorField.LENGTH to 20.0, IndicatorField.DEVIATION to 2.0)
        Indicator.DONCHIAN -> mapOf(IndicatorField.LENGTH to 20.0)
        Indicator.PARABOLIC_SAR -> mapOf(IndicatorField.START_STEP to 0.02, IndicatorField.MAX_STEP to 0.2)
        Indicator.RSI -> mapOf(
            IndicatorField.LENGTH to 14.0,
            IndicatorField.UPPER_LEVEL to 70.0,
            IndicatorField.LOWER_LEVEL to 30.0,
        )
        Indicator.STOCHASTIC -> mapOf(
            IndicatorField.LENGTH to 14.0,
            IndicatorField.SMOOTHING to 3.0,
            IndicatorField.SIGNAL to 3.0,
            IndicatorField.UPPER_LEVEL to 80.0,
            IndicatorField.LOWER_LEVEL to 20.0,
        )
        Indicator.MACD ->
            mapOf(IndicatorField.FAST to 12.0, IndicatorField.SLOW to 26.0, IndicatorField.SIGNAL to 9.0)
        Indicator.ADX -> mapOf(IndicatorField.LENGTH to 14.0, IndicatorField.UPPER_LEVEL to 25.0)
        Indicator.CCI -> mapOf(
            IndicatorField.LENGTH to 20.0,
            IndicatorField.UPPER_LEVEL to 100.0,
            IndicatorField.LOWER_LEVEL to -100.0,
        )
        Indicator.MOMENTUM -> mapOf(IndicatorField.LENGTH to 10.0)
        Indicator.ATR -> mapOf(IndicatorField.LENGTH to 14.0)
        // Länge 20, zweimal die ATR über 10 Kerzen: Murphy, Seite 453.
        Indicator.KELTNER -> mapOf(
            IndicatorField.LENGTH to 20.0,
            IndicatorField.MULTIPLIER to 2.0,
            IndicatorField.RANGE_LENGTH to 10.0,
        )
        Indicator.SUPERTREND -> mapOf(IndicatorField.LENGTH to 10.0, IndicatorField.MULTIPLIER to 3.0)
        Indicator.VOLUME_PROFILE -> mapOf(IndicatorField.ROWS to 30.0, IndicatorField.VALUE_AREA to 70.0)
        Indicator.VECTOR_CANDLES -> mapOf(
            IndicatorField.LENGTH to 10.0,
            IndicatorField.CLIMAX to 200.0,
            IndicatorField.RAISED to 150.0,
        )
        Indicator.ON_BALANCE_VOLUME, Indicator.KEY_LEVELS -> emptyMap()
    }

/** Diese Farben haben eine feste Bedeutung und sind darum nicht wählbar. */
val Indicator.hasLook: Boolean get() = this != Indicator.VECTOR_CANDLES

/** Alle anderen rechnen mit der ganzen Kerze. */
val Indicator.hasSource: Boolean
    get() = this in listOf(
        Indicator.SMA_10, Indicator.SMA_20, Indicator.SMA_50, Indicator.SMA_200, Indicator.EMA_50, Indicator.EMA_200,
        Indicator.BOLLINGER, Indicator.KELTNER, Indicator.RSI, Indicator.MACD, Indicator.MOMENTUM,
    )

/** Eingestellter Wert von [field], immer innerhalb seiner Grenzen. */
fun Indicator.value(field: IndicatorField, settings: IndicatorSettings): Double =
    (settings.values[field] ?: fields.getValue(field)).coerceIn(field.min, field.max)

private val SettingsJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

fun Map<Indicator, IndicatorSettings>.toJson(): String = SettingsJson.encodeToString(this)

/** Leer, wenn [json] fehlt oder nicht lesbar ist. Dann gelten die Vorgaben. */
fun indicatorSettings(json: String?): Map<Indicator, IndicatorSettings> = try {
    json?.let { SettingsJson.decodeFromString<Map<Indicator, IndicatorSettings>>(it) }.orEmpty()
} catch (_: SerializationException) {
    emptyMap()
}
