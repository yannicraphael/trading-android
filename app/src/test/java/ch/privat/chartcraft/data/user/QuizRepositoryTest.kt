package ch.privat.chartcraft.data.user

import androidx.room3.Room
import ch.privat.chartcraft.data.content.parseQuestions
import ch.privat.chartcraft.domain.Topic
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class QuizRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var database: UserDatabase
    private lateinit var repository: QuizRepository
    private var time = 0L
    private val questions = parseQuestions(File("src/main/assets/content/questions.json").readText())
    private val question = questions.first { it.topic == Topic.FORMATIONS }

    @Before
    fun open() {
        database = Room.databaseBuilder<UserDatabase>(name = File(folder.root, "user.db").path).buildUserDatabase()
        repository = QuizRepository(database.quiz(), now = { ++time })
    }

    @After
    fun close() = database.close()

    @Test
    fun angefangenesQuizLaesstSichWeiterfuehrenBisEsBeendetIst() = runBlocking {
        assertNull(repository.resume())
        val run = repository.start(listOf(question.id, "x"))
        val answer = repository.answer(run.sessionId, question, question.correctId)
        assertTrue(answer.correct)
        assertEquals(run.copy(answers = listOf(answer)), repository.resume())
        repository.finish(run.sessionId)
        assertNull(repository.resume())
    }

    @Test
    fun dieselbeFrageZaehltProDurchgangNurEinmal() = runBlocking {
        val run = repository.start(listOf(question.id))
        repository.answer(run.sessionId, question, null)
        assertTrue(runCatching { repository.answer(run.sessionId, question, question.correctId) }.isFailure)
        assertEquals(1, repository.resume()?.answers?.size)
    }

    @Test
    fun lernstandNimmtDieNeuestenZwanzigAntworten() = runBlocking {
        repeat(25) { index ->
            val run = repository.start(listOf(question.id))
            repository.answer(run.sessionId, question, if (index < 5) null else question.correctId)
        }
        val recent = repository.recentAnswers.first()
        assertEquals(List(20) { true }, recent[Topic.FORMATIONS])
        assertEquals(emptyList<Boolean>(), recent[Topic.ELLIOTT])
        assertEquals(LastAnswer(question.id, correct = true, answeredAt = time), repository.lastAnswers()[question.id])
    }
}
