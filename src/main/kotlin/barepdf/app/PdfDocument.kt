package barepdf.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.graphics.pdf.PdfRendererPreV
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.ext.SdkExtensions
import java.io.Closeable
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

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
    private var textRenderer: PdfRendererPreV? = null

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
    @SuppressLint("NewApi")
    @Synchronized
    fun search(index: Int, query: String): List<List<RectF>> {
        if (closed || !canSearch) return emptyList()

        fun relative(boxes: List<RectF>, width: Int, height: Int) =
            boxes.map { RectF(it.left / width, it.top / height, it.right / width, it.bottom / height) }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            renderer.openPage(index).use { page ->
                page.searchText(query).map { relative(it.bounds, page.width, page.height) }
            }
        } else {
            val preV = textRenderer ?: PdfRendererPreV(file.dup()).also { textRenderer = it }
            preV.openPage(index).use { page ->
                page.searchText(query).map { relative(it.bounds, page.width, page.height) }
            }
        }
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

    @SuppressLint("NewApi")
    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        textRenderer?.close()
        renderer.close()
    }

    companion object {
        private const val MAX_PAGE_PIXELS = 6_000_000f

        /** Text search comes with the system: Android 15, or 12+ with current Google Play system updates. */
        val canSearch: Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM ||
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 13

        fun open(context: Context, uri: Uri): PdfDocument {
            val file = openSeekable(context, uri)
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
