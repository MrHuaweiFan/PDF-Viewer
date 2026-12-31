package barepdf.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private val HANDLE_SIZE = 48.dp

/** The page counter and circle on the right edge. Dragging either one scrolls. */
@Composable
fun ScrollHandle(camera: Camera, pageCount: Int, bottomInset: Float, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val handlePixels = with(LocalDensity.current) { HANDLE_SIZE.toPx() }

    val page by remember(camera) { derivedStateOf { camera.currentPage } }
    val scrollable by remember(camera) { derivedStateOf { camera.scrollable } }

    LaunchedEffect(camera) {
        snapshotFlow { camera.moves to dragging }.collectLatest { (moves, held) ->
            if (moves == 0) return@collectLatest
            visible = true
            if (!held) {
                delay(2000)
                visible = false
            }
        }
    }

    fun track() = camera.viewport.height - camera.topInset - bottomInset - handlePixels

    AnimatedVisibility(
        visible = visible && scrollable,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.offset {
            IntOffset(0, (camera.topInset + camera.scrollFraction * track()).roundToInt())
        },
    ) {
        val pill = remember { MutableInteractionSource() }
        val circle = remember { MutableInteractionSource() }

        // Makes an element drag the pages. [inset] is the touchable space around what [source] draws.
        fun Modifier.drags(source: MutableInteractionSource, insetX: Dp, insetY: Dp) = pointerInput(camera, source) {
            coroutineScope {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    // A page still flinging would keep overriding the drag.
                    camera.stop()
                    dragFraction = camera.scrollFraction
                    dragging = true
                    val press = PressInteraction.Press(down.position - Offset(insetX.toPx(), insetY.toPx()))
                    launch { source.emit(press) }
                    try {
                        verticalDrag(down.id) { change ->
                            dragFraction = (dragFraction + change.positionChange().y / track()).coerceIn(0f, 1f)
                            camera.scrollToFraction(dragFraction)
                            change.consume()
                        }
                    } finally {
                        dragging = false
                        launch { source.emit(PressInteraction.Release(press)) }
                    }
                }
            }
        }

        Row(
            // Otherwise the back gesture on this edge competes with the drag.
            modifier = Modifier.systemGestureExclusion(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.drags(pill, 8.dp, 8.dp).padding(start = 8.dp, top = 8.dp, end = 4.dp, bottom = 8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 3.dp,
                ) {
                    Text(
                        text = "${page + 1}/$pageCount",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .indication(pill, ripple())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Box(Modifier.drags(circle, 4.dp, 0.dp).padding(start = 4.dp, end = 2.dp)) {
                Surface(
                    shape = CircleShape,
                    color = HandleGrey,
                    contentColor = OnHandleGrey,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(HANDLE_SIZE),
                ) {
                    Box(Modifier.indication(circle, ripple()), contentAlignment = Alignment.Center) {
                        Icon(Icons.Scroll, contentDescription = "Scroll")
                    }
                }
            }
        }
    }
}
