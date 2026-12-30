package barepdf.app

import android.graphics.RectF
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_PAGE_WIDTH = 1440
private const val DOUBLE_TAP_ZOOM = 2.5f

/** A search result: the page it is on and the boxes that highlight it. */
class Match(val page: Int, val boxes: List<RectF>)

/** A full resolution snapshot of the screen, taken at [zoom] and [offset]. */
private class Snapshot(val image: ImageBitmap, val zoom: Float, val offset: Offset)

@Composable
fun PdfPages(
    document: PdfDocument,
    camera: Camera,
    matches: List<Match>,
    selected: Match?,
    onTap: () -> Unit,
    onPullPastTop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pages = remember(document) { mutableStateMapOf<Int, ImageBitmap>() }
    var snapshot by remember(document, camera.viewport) { mutableStateOf<Snapshot?>(null) }
    val scope = rememberCoroutineScope()
    val motion = remember { arrayOfNulls<Job>(1) }
    val tap by rememberUpdatedState(onTap)
    val pull by rememberUpdatedState(onPullPastTop)

    // Low cost bitmaps of the pages around the screen, shown while moving.
    LaunchedEffect(document, camera.viewport.width) {
        pages.clear()
        val width = min(camera.viewport.width, MAX_PAGE_WIDTH)
        if (width == 0) return@LaunchedEffect
        snapshotFlow { camera.visiblePages() }.distinctUntilChanged().collect { visible ->
            val wanted = (visible.first - 1).coerceAtLeast(0)..(visible.last + 1).coerceAtMost(document.pageCount - 1)
            pages.keys.retainAll { it in wanted }
            for (index in visible + wanted.filter { it !in visible }) {
                if (index in pages) continue
                val bitmap = withContext(Dispatchers.IO) { document.renderPage(index, width) } ?: continue
                pages[index] = bitmap.asImageBitmap()
            }
        }
    }

    // Once things settle, a sharp render of exactly what is visible.
    LaunchedEffect(document, camera.viewport) {
        val size = camera.viewport
        if (size.width == 0) return@LaunchedEffect
        snapshotFlow { camera.zoom to camera.offset }.collectLatest { (zoom, offset) ->
            delay(150)
            val bounds = camera.visiblePages().map { it to camera.pageBounds(it) }
            val bitmap = withContext(Dispatchers.IO) { document.renderViewport(size.width, size.height, bounds) }
            if (bitmap != null) snapshot = Snapshot(bitmap.asImageBitmap(), zoom, offset)
        }
    }

    Canvas(
        modifier
            .fillMaxSize()
            .semantics { contentDescription = "PDF pages" }
            .pointerInput(camera) {
                detectTapGestures(
                    onTap = { tap() },
                    onDoubleTap = { position ->
                        val target = if (camera.zoom > 1.05f) 1f else DOUBLE_TAP_ZOOM
                        motion[0]?.cancel()
                        motion[0] = scope.launch {
                            animate(camera.zoom, target) { value, _ ->
                                camera.transform(position, Offset.Zero, value / camera.zoom)
                            }
                        }
                    },
                )
            }
            .pointerInput(camera) {
                val decay = exponentialDecay<Offset>(frictionMultiplier = 0.5f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Touching a moving page stops it, and does not count as a tap.
                    if (motion[0]?.isActive == true) down.consume()
                    motion[0]?.cancel()

                    val velocity = VelocityTracker()
                    velocity.addPointerInputChange(down)
                    var moving = false
                    var pinched = false
                    var slopPan = Offset.Zero
                    var slopZoom = 1f

                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.size > 1) pinched = true
                        event.changes.firstOrNull { it.id == down.id }?.let(velocity::addPointerInputChange)
                        if (event.changes.none { it.pressed }) break

                        val pan = event.calculatePan()
                        val factor = event.calculateZoom()
                        if (!moving) {
                            slopPan += pan
                            slopZoom *= factor
                            val zoomMotion = abs(1 - slopZoom) * event.calculateCentroidSize(useCurrent = false)
                            moving = slopPan.getDistance() > viewConfiguration.touchSlop ||
                                zoomMotion > viewConfiguration.touchSlop
                        }
                        if (moving) {
                            if (pan != Offset.Zero || factor != 1f) {
                                if (pan.y > 0 && factor == 1f && camera.atTop) pull()
                                camera.transform(event.calculateCentroid(useCurrent = false), pan, factor)
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    }

                    if (moving && !pinched) {
                        val speed = velocity.calculateVelocity()
                        motion[0] = scope.launch {
                            AnimationState(
                                Offset.VectorConverter,
                                initialValue = camera.offset,
                                initialVelocity = Offset(-speed.x, -speed.y),
                            ).animateDecay(decay) { camera.scrollTo(value) }
                        }
                    }
                }
            },
    ) {
        val visible = camera.visiblePages()
        for (index in visible) {
            val bounds = camera.pageBounds(index)
            val corner = IntOffset(bounds.left.roundToInt(), bounds.top.roundToInt())
            val size = IntSize(bounds.width().roundToInt(), bounds.height().roundToInt())
            val page = pages[index]
            if (page == null) {
                drawRect(Color.White, Offset(bounds.left, bounds.top), Size(bounds.width(), bounds.height()))
            } else {
                drawImage(page, dstOffset = corner, dstSize = size, filterQuality = FilterQuality.Medium)
            }
        }

        snapshot?.let {
            val scale = camera.zoom / it.zoom
            val corner = it.offset * scale - camera.offset
            drawImage(
                it.image,
                dstOffset = IntOffset(corner.x.roundToInt(), corner.y.roundToInt()),
                dstSize = IntSize((it.image.width * scale).roundToInt(), (it.image.height * scale).roundToInt()),
            )
        }

        for (match in matches) {
            if (match.page !in visible) continue
            val page = camera.pageBounds(match.page)
            val color = if (match === selected) Color(0x80FF8A00) else Color(0x60FFE000)
            for (box in match.boxes) {
                drawRect(
                    color,
                    Offset(page.left + box.left * page.width(), page.top + box.top * page.height()),
                    Size(box.width() * page.width(), box.height() * page.height()),
                )
            }
        }
    }
}
