package ch.privat.chartcraft

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DebugBuildTest {
    /** Ohne eigene App-ID würde der Debug-Build die echte App samt Daten ersetzen wollen. */
    @Test
    fun debugBuildHatEigeneAppId() {
        assertEquals("ch.privat.chartcraft.debug", BuildConfig.APPLICATION_ID)
        assertTrue(BuildConfig.VERSION_NAME.endsWith("-debug"))
    }
}
