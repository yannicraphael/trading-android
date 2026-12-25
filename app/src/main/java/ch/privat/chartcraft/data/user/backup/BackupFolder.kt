package ch.privat.chartcraft.data.user.backup

import android.content.ContentResolver
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val KEY = "backupFolder"
private const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

/** Den Ordner gibt es nicht mehr, oder Android hat die Erlaubnis dafür entzogen. */
class FolderLostException(cause: Exception? = null) : IOException("Ordner nicht erreichbar", cause)

/** Ordner, in den die App ohne weitere Auswahl sichert. Gehört zum Gerät und steht nicht in der Sicherungsdatei. */
class BackupFolder(private val files: ContentResolver, private val preferences: SharedPreferences) {

    private val uri: Uri? get() = preferences.getString(KEY, null)?.let(Uri::parse)

    /** Zum Beispiel «Documents/ChartCraft». null, solange kein Ordner gewählt ist. */
    val name: String? get() = uri?.let { folderName(DocumentsContract.getTreeDocumentId(it)) }

    /** @throws SecurityException wenn Android den Zugriff nicht dauerhaft erlaubt */
    fun use(folder: Uri) {
        files.takePersistableUriPermission(folder, ACCESS)
        uri?.takeIf { it != folder }?.let(::release)
        preferences.edit().putString(KEY, folder.toString()).apply()
    }

    fun forget() {
        uri?.let(::release)
        preferences.edit().remove(KEY).apply()
    }

    /**
     * Legt eine neue Datei an und füllt sie mit [write]. Misslingt das, bleibt keine halbe Datei zurück.
     *
     * @throws FolderLostException wenn der Ordner fehlt
     */
    suspend fun <T> create(fileName: String, write: suspend (Uri) -> T): T = withContext(Dispatchers.IO) {
        val tree = uri ?: throw FolderLostException()
        val folder = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        requireFolder(folder)
        val file = DocumentsContract.createDocument(files, folder, "application/json", fileName)
            ?: throw IOException("Datei lässt sich nicht anlegen")
        var isWritten = false
        try {
            write(file).also { isWritten = true }
        } finally {
            if (!isWritten) delete(file)
        }
    }

    private fun requireFolder(folder: Uri) {
        val isThere = try {
            files.query(folder, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)
                ?.use { it.moveToFirst() } == true
        } catch (e: SecurityException) {
            throw FolderLostException(e)
        } catch (e: IllegalArgumentException) {
            // So meldet Android einen gelöschten Ordner.
            throw FolderLostException(e)
        }
        if (!isThere) throw FolderLostException()
    }

    private fun delete(file: Uri) {
        try {
            DocumentsContract.deleteDocument(files, file)
        } catch (e: FileNotFoundException) {
            Log.w("ChartCraft", "Unvollständige Sicherung war schon weg", e)
        } catch (e: SecurityException) {
            Log.w("ChartCraft", "Unvollständige Sicherung bleibt liegen", e)
        } catch (e: IllegalArgumentException) {
            Log.w("ChartCraft", "Unvollständige Sicherung bleibt liegen", e)
        }
    }

    private fun release(folder: Uri) {
        try {
            files.releasePersistableUriPermission(folder, ACCESS)
        } catch (_: SecurityException) {
            // Die Erlaubnis gab es schon nicht mehr.
        }
    }
}

/** Android nennt Ordner «primary:Documents/ChartCraft». Der Teil vor dem Doppelpunkt ist der Speicher. */
internal fun folderName(documentId: String): String = documentId.substringAfter(':').ifEmpty { documentId.substringBefore(':') }
