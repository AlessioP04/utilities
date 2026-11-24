package io.github.alessiop04.utilities.youtube.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore

/**
 * Salvataggio nella memoria condivisa (senza permessi da Android 10): i video in Film/Utilities, visibili
 * in galleria; gli audio in Musica/Utilities, visibili nelle app di musica.
 */
object MediaStoreFiles {
    private const val FOLDER = "Utilities"

    /** Dove trovare il file, detto come lo vede l'utente. */
    fun whereLabel(isVideo: Boolean) = if (isVideo) "in galleria, album «$FOLDER»" else "nella cartella Music/$FOLDER"

    /** Crea il file "in preparazione" (invisibile alle altre app finché non è pronto). */
    fun create(context: Context, name: String, output: Output): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, output.mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, (if (output.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_MUSIC) + "/" + FOLDER)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = if (output.isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        return context.contentResolver.insert(collection, values) ?: error("impossibile creare $name")
    }

    fun publish(context: Context, uri: Uri) {
        context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    }

    fun delete(context: Context, uri: Uri): Boolean = try {
        context.contentResolver.delete(uri, null, null) > 0
    } catch (_: SecurityException) {
        false
    }

    /** Il file esiste ancora? (l'utente può averlo cancellato dalla galleria) */
    fun exists(context: Context, uri: Uri): Boolean = try {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use { it.count > 0 } ?: false
    } catch (_: Exception) {
        false
    }
}
