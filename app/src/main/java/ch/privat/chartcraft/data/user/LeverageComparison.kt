package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.fundingBetween
import ch.privat.chartcraft.domain.liquidationPrice

private val COMPARED = listOf(1, 10, 100)

data class LeverageResult(val leverage: Int, val result: Double, val isLiquidated: Boolean, val isOwn: Boolean)

/**
 * Derselbe Trade mit derselben Margin und anderem Hebel. Ausstieg ist der wirkliche, ausser die Position wäre vorher
 * liquidiert worden. Leer, solange der Trade läuft oder wenn sein Hoch und Tief nicht bekannt sind.
 */
fun Position.leverageComparison(): List<LeverageResult> {
    val end = closedAt
    val actual = result
    val extreme = if (direction == Direction.LONG) lowest else highest
    if (isExercise || end == null || actual == null || extreme == null) return emptyList()
    return (COMPARED + leverage).distinct().sorted().map { other ->
        if (other == leverage) {
            LeverageResult(other, actual, exitReason == ExitReason.LIQUIDATION, isOwn = true)
        } else {
            val liquidation = liquidationPrice(direction, entry, other)
            val isLiquidated = (extreme - liquidation) * direction.sign <= 0
            val size = margin * other / (entry * money)
            val same = copy(
                quantity = size,
                leverage = other,
                liquidationPrice = liquidation,
                funding = fundingBetween(direction, other, size, entry, openedAt, end) * money,
            )
            val price = if (isLiquidated) liquidation else checkNotNull(exit)
            val reason = if (isLiquidated) ExitReason.LIQUIDATION else null
            LeverageResult(other, same.resultAt(price, reason), isLiquidated, isOwn = false)
        }
    }
}
