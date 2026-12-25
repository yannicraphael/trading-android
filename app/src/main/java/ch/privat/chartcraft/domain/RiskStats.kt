package ch.privat.chartcraft.domain

/** So weit im Plus gilt ein Trade als einer, den man hätte mitnehmen können. */
private const val WORTH_TAKING = 1.0

/** Ergebnis sowie bester und schlechtester Stand eines Trades in R. 1 R ist der geplante Verlust am Stop-Loss. */
data class RiskResult(val result: Double, val best: Double, val worst: Double)

data class RiskStats(
    val count: Int,
    /** Erwartungswert: So viel bringt ein Trade im Schnitt. */
    val average: Double,
    val losers: Int,
    /** Verlierer, die zwischendurch mindestens 1 R im Plus lagen. */
    val missed: Int,
    /** Schlechtester Stand der Gewinner im Schnitt. null ohne Gewinner. */
    val winnersWorst: Double?,
)

fun riskStats(trades: List<RiskResult>): RiskStats? {
    if (trades.isEmpty()) return null
    val (winners, losers) = trades.partition { it.result > 0 }
    return RiskStats(
        count = trades.size,
        average = trades.map { it.result }.average(),
        losers = losers.size,
        missed = losers.count { it.best >= WORTH_TAKING },
        winnersWorst = winners.takeIf { it.isNotEmpty() }?.map { it.worst }?.average(),
    )
}
