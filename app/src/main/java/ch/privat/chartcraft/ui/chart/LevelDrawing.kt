package ch.privat.chartcraft.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorField
import ch.privat.chartcraft.domain.IndicatorSettings
import ch.privat.chartcraft.domain.KeyLevels
import ch.privat.chartcraft.domain.LineDash
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.VolumeProfile
import ch.privat.chartcraft.domain.value
import ch.privat.chartcraft.domain.volumeProfile
import kotlin.math.roundToInt

/** Anteil der Breite, den die grösste Preisstufe einnimmt. */
private const val PROFILE_SHARE = 0.3f
private const val VALUE_ALPHA = 0.38f
private const val OUTSIDE_ALPHA = 0.16f

private const val DAY_HIGH = "Hoch Vortag"
private const val DAY_LOW = "Tief Vortag"
private const val WEEK_HIGH = "Hoch Vorwoche"
private const val WEEK_LOW = "Tief Vorwoche"

/** Alle bekannten Marken mit ihrem Namen, für die Vorlesefunktion. */
internal fun KeyLevels.named(): List<Pair<String, Double>> =
    day?.let { listOf(DAY_HIGH to it.high, DAY_LOW to it.low) }.orEmpty() +
        week?.let { listOf(WEEK_HIGH to it.high, WEEK_LOW to it.low) }.orEmpty()

/** Abstand der Beschriftung von ihrer Linie. */
private val TextGap = 10.dp

/** Profil des sichtbaren Ausschnitts. */
internal fun profileOf(visible: List<Candle>, settings: IndicatorSettings): VolumeProfile? = volumeProfile(
    candles = visible,
    rows = Indicator.VOLUME_PROFILE.value(IndicatorField.ROWS, settings).roundToInt(),
    share = Indicator.VOLUME_PROFILE.value(IndicatorField.VALUE_AREA, settings) / 100,
)

/** Balken vom rechten Rand aus, hinter den Kerzen. Die Wertzone ist kräftiger. */
internal fun DrawScope.drawVolumeProfile(
    profile: VolumeProfile,
    settings: IndicatorSettings,
    plot: Plot,
    style: ChartStyle,
) {
    val color = Indicator.VOLUME_PROFILE.color(settings, style.trading)
    val widest = plot.area.width * PROFILE_SHARE
    val gap = 1.dp.toPx()
    profile.volumes.forEachIndexed { row, volume ->
        val top = plot.y(profile.low + (row + 1) * profile.step)
        val height = plot.y(profile.low + row * profile.step) - top
        val width = (volume / profile.volumes[profile.peak]).toFloat() * widest
        drawRect(
            color = color.copy(alpha = if (row in profile.valueArea) VALUE_ALPHA else OUTSIDE_ALPHA),
            topLeft = Offset(plot.area.right - width, top),
            size = Size(width, (height - gap).coerceAtLeast(gap)),
        )
    }
}

/** Preis mit dem grössten Volumen. */
internal fun DrawScope.drawProfilePeak(
    profile: VolumeProfile,
    settings: IndicatorSettings,
    plot: Plot,
    style: ChartStyle,
    measurer: TextMeasurer,
) {
    val color = Indicator.VOLUME_PROFILE.color(settings, style.trading)
    drawLevel(profile.peakPrice, settings, LineDash.SOLID, color, plot)
    val text = "Meistgehandelt ${NumberFormat.axisPrice(profile.peakPrice)}"
    drawLabel(text, 0f, plot.y(profile.peakPrice) - TextGap.toPx(), color, style, measurer, 0f)
}

/** Der Vortag ist rechts beschriftet und die Vorwoche links. So verdecken sie einander nicht. */
internal fun DrawScope.drawKeyLevels(
    levels: KeyLevels,
    settings: IndicatorSettings,
    plot: Plot,
    style: ChartStyle,
    measurer: TextMeasurer,
) {
    val color = Indicator.KEY_LEVELS.color(settings, style.trading)
    val gap = TextGap.toPx()
    fun level(price: Double, name: String, align: Float, distance: Float) {
        if (price !in plot.range.low..plot.range.high) return
        drawLevel(price, settings, LineDash.DASHED, color, plot)
        val text = "$name ${NumberFormat.axisPrice(price)}"
        val right = plot.area.right
        drawLabel(text, right * align, plot.y(price) + distance, color, style, measurer, align, right = right)
    }
    levels.week?.let {
        level(it.high, WEEK_HIGH, 0f, -gap)
        level(it.low, WEEK_LOW, 0f, gap)
    }
    levels.day?.let {
        level(it.high, DAY_HIGH, 1f, -gap)
        level(it.low, DAY_LOW, 1f, gap)
    }
}

private fun DrawScope.drawLevel(
    price: Double,
    settings: IndicatorSettings,
    dash: LineDash,
    color: Color,
    plot: Plot,
) {
    val y = plot.y(price)
    val width = settings.lineWidth.toPx()
    drawLine(color, Offset(0f, y), Offset(plot.area.right, y), width, pathEffect = pathEffect(settings.dash ?: dash, width))
}
