package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.data.market.MarketException
import ch.privat.chartcraft.data.market.MarketProblem
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.PriceSeries
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MINUTE = 60_000L

class AlertRepositoryTest {
    /** Verhält sich wie die Abfragen in [AlertDao]. */
    private class FakeDao : AlertDao {
        val rows = MutableStateFlow(emptyMap<String, PriceAlert>())

        override fun observe(): Flow<List<PriceAlert>> = rows.map { it.values.sortedByDescending(PriceAlert::price) }

        override suspend fun open() = rows.value.values.filter { it.firedAt == null }

        override suspend fun save(alert: PriceAlert) {
            rows.value += alert.id to alert
        }

        override suspend fun remove(id: String) {
            rows.value -= id
        }

        private fun waiting(id: String, updatedAt: Long) =
            rows.value[id]?.takeIf { it.firedAt == null && it.updatedAt == updatedAt }

        override suspend fun fire(id: String, updatedAt: Long, at: Long, now: Long): Int {
            save((waiting(id, updatedAt) ?: return 0).copy(firedAt = at, updatedAt = now))
            return 1
        }

        override suspend fun checked(id: String, updatedAt: Long, until: Long) {
            waiting(id, updatedAt)?.let { save(it.copy(checkedUntil = until)) }
        }
    }

    private val dao = FakeDao()
    private var time = 0L
    private var candles: List<Pair<Long, Candle>>? = emptyList()
    private var loads = 0
    private val alerts = AlertRepository(
        dao = dao,
        candlesSince = {
            loads++
            val found = candles ?: throw MarketException(MarketProblem.OFFLINE)
            PriceSeries(found.map { it.second }, found.map { it.first }, MINUTE)
        },
        now = { time },
        newId = { "a${dao.rows.value.size + 1}" },
    )

    private fun candle(low: Double, high: Double) = Candle(low, high, low, high, 1)

    private val single get() = dao.rows.value.values.single()

    @Test
    fun kurzBeruehrterKursLoestAuchBeiGeschlossenerAppAus() = runBlocking {
        alerts.add(price = 110.0, current = 100.0)
        time = 15 * MINUTE
        candles = listOf(
            MINUTE to candle(99.0, 105.0),
            2 * MINUTE to candle(104.0, 111.0),
            3 * MINUTE to candle(98.0, 101.0),
        )
        assertEquals(listOf(110.0), alerts.check().map { it.price })
        assertEquals(2 * MINUTE, single.firedAt)
        assertTrue("Er meldet sich nur einmal", alerts.check().isEmpty())
        assertFalse(alerts.hasOpen())
    }

    @Test
    fun alarmNachUntenWartetAufDasTief() = runBlocking {
        alerts.add(price = 90.0, current = 100.0)
        time = 15 * MINUTE
        candles = listOf(MINUTE to candle(91.0, 120.0))
        assertTrue(alerts.check().isEmpty())
        candles = listOf(MINUTE to candle(90.0, 95.0))
        assertEquals(1, alerts.check().size)
    }

    @Test
    fun wasVorDemAlarmWarZaehltNicht() = runBlocking {
        time = MINUTE + 1
        alerts.add(price = 110.0, current = 100.0)
        time = 15 * MINUTE
        candles = listOf(MINUTE to candle(99.0, 115.0), 2 * MINUTE to candle(99.0, 101.0))
        assertTrue(alerts.check().isEmpty())
        assertEquals("Die laufende Kerze kommt nochmals dran", 2 * MINUTE, single.checkedUntil)
    }

    @Test
    fun beiOffenerAppGenuegtDerAktuelleKurs() = runBlocking {
        alerts.add(price = 110.0, current = 100.0)
        time = MINUTE
        assertTrue(alerts.check(109.0).isEmpty())
        assertEquals(1, alerts.check(110.5).size)
        assertEquals("Ohne Verlauf", 0, loads)
    }

    @Test
    fun ohneNetzGiltBeiOffenerAppDerKursUndSonstWirdSpaeterNachgeholt() = runBlocking {
        alerts.add(price = 110.0, current = 100.0)
        time = 60 * MINUTE
        candles = null
        assertTrue(runCatching { alerts.check() }.exceptionOrNull() is MarketException)
        assertEquals(0L, single.checkedUntil)
        assertEquals(1, alerts.check(111.0).size)
    }

    @Test
    fun geaenderterAlarmWartetWiederInDieRichtigeRichtung() = runBlocking {
        alerts.add(price = 110.0, current = 100.0)
        time = MINUTE
        alerts.check(110.0)
        time = 2 * MINUTE
        alerts.change(single, price = 105.0, current = 112.0)
        assertNull(single.firedAt)
        assertFalse(single.above)
        assertEquals(0L, single.createdAt)
        alerts.remove(single.id)
        assertTrue(dao.rows.value.isEmpty())
    }
}
