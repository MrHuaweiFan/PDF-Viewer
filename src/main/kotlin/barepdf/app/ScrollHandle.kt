package barepdf.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private val HANDLE_SIZE = 44.dp

/** The draggable circle on the right edge, with the page counter next to it. */
@Composable
fun ScrollHandle(camera: Camera, pageCount: Int, bottomInset: Float, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val handlePixels = with(LocalDensity.current) { HANDLE_SIZE.toPx() }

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
        visible = visible && camera.scrollable,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.offset {
            IntOffset(0, (camera.topInset + camera.scrollFraction * track()).roundToInt())
        },
    ) {
        Row(
            modifier = Modifier.padding(end = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${camera.currentPage + 1}/$pageCount",
                color = OnGray,
                fontSize = 12.sp,
                modifier = Modifier
                    .background(LightGray, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(HANDLE_SIZE)
                    .background(LightGray, CircleShape)
                    .pointerInput(camera) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragFraction = camera.scrollFraction
                                dragging = true
                            },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                        ) { change, amount ->
                            change.consume()
                            dragFraction = (dragFraction + amount / track()).coerceIn(0f, 1f)
                            camera.scrollToFraction(dragFraction)
                        }
                    },
            ) {
                Icon(Icons.Scroll, contentDescription = "Scroll", tint = OnGray)
            }
        }
    }
}
