package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.data.user.backup.folderName
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupFolderTest {
    @Test
    fun ordnerHeisstWieImDateimanager() {
        assertEquals("Documents/ChartCraft", folderName("primary:Documents/ChartCraft"))
        assertEquals("Speicherkarte ohne Unterordner", "1A2B-3C4D", folderName("1A2B-3C4D:"))
        assertEquals("andere Datei-Apps", "ordner", folderName("ordner"))
    }
}
