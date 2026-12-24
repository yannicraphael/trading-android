package ch.privat.chartcraft.data.user.backup

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Schützt vor dem Einlesen riesiger fremder Dateien. Eine Sicherung bleibt weit darunter. */
private const val MAX_BYTES = 20 * 1024 * 1024

/** Dateifehler kommen als [IOException], Datenbankfehler als `android.database.SQLException`. */
class BackupRepository(private val dao: BackupDao, private val now: () -> Long = System::currentTimeMillis) {

    /** Schreibt die Sicherung und liest sie zur Kontrolle wieder ein. Liefert den Zeitpunkt der Sicherung. */
    suspend fun export(openOutput: () -> OutputStream?, openInput: () -> InputStream?): Long =
        withContext(Dispatchers.IO) {
            val createdAt = now()
            val bytes = encodeBackup(dao.readAll(), createdAt).encodeToByteArray()
            (openOutput() ?: throw IOException("Datei lässt sich nicht schreiben")).use { it.write(bytes) }
            if (!readBytes(openInput).contentEquals(bytes)) throw IOException("Kontrolle fehlgeschlagen")
            createdAt
        }

    /** @throws InvalidBackupException wenn die Datei keine lesbare Sicherung ist */
    suspend fun read(openInput: () -> InputStream?): UserData = withContext(Dispatchers.IO) {
        decodeBackup(readBytes(openInput).decodeToString())
    }

    suspend fun preview(incoming: UserData): BackupChanges = changesFor(dao.readAll(), incoming)

    suspend fun import(incoming: UserData) = dao.merge(incoming)

    private fun readBytes(openInput: () -> InputStream?): ByteArray {
        val input = openInput() ?: throw IOException("Datei lässt sich nicht lesen")
        val bytes = input.use { it.readAtMost(MAX_BYTES + 1) }
        if (bytes.size > MAX_BYTES) throw InvalidBackupException(BackupProblem.NOT_A_BACKUP)
        return bytes
    }
}

/** `InputStream.readNBytes` gibt es erst ab Android 13. */
private fun InputStream.readAtMost(limit: Int): ByteArray {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (result.size() < limit) {
        val count = read(buffer, 0, minOf(buffer.size, limit - result.size()))
        if (count < 0) break
        result.write(buffer, 0, count)
    }
    return result.toByteArray()
}
