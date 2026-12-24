package ch.privat.chartcraft.data.user

import androidx.room3.Room
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Exit
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.TradePlan
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DemoRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var database: UserDatabase
    private lateinit var demo: DemoRepository
    private lateinit var simulator: SimRepository
    private var time = 0L
    private val plan = TradePlan(Direction.LONG, stopLoss = 95.0, takeProfit = 110.0)

    @Before
    fun open() {
        database = Room.databaseBuilder<UserDatabase>(name = File(folder.root, "user.db").path).buildUserDatabase()
        demo = DemoRepository(database.demo(), now = { ++time })
        simulator = SimRepository(database.simulator(), now = { ++time })
    }

    @After
    fun close() = database.close()

    @Test
    fun positionUeberstehtDasEndeDerApp() = runBlocking {
        assertTrue(demo.openLive(demo.ledger.first(), plan, price = 100.0, riskShare = 0.01))
        database.close()
        open()
        val position = demo.ledger.first().open.single()
        assertEquals(20.0, position.quantity, 1e-9)
        demo.update(listOf(position.closed(110.0, ExitReason.TAKE_PROFIT, at = 50)))
        val ledger = demo.ledger.first()
        assertTrue(ledger.open.isEmpty())
        assertEquals(10_000 + 200 - 4.2, ledger.balance, 1e-9)
    }

    @Test
    fun ohneVerfuegbaresGeldOeffnetSichNichts() = runBlocking {
        val tight = plan.copy(stopLoss = 99.99)
        assertTrue(demo.openLive(demo.ledger.first(), tight, 100.0, 0.02))
        val full = demo.ledger.first()
        assertTrue(full.available < 20)
        assertFalse(demo.openLive(full.copy(trades = full.trades + full.trades), tight, 100.0, 0.02))
    }

    @Test
    fun tradeAusDemSimulatorWirdEinmalGebucht() = runBlocking {
        val run = simulator.start("uebung-01", 60)
        val order = simulator.order(run.session, plan, emptyList())
        assertNull(demo.bookingFor(order, "uebung-01", 0.01))
        val filled = order.with(100.0, exit = null)
        val session = simulator.reveal(run.session, false, filled, demo.bookingFor(filled, "uebung-01", 0.01))
        val running = demo.ledger.first()
        assertTrue(running.open.isEmpty())
        assertEquals(10_000.0, running.balance, 0.0)
        val closed = filled.with(100.0, Exit(95.0, ExitReason.STOP_LOSS))
        // Das Risiko lässt sich während des Trades ändern, die Stückzahl bleibt trotzdem.
        simulator.reveal(session, true, closed, demo.bookingFor(closed, "uebung-01", 0.02))
        val booked = demo.ledger.first().closed.single()
        assertEquals(order.id, booked.id)
        assertEquals(-100 - 3.9, checkNotNull(booked.result), 1e-9)
        assertEquals(setOf(order.id), demo.simulatorTrades.first().keys)
    }

    @Test
    fun neustartBehaeltDasAlteKonto() = runBlocking {
        demo.openLive(demo.ledger.first(), plan, 100.0, 0.01)
        demo.restart(demo.ledger.first())
        val ledger = demo.ledger.first()
        assertEquals(2, ledger.account.number)
        assertTrue(ledger.trades.isEmpty())
        assertEquals(1, database.backup().demoTrades().size)
    }
}
