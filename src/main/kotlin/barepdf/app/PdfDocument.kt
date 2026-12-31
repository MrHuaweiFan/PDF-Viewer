package barepdf.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import io.legere.pdfiumandroid.PdfPage
import io.legere.pdfiumandroid.PdfiumCore
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import io.legere.pdfiumandroid.PdfDocument as TextDocument

/** Thread-safe wrapper around the platform renderer, which only allows one open page at a time. */
class PdfDocument private constructor(
    private val file: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
) : Closeable {

    /** Height divided by width of every page. */
    val pageRatios = FloatArray(renderer.pageCount) { index ->
        renderer.openPage(index).use { it.height.toFloat() / it.width }
    }
    val pageCount get() = pageRatios.size

    private var closed = false
    private var textDocument: TextDocument? = null

    @Synchronized
    fun renderPage(index: Int, width: Int): Bitmap? {
        if (closed) return null
        val ratio = pageRatios[index]
        // Very tall pages are rendered smaller to keep memory bounded.
        val safeWidth = min(width.toFloat(), sqrt(MAX_PAGE_PIXELS / ratio)).toInt().coerceAtLeast(1)
        val height = (safeWidth * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createBitmap(safeWidth, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            bitmap.eraseColor(Color.WHITE)
            renderer.openPage(index).use { it.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
        }
    }

    /** Renders what is on screen at full resolution. [pages] maps page index to its bounds on screen. */
    @Synchronized
    fun renderViewport(width: Int, height: Int, pages: List<Pair<Int, RectF>>): Bitmap? {
        if (closed) return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paper = Paint().apply { color = Color.WHITE }
        for ((index, bounds) in pages) {
            val clip = Rect().also(bounds::round)
            if (!clip.intersect(0, 0, width, height)) continue
            canvas.drawRect(clip, paper)
            renderer.openPage(index).use { page ->
                val matrix = Matrix().apply {
                    setScale(bounds.width() / page.width, bounds.height() / page.height)
                    postTranslate(bounds.left, bounds.top)
                }
                page.render(bitmap, clip, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
        return bitmap
    }

    /** Matches of [query] on a page. Each match is a list of boxes, relative to the page size (0..1). */
    @Synchronized
    fun search(index: Int, query: String): List<List<RectF>> {
        if (closed) return emptyList()
        // The system only searches on recent versions, so the bundled PDFium does it everywhere.
        val document = textDocument ?: PdfiumCore().newDocument(file.dup()).also { textDocument = it }
        return document.openPage(index)?.use { page ->
            page.openTextPage().use { text ->
                val find = text.findStart(query, emptySet(), 0) ?: return@use emptyList()
                find.use {
                    buildList {
                        while (find.findNext()) {
                            val rects = text.textPageCountRects(find.getSchResultIndex(), find.getSchCount())
                            add((0 until rects).mapNotNull(text::textPageGetRect).map { relative(page, it) })
                        }
                    }
                }
            }
        }.orEmpty()
    }

    /** From PDF coordinates to fractions of the page as displayed, rotation and cropping included. */
    private fun relative(page: PdfPage, box: RectF): RectF {
        val mapped = page.mapRectToDevice(0, 0, SEARCH_SCALE, SEARCH_SCALE, 0, box).apply { sort() }
        val scale = SEARCH_SCALE.toFloat()
        return RectF(mapped.left / scale, mapped.top / scale, mapped.right / scale, mapped.bottom / scale)
    }

    /** Copies the original bytes, without touching the file position the renderer relies on. */
    fun copyTo(output: OutputStream) {
        val copy = synchronized(this) {
            check(!closed)
            file.dup()
        }
        ParcelFileDescriptor.AutoCloseInputStream(copy).use { input ->
            val buffer = ByteBuffer.allocate(64 * 1024)
            var position = 0L
            while (true) {
                buffer.clear()
                val read = input.channel.read(buffer, position)
                if (read < 0) break
                output.write(buffer.array(), 0, read)
                position += read
            }
        }
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        textDocument?.close()
        renderer.close()
    }

    companion object {
        private const val MAX_PAGE_PIXELS = 6_000_000f
        private const val SEARCH_SCALE = 100_000

        fun open(context: Context, uri: Uri): PdfDocument {
            // Only the renderer's SecurityException means a password; this one means no access.
            val file = try {
                openSeekable(context, uri)
            } catch (e: SecurityException) {
                throw IOException(e)
            }
            return try {
                PdfDocument(file, PdfRenderer(file))
            } catch (e: Exception) {
                file.close()
                throw e
            }
        }

        /**
         * The renderer needs random access. Providers that only stream are buffered into a
         * temporary file which is unlinked right away, so nothing stays on disk.
         */
        private fun openSeekable(context: Context, uri: Uri): ParcelFileDescriptor {
            val source = checkNotNull(context.contentResolver.openFileDescriptor(uri, "r"))
            if (source.statSize >= 0) return source
            val temp = File.createTempFile("stream", ".pdf", context.cacheDir)
            try {
                ParcelFileDescriptor.AutoCloseInputStream(source).use { input ->
                    temp.outputStream().use { input.copyTo(it) }
                }
                return ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
            } finally {
                temp.delete()
            }
        }
    }
}
