package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.TradeOrder
import ch.privat.chartcraft.domain.AccountKind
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
        val position = ledger.running.find { it.id == open.positionId } ?: return emptyList()
        return position.copy(
            stopLoss = NumberFormat.parsePrice(open.stopLoss),
            takeProfit = NumberFormat.parsePrice(open.takeProfit),
        ).lines(canDrag = true)
    }
    orderEdit?.let { open ->
        val order = ledger.pending.find { it.id == open.orderId } ?: return emptyList()
        return listOfNotNull(
            NumberFormat.parsePrice(open.trigger)?.let {
                PriceLine(PriceLineKind.ENTRY, it, canDrag = true, label = order.type.lineLabel)
            },
            NumberFormat.parsePrice(open.stopLoss)?.let { PriceLine(PriceLineKind.STOP_LOSS, it, canDrag = true) },
            NumberFormat.parsePrice(open.takeProfit)?.let { PriceLine(PriceLineKind.TAKE_PROFIT, it, canDrag = true) },
        )
    }
    val orders = ledger.pending.mapNotNull { order ->
        order.triggerPrice?.let { PriceLine(PriceLineKind.ORDER, it, positionId = order.id, label = order.type.lineLabel) }
    }
    if (list == TradeList.ORDERS && orders.isNotEmpty()) return orders + ledger.pending.marks()
    val positions = ledger.running.filter { it.replayId == replay.id || it.replayId == null }
    val entries = positions.flatMap { position ->
        if (positions.size <= MAX_WITH_MARKS) position.lines() else position.lines().take(1)
    }
    if (list == TradeList.POSITIONS && entries.isNotEmpty()) return entries
    val waiting = if (mode == AccountKind.LIVE) alerts.filter { it.firedAt == null } else emptyList()
    return entries + orders + waiting.map { PriceLine(PriceLineKind.ALERT, it.price) }
}

/** Kurz genug für das Schild am linken Rand. */
private val OrderType.lineLabel: String get() = if (this == OrderType.LIMIT) "Limit" else "Stop"

/** Marken wartender Aufträge, gleiche nur einmal. */
private fun List<TradeOrder>.marks(): List<PriceLine> =
    mapNotNull { it.stopLoss }.distinct().map { PriceLine(PriceLineKind.STOP_LOSS, it) } +
        mapNotNull { it.takeProfit }.distinct().map { PriceLine(PriceLineKind.TAKE_PROFIT, it) }

/** Ein Einstieg oder die Nummern der Scaled Order. Bei dieser sind nur ihre Enden ziehbar, und nicht auf Fibonacci-Levels. */
private fun Ticket.entries(check: TicketCheck): List<PriceLine> {
    val scaled = scaled ?: return listOfNotNull(
        check.entry?.let { PriceLine(PriceLineKind.ENTRY, it, canDrag = type != OrderType.MARKET) },
    )
    val from = NumberFormat.parsePrice(scaled.from)
    return check.legs.mapIndexed { index, leg ->
        val isEnd = !scaled.usesLevels && (index == 0 || index == check.legs.lastIndex)
        // «Von» kann auch weiter weg liegen als «Bis», nummeriert wird immer vom Kurs aus.
        val kind = when {
            !isEnd -> PriceLineKind.ORDER
            leg.price == from -> PriceLineKind.ENTRY
            else -> PriceLineKind.LAST_ENTRY
        }
        PriceLine(kind, leg.price, canDrag = isEnd, label = "${index + 1}")
    }
}

private fun Ticket.lines(check: TicketCheck): List<PriceLine> = entries(check) + listOfNotNull(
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
