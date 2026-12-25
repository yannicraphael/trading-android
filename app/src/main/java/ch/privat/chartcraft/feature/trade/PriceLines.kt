package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.ui.chart.PriceLine
import ch.privat.chartcraft.ui.chart.PriceLineKind

/** Bei mehr Positionen bleiben nur die Einstiege, sonst liesse sich nichts mehr zuordnen. */
private const val MAX_WITH_MARKS = 2

/** Marken im Chart. Beim Planen und Anpassen stehen nur die betroffenen da, und sie lassen sich ziehen. */
internal fun TradeUiState.priceLines(): List<PriceLine> {
    val ledger = ledger ?: return emptyList()
    val price = price ?: return emptyList()
    ticket?.let { return it.lines(it.check(ledger, price, rate)) }
    edit?.let { open ->
        val position = ledger.open.find { it.id == open.positionId } ?: return emptyList()
        return position.copy(
            stopLoss = NumberFormat.parsePrice(open.stopLoss),
            takeProfit = NumberFormat.parsePrice(open.takeProfit),
        ).lines(canDrag = true)
    }
    val positions = ledger.open.filter { it.replayId == replay.id || it.replayId == null }
    val entries = positions.flatMap { position ->
        if (positions.size <= MAX_WITH_MARKS) position.lines() else position.lines().take(1)
    }
    val orders = ledger.pending.mapNotNull { order -> order.triggerPrice?.let { PriceLine(PriceLineKind.ORDER, it) } }
    val waiting = if (mode == AccountKind.LIVE) alerts.filter { it.firedAt == null } else emptyList()
    return entries + orders + waiting.map { PriceLine(PriceLineKind.ALERT, it.price) }
}

private fun Ticket.lines(check: TicketCheck): List<PriceLine> = listOfNotNull(
    check.entry?.let { PriceLine(PriceLineKind.ENTRY, it, canDrag = type != OrderType.MARKET) },
    check.stopLoss?.let { PriceLine(PriceLineKind.STOP_LOSS, it, canDrag = true) },
    check.takeProfit?.let { PriceLine(PriceLineKind.TAKE_PROFIT, it, canDrag = true) },
    check.liquidation?.takeIf { leverage > 1 }?.let { PriceLine(PriceLineKind.LIQUIDATION, it) },
)

/** Beim Anpassen ziehbar, sonst öffnet ein Tipp das Anpassen. */
private fun Position.lines(canDrag: Boolean = false): List<PriceLine> {
    val tapped = id.takeUnless { canDrag }
    return listOfNotNull(
        PriceLine(PriceLineKind.ENTRY, entry, positionId = tapped),
        stopLoss?.let { PriceLine(PriceLineKind.STOP_LOSS, it, canDrag, tapped) },
        takeProfit?.let { PriceLine(PriceLineKind.TAKE_PROFIT, it, canDrag, tapped) },
        liquidationPrice?.takeIf { leverage > 1 }?.let { PriceLine(PriceLineKind.LIQUIDATION, it, positionId = tapped) },
    )
}
