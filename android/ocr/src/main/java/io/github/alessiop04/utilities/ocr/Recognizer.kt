package io.github.alessiop04.utilities.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.sdkinternal.MlKitContext
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import io.github.alessiop04.utilities.util.FriendlyException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Riconoscimento del testo con ML Kit, tutto sul telefono. Il modello lo forniscono i Google Play services:
 * la prima volta va scaricato (pochi MB), poi funziona anche senza internet.
 */
object Recognizer {
    /** Lato lungo massimo dell'immagine analizzata: oltre non migliora il risultato, solo i tempi. */
    private const val MAX_SIDE = 3000

    @Volatile
    private var client: TextRecognizer? = null

    private fun client(context: Context): TextRecognizer = client ?: synchronized(this) {
        client ?: run {
            MlKitContext.initializeIfNeeded(context.applicationContext)
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).also { client = it }
        }
    }

    /** Si assicura che il modello sia sul telefono; [onProgress] riceve l'avanzamento del primo download. */
    suspend fun prepare(context: Context, onProgress: (Float?) -> Unit) {
        val recognizer = client(context)
        val modules = ModuleInstall.getClient(context)
        val available = try {
            modules.areModulesAvailable(recognizer).await().areModulesAvailable()
        } catch (e: Exception) {
            throw FriendlyException("Il riconoscimento del testo richiede i Google Play services aggiornati.", e)
        }
        if (available) return
        onProgress(null)
        val finished = CompletableDeferred<Unit>()
        val listener = InstallStatusListener { update ->
            when (update.installState) {
                InstallState.STATE_COMPLETED -> finished.complete(Unit)
                InstallState.STATE_FAILED, InstallState.STATE_CANCELED -> finished.completeExceptionally(
                    FriendlyException("Download del riconoscimento del testo non riuscito: controlla la connessione e riprova."),
                )
                else -> update.progressInfo?.takeIf { it.totalBytesToDownload > 0 }?.let {
                    onProgress(it.bytesDownloaded.toFloat() / it.totalBytesToDownload)
                }
            }
        }
        try {
            val response = modules.installModules(ModuleInstallRequest.newBuilder().addApi(recognizer).setListener(listener).build()).await()
            if (!response.areModulesAlreadyInstalled()) withTimeout(5 * 60_000) { finished.await() }
        } finally {
            modules.unregisterListener(listener)
        }
    }

    suspend fun read(context: Context, bitmap: Bitmap): List<Block> {
        val text = client(context).process(InputImage.fromBitmap(bitmap, 0)).await()
        return text.textBlocks.map { b ->
            val box = b.boundingBox
            Block(b.lines.map { it.text }, box?.left ?: 0, box?.top ?: 0, box?.right ?: 0, box?.bottom ?: 0)
        }
    }

    /** Carica l'immagine già raddrizzata (EXIF) e ridimensionata. */
    suspend fun decode(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val longSide = maxOf(info.size.width, info.size.height)
                if (longSide > MAX_SIDE) {
                    val scale = MAX_SIDE.toFloat() / longSide
                    decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // ML Kit non legge le bitmap "hardware"
            }
        } catch (e: Exception) {
            throw FriendlyException("Non riesco ad aprire questa immagine.", e)
        }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
        addOnCanceledListener { cont.cancel() }
    }
}
