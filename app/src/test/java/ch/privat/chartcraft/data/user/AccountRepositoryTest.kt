package ch.privat.chartcraft.data.user

import androidx.room3.Room
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Exit
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.TradePlan
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AccountRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var database: UserDatabase
    private lateinit var accounts: AccountRepository
    private lateinit var simulator: SimRepository
    private var time = 0L
    private val request = OrderRequest(OrderType.MARKET, Direction.LONG, 20.0, 1, null, stopLoss = 95.0, takeProfit = 110.0)

    @Before
    fun open() {
        database = Room.databaseBuilder<UserDatabase>(name = File(folder.root, "user.db").path).buildUserDatabase()
        accounts = AccountRepository(database.accounts(), now = { ++time })
        simulator = SimRepository(database.simulator(), now = { ++time })
    }

    @After
    fun close() = database.close()

    private suspend fun live() = accounts.ledger(AccountKind.LIVE).first()

    private suspend fun replay() = accounts.ledger(AccountKind.REPLAY).first()

    @Test
    fun positionUeberstehtDasEndeDerApp() = runBlocking {
        assertNotNull(accounts.place(live(), listOf(request), price = 100.0))
        database.close()
        open()
        val position = live().open.single()
        assertEquals(20.0, position.quantity, 1e-9)
        val closed = position.closed(110.0, ExitReason.TAKE_PROFIT, at = 50)
        accounts.save(live(), LedgerChange(positions = listOf(closed)))
        assertTrue(live().open.isEmpty())
        assertEquals(10_000 + 200 - 4.2, live().balance, 1e-9)
        assertEquals("Replay bleibt unberührt", 10_000.0, replay().balance, 0.0)
    }

    @Test
    fun ohneVerfuegbaresGeldOeffnetSichNichts() = runBlocking {
        assertNotNull(accounts.place(live(), listOf(request.copy(quantity = 99.0)), 100.0))
        assertNull(accounts.place(live(), listOf(request), 100.0))
        assertEquals(1, live().positions.size)
    }

    /** Eine Kursprüfung mit altem Stand darf eine inzwischen geschlossene Position nicht wieder öffnen. */
    @Test
    fun gleichzeitigeAenderungenUeberschreibenEinanderNicht() = runBlocking {
        accounts.place(live(), listOf(request), 100.0)
        val reading = CompletableDeferred<Unit>()
        val check = launch {
            accounts.edit(AccountKind.LIVE) { ledger ->
                reading.complete(Unit)
                delay(100)
                accounts.save(ledger, LedgerChange(positions = ledger.open.map { it.copy(highest = 105.0) }))
            }
        }
        reading.await()
        accounts.edit(AccountKind.LIVE) { ledger ->
            val closed = ledger.open.single().closed(104.0, ExitReason.MANUAL, at = 50)
            accounts.save(ledger, LedgerChange(positions = listOf(closed)))
        }
        check.join()
        assertTrue(live().open.isEmpty())
        assertEquals("der Stand der Prüfung bleibt erhalten", 105.0, live().closed.single().highest)
    }

    @Test
    fun replayUndSeinStandWerdenZusammenGespeichert() = runBlocking {
        val ledger = replay()
        val session = ReplaySession("r1", ledger.account.id, "btcusd-4h", "4h", 100, 100, true, 1, null, 1)
        accounts.save(ledger, LedgerChange(), session)
        assertNotNull(accounts.place(replay(), listOf(request.copy(type = OrderType.LIMIT, trigger = 98.0)), 100.0, 104, "r1"))
        assertEquals("r1", replay().pending.single().replayId)
        assertEquals(100L, database.accounts().openReplay(ledger.account.id)?.currentTime)
        accounts.save(replay(), LedgerChange(), session.copy(currentTime = 104, finishedAt = 9))
        assertNull(database.accounts().openReplay(ledger.account.id))
    }

    @Test
    fun tradeAusEinerUebungWirdEinmalGebucht() = runBlocking {
        val run = simulator.start("uebung-01", 60)
        val order = simulator.order(run.session, TradePlan(Direction.LONG, 95.0, 110.0), emptyList())
        assertNull(accounts.bookingFor(order, "uebung-01", 0.01))
        val filled = order.with(100.0, exit = null)
        val session = simulator.reveal(run.session, false, filled, accounts.bookingFor(filled, "uebung-01", 0.01))
        assertTrue(replay().open.isEmpty())
        assertEquals(10_000.0, replay().balance, 0.0)
        val closed = filled.with(100.0, Exit(95.0, ExitReason.STOP_LOSS))
        // Das Risiko lässt sich während des Trades ändern, die Stückzahl bleibt trotzdem.
        simulator.reveal(session, true, closed, accounts.bookingFor(closed, "uebung-01", 0.02))
        val booked = replay().closed.single()
        assertEquals(order.id, booked.id)
        assertEquals(-100 - 3.9, checkNotNull(booked.result), 1e-9)
        assertEquals(setOf(order.id), accounts.exercisePositions.first().keys)
        assertTrue(live().positions.isEmpty())
    }

    /** K2 */
    @Test
    fun neustartBehaeltDasAlteKontoUndLaesstDasAndereInRuhe() = runBlocking {
        accounts.place(live(), listOf(request), 100.0)
        accounts.deposit(replay(), 500.0)
        assertEquals(10_500.0, replay().balance, 0.0)
        val before = live()
        accounts.restart(replay())
        assertEquals(2, replay().account.number)
        assertEquals(10_000.0, replay().balance, 0.0)
        assertEquals(before, live())
        accounts.restart(live())
        assertTrue(live().positions.isEmpty())
        assertEquals(1, database.backup().positions().size)
        assertEquals(1, database.backup().deposits().size)
    }
}
