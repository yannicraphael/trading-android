package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.content.ContentRepository
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.Mistake
import ch.privat.chartcraft.domain.Setup
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterLinksTest {
    @Test
    fun jedesVerlinkteKapitelGibtEs() {
        val linked = Indicator.entries.map { it.chapterId } + DrawingTool.entries.map { it.chapterId } +
            Mistake.entries.map { it.chapterId } + Setup.entries.map { it.chapterId } +
            listOf(ORDER_CHAPTER, STOP_CHAPTER, LEVERAGE_CHAPTER)
        val content = ContentRepository { File("src/main/assets", it).inputStream() }
        val chapters = runBlocking { content.loadCards() }.map { it.id }
        assertEquals(emptySet<String>(), linked.toSet() - chapters.toSet())
    }
}
