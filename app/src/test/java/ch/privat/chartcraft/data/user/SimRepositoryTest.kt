package ch.privat.chartcraft.data.user

import androidx.room3.Room
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.Exit
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.TradePlan
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SimRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var database: UserDatabase
    private lateinit var repository: SimRepository
    private var time = 0L
    private val plan = TradePlan(Direction.LONG, stopLoss = 95.0, takeProfit = 110.0)

    @Before
    fun open() {
        database = Room.databaseBuilder<UserDatabase>(name = File(folder.root, "user.db").path).buildUserDatabase()
        repository = SimRepository(database.simulator(), now = { ++time })
    }

    @After
    fun close() = database.close()

    @Test
    fun standUeberstehtDasEndeDerApp() = runBlocking {
        val run = repository.start("uebung-01", visibleCount = 60)
        val trade = repository.order(run.session, plan, listOf("trend", "volume"))
        val session = repository.reveal(run.session, finished = false, trade = trade.with(100.0, exit = null))
        database.close()
        open()
        val saved = repository.runs.first().single()
        assertEquals(session, saved.session)
        assertEquals(61, saved.session.visibleCount)
        assertEquals(59, saved.trades.single().decisionIndex)
        assertEquals(100.0, checkNotNull(saved.trades.single().entry), 0.0)
        assertEquals(listOf("trend", "volume"), saved.trades.single().checkedIds)
        assertNull(saved.trades.single().result)
    }

    @Test
    fun abgeschlosseneTradesErgebenEineSumme() = runBlocking {
        val run = repository.start("uebung-01", visibleCount = 60)
        val win = repository.order(run.session, plan, emptyList())
        val next = repository.reveal(run.session, false, win.with(100.0, Exit(110.0, ExitReason.TAKE_PROFIT)))
        val loss = repository.order(next, plan, emptyList())
        repository.reveal(next, true, loss.with(100.0, Exit(95.0, ExitReason.STOP_LOSS, ambiguous = true)))
        val saved = repository.runs.first().single()
        assertNotNull(saved.session.finishedAt)
        assertEquals(1.0, checkNotNull(saved.trades.sumOfResults()), 1e-9)
        assertTrue(saved.trades.last().ambiguous)
        assertNull(emptyList<SimTrade>().sumOfResults())
    }

    @Test
    fun derZweiteDurchgangGiltAlsWiederholung() = runBlocking {
        assertFalse(repository.start("uebung-01", 60).session.isRepeat)
        assertTrue(repository.start("uebung-01", 60).session.isRepeat)
        assertFalse(repository.start("uebung-02", 60).session.isRepeat)
    }

    @Test
    fun zeichnungenBleibenInDerReihenfolgeErhalten() = runBlocking {
        val id = repository.start("uebung-01", 60).session.id
        val points = listOf(Anchor(1, 90.0), Anchor(9, 100.0), Anchor(12, 95.0))
        val drawings = DrawingTool.entries.map { checkNotNull(repository.draw(id, it, points.take(it.points))) }
        assertEquals(drawings, repository.drawings(id))
        repository.removeDrawing(drawings.last().id)
        assertEquals(drawings.dropLast(1), repository.drawings(id))
        assertNull(repository.draw(id, DrawingTool.TREND_LINE, listOf(points[0], points[0])))
    }

    @Test
    fun unbekannteZeichnungWirdUebergangenAberNichtGeloescht() = runBlocking {
        val id = repository.start("uebung-01", 60).session.id
        database.simulator().addDrawing(SimDrawing("x", id, "NEU", """{"type":"NEU","id":"x"}""", 1))
        assertTrue(repository.drawings(id).isEmpty())
        assertEquals(1, database.simulator().drawings(id).size)
    }
}
