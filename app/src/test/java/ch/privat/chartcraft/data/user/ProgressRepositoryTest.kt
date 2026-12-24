package ch.privat.chartcraft.data.user

import androidx.room3.Room
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProgressRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun verstandenLaesstSichSetzenUndZuruecknehmen() = withDatabase { progress ->
        assertEquals(emptySet<String>(), progress.understoodCardIds.first())
        progress.setUnderstood("double-top", true)
        progress.setUnderstood("fakeout", true)
        assertEquals(setOf("double-top", "fakeout"), progress.understoodCardIds.first())
        progress.setUnderstood("fakeout", false)
        assertEquals(setOf("double-top"), progress.understoodCardIds.first())
    }

    @Test
    fun fortschrittUeberstehtDasSchliessenDerDatenbank() {
        withDatabase { it.setUnderstood("double-top", true) }
        withDatabase { assertEquals(setOf("double-top"), it.understoodCardIds.first()) }
    }

    private fun withDatabase(block: suspend (ProgressRepository) -> Unit) {
        val path = File(folder.root, "user.db").path
        val database = Room.databaseBuilder<UserDatabase>(name = path).buildUserDatabase()
        try {
            runBlocking { block(ProgressRepository(database.cardProgress())) }
        } finally {
            database.close()
        }
    }
}
