package barepdf.app

import android.graphics.RectF
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlinx.coroutines.Job

private const val MIN_ZOOM = 0.25f
private const val MAX_ZOOM = 8f

/**
 * Where the screen is looking. Pages are stacked vertically with [gap] between and around them,
 * so at zoom 1 they are as wide as the screen minus both side margins.
 * A point on screen is `content * zoom - offset`.
 */
@Stable
class Camera(private val ratios: FloatArray, private val gap: Float) {
    var viewport by mutableStateOf(IntSize.Zero)
        private set
    var zoom by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set

    /** Bumped on every movement, so the scroll handle knows when to show up. */
    var moves by mutableIntStateOf(0)
        private set

    /** The fling or zoom animation in progress, if any. */
    var motion: Job? = null

    /** Scroll speed of the fling in progress, in pixels per second. */
    var flingSpeed = Offset.Zero

    fun stop() {
        motion?.cancel()
    }

    /** Width of a page at zoom 1. */
    val pageWidth get() = (viewport.width - 2 * gap).coerceAtLeast(1f)

    var topInset = 0f
        private set
    private var bottomInset = 0f

    private val tops = FloatArray(ratios.size)
    private var contentHeight = 0f

    fun resize(size: IntSize, top: Float, bottom: Float) {
        if (size == viewport && top == topInset && bottom == bottomInset) return
        val first = viewport.width == 0
        val scale = if (first) 1f else size.width.toFloat() / viewport.width
        topInset = top
        bottomInset = bottom
        viewport = size
        var y = gap
        for (i in ratios.indices) {
            tops[i] = y
            y += pageWidth * ratios[i] + gap
        }
        contentHeight = y
        offset = clamp(if (first) Offset(0f, -top) else offset * scale, zoom)
    }

    private fun minY() = -topInset
    private fun maxY(zoom: Float) = max(minY(), contentHeight * zoom - viewport.height + bottomInset)

    private fun clamp(target: Offset, zoom: Float): Offset {
        val spare = viewport.width * zoom - viewport.width
        val x = if (spare <= 0f) spare / 2 else target.x.coerceIn(0f, spare)
        return Offset(x, target.y.coerceIn(minY(), maxY(zoom)))
    }

    /** Pans by [pan] and zooms by [factor] around [centroid]. */
    fun transform(centroid: Offset, pan: Offset, factor: Float) {
        val next = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val target = (offset + centroid) * (next / zoom) - centroid - pan
        zoom = next
        offset = clamp(target, next)
        moves++
    }

    fun scrollTo(target: Offset) {
        offset = clamp(target, zoom)
        moves++
    }

    val atTop get() = offset.y <= minY() + 1f
    val scrollable get() = maxY(zoom) - minY() > 1f
    val scrollFraction get() = if (scrollable) (offset.y - minY()) / (maxY(zoom) - minY()) else 0f

    fun scrollToFraction(fraction: Float) =
        scrollTo(Offset(offset.x, minY() + fraction.coerceIn(0f, 1f) * (maxY(zoom) - minY())))

    fun pageBounds(index: Int): RectF {
        val left = gap * zoom - offset.x
        val top = tops[index] * zoom - offset.y
        val width = pageWidth * zoom
        return RectF(left, top, left + width, top + width * ratios[index])
    }

    private fun pageAt(screenY: Float): Int {
        val found = tops.binarySearch((screenY + offset.y) / zoom)
        return (if (found >= 0) found else -found - 2).coerceIn(0, ratios.lastIndex)
    }

    fun visiblePages(): IntRange =
        if (viewport.width == 0) IntRange.EMPTY else pageAt(0f)..pageAt(viewport.height.toFloat())

    val currentPage: Int
        get() = when {
            viewport.width == 0 || atTop -> 0
            offset.y >= maxY(zoom) - 1f -> ratios.lastIndex
            else -> pageAt(viewport.height / 2f)
        }

    /** Brings a box, relative to its page, to the middle of the screen. */
    fun reveal(page: Int, box: RectF) {
        val x = gap + pageWidth * box.centerX()
        val y = tops[page] + pageWidth * ratios[page] * box.centerY()
        stop()
        scrollTo(Offset(x * zoom - viewport.width / 2f, y * zoom - viewport.height / 2f))
    }
}
