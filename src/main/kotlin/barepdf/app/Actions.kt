package barepdf.app

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.widget.Toast
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PDF = "application/pdf"

fun sendFile(context: Context, uri: Uri, name: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType(PDF)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(name, uri)
    // Not Intent.createChooser: that always opens Android's own Sharesheet, while a plain
    // send opens the share menu the ROM provides.
    runCatching { context.startActivity(send) }
        .onFailure { Toast.makeText(context, "Couldn't send the file", Toast.LENGTH_SHORT).show() }
}

/** Saves a copy to the Downloads folder. MediaStore needs no permission for this. */
suspend fun download(context: Context, document: PdfDocument, name: String) {
    val saved = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, if (name.endsWith(".pdf", ignoreCase = true)) name else "$name.pdf")
                put(MediaStore.Downloads.MIME_TYPE, PDF)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val target = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
            try {
                checkNotNull(resolver.openOutputStream(target)).use(document::copyTo)
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(target, values, null, null)
            } catch (e: Exception) {
                resolver.delete(target, null, null)
                throw e
            }
        }.isSuccess
    }
    val message = if (saved) "Saved to Downloads" else "Download failed"
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

fun printDocument(context: Context, document: PdfDocument, name: String) {
    val adapter = object : PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            if (cancellationSignal.isCanceled) return callback.onLayoutCancelled()
            val info = PrintDocumentInfo.Builder(name)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(document.pageCount)
                .build()
            callback.onLayoutFinished(info, oldAttributes != newAttributes)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal,
            callback: WriteResultCallback,
        ) {
            thread {
                runCatching { ParcelFileDescriptor.AutoCloseOutputStream(destination.dup()).use(document::copyTo) }
                    .onSuccess { callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) }
                    .onFailure { callback.onWriteFailed(it.message) }
            }
        }
    }
    context.getSystemService(PrintManager::class.java).print(name, adapter, null)
}
