package ch.privat.chartcraft.data.books

import org.junit.Assert.assertEquals
import org.junit.Test

class BookFilesTest {
    @Test
    fun jederBereichFuehrtZuSeinerErstenSeite() {
        assertEquals(listOf("68-72" to 68, "97" to 97), startPages("68-72, 97"))
    }
}
