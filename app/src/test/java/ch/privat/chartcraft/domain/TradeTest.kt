package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DELTA = 1e-9

/** Fälle aus Brief 4.2. */
class TradeTest {
    private val long = TradePlan(Direction.LONG, stopLoss = 95.0, takeProfit = 110.0)
    private val short = TradePlan(Direction.SHORT, stopLoss = 105.0, takeProfit = 90.0)

    private fun candle(open: Double, high: Double, low: Double, close: Double) = Candle(open, high, low, close, 1_000)

    private fun check(plan: TradePlan, candle: Candle, price: Double, reason: ExitReason, result: Double) {
        val exit = checkNotNull(plan.checkExit(candle))
        assertEquals(price, exit.price, DELTA)
        assertEquals(reason, exit.reason)
        assertEquals(result, plan.resultInR(100.0, exit.price), DELTA)
    }

    @Test
    fun ohneBeruehrungBleibtDerTradeOffen() {
        assertNull(long.checkExit(candle(100.0, 104.0, 96.0, 101.0)))
        assertNull(short.checkExit(candle(100.0, 104.0, 96.0, 101.0)))
    }

    @Test
    fun stopLossUndTakeProfitSchliessenZumGeplantenKurs() {
        check(long, candle(100.0, 104.0, 95.0, 101.0), 95.0, ExitReason.STOP_LOSS, -1.0)
        check(short, candle(100.0, 101.0, 89.0, 95.0), 90.0, ExitReason.TAKE_PROFIT, 2.0)
    }

    @Test
    fun beideMarkenInEinerKerzeZaehlenAlsStopLoss() {
        val both = candle(100.0, 111.0, 94.0, 101.0)
        check(long, both, 95.0, ExitReason.STOP_LOSS, -1.0)
        assertTrue(checkNotNull(long.checkExit(both)).ambiguous)
        assertFalse(checkNotNull(long.checkExit(candle(100.0, 104.0, 95.0, 101.0))).ambiguous)
    }

    @Test
    fun beiEinerLueckeGiltDerEroeffnungskurs() {
        check(long, candle(93.0, 94.0, 92.0, 93.0), 93.0, ExitReason.STOP_LOSS, -1.4)
        check(long, candle(112.0, 113.0, 111.0, 112.0), 112.0, ExitReason.TAKE_PROFIT, 2.4)
        check(short, candle(107.0, 108.0, 106.0, 107.0), 107.0, ExitReason.STOP_LOSS, -1.4)
    }

    @Test
    fun chanceUndRisikoNurBeiGueltigemPlan() {
        assertEquals(2.0, checkNotNull(long.riskReward(100.0)), DELTA)
        assertEquals(2.0, checkNotNull(short.riskReward(100.0)), DELTA)
        assertNull(long.riskReward(95.0))
        assertNull(long.riskReward(110.0))
        assertNull(short.riskReward(106.0))
    }

    /** 1.46 erscheint als 1:1.5 und muss darum genügen. */
    @Test
    fun mindestensEinsZuEinsKommaFuenf() {
        assertTrue(isRiskRewardSufficient(1.5))
        assertTrue(isRiskRewardSufficient(1.46))
        assertFalse(isRiskRewardSufficient(1.44))
        assertFalse(isRiskRewardSufficient(null))
    }

    @Test
    fun auftragWirdZurEroeffnungAusgefuehrtOderVerfaellt() {
        val calm = candle(101.0, 103.0, 99.0, 102.0)
        assertEquals(Fill(101.0, exit = null), long.advance(null, calm, close = false, isLast = false))
        assertNull(long.advance(null, candle(94.0, 96.0, 93.0, 95.0), close = false, isLast = false))
        assertNull(long.advance(null, candle(110.0, 112.0, 109.0, 111.0), close = false, isLast = false))
    }

    @Test
    fun einstiegUndAusstiegKoennenInDerselbenKerzeLiegen() {
        val fill = long.advance(null, candle(100.0, 101.0, 94.0, 96.0), close = false, isLast = false)
        assertEquals(Fill(100.0, Exit(95.0, ExitReason.STOP_LOSS)), fill)
    }

    @Test
    fun vonHandZurEroeffnungUndAmEndeZumSchluss() {
        val calm = candle(101.0, 103.0, 99.0, 102.0)
        val manual = long.advance(100.0, calm, close = true, isLast = false)
        assertEquals(Fill(100.0, Exit(101.0, ExitReason.MANUAL)), manual)
        val end = long.advance(100.0, calm, close = false, isLast = true)
        assertEquals(Fill(100.0, Exit(102.0, ExitReason.END_OF_DATA)), end)
    }

    @Test
    fun vorschlagNimmtDasLetzteTiefOderHoch() {
        val calm = List(15) { candle(100.0, 101.0, 99.0, 100.0) }
        val visible = calm + candle(100.0, 104.0, 97.0, 100.0) + calm.take(4)
        assertEquals(TradePlan(Direction.LONG, 97.0, 106.0), suggestPlan(Direction.LONG, visible))
        assertEquals(TradePlan(Direction.SHORT, 104.0, 92.0), suggestPlan(Direction.SHORT, visible))
    }

    /** Schliesst der Kurs genau am Tief, wäre der Abstand sonst null. */
    @Test
    fun vorschlagHaeltMindestensEineMittlereKerzeAbstand() {
        val visible = List(20) { candle(102.0, 104.0, 100.0, 100.0) }
        assertEquals(TradePlan(Direction.LONG, 96.0, 108.0), suggestPlan(Direction.LONG, visible))
        Direction.entries.forEach { assertTrue(suggestPlan(it, visible).isValidAt(100.0)) }
    }
}
