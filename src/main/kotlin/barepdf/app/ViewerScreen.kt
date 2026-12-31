package barepdf.app

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ViewerScreen(uri: Uri, name: String, result: Result<PdfDocument>?, onClose: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val document = result?.getOrNull()
    val camera = remember(document) {
        document?.takeIf { it.pageCount > 0 }?.let { Camera(it.pageRatios, with(density) { 16.dp.toPx() }) }
    }

    var barVisible by remember { mutableStateOf(true) }
    var barHeight by remember { mutableIntStateOf(0) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf(emptyList<Match>()) }
    var selected by remember { mutableIntStateOf(0) }
    var searchDone by remember { mutableStateOf(false) }

    val bottomInset = WindowInsets.navigationBars.getBottom(density).toFloat()
    if (camera != null && size.width > 0 && barHeight > 0) {
        LaunchedEffect(camera, size, barHeight, bottomInset) {
            camera.resize(size, barHeight.toFloat(), bottomInset)
        }
    }

    fun select(index: Int) {
        if (matches.isEmpty()) return
        selected = index.mod(matches.size)
        val match = matches[selected]
        match.boxes.firstOrNull()?.let { camera?.reveal(match.page, it) }
    }

    fun closeSearch() {
        searching = false
        query = ""
    }

    LaunchedEffect(document, query) {
        matches = emptyList()
        selected = 0
        searchDone = false
        val text = query.trim()
        if (document == null || text.isEmpty()) return@LaunchedEffect
        delay(300)
        for (page in 0 until document.pageCount) {
            val found = withContext(Dispatchers.IO) {
                runCatching { document.search(page, text) }.getOrDefault(emptyList())
            }
            if (found.isEmpty()) continue
            val first = matches.isEmpty()
            matches = matches + found.map { Match(page, it) }
            if (first) select(0)
        }
        searchDone = true
    }

    // Scrolling down hides the bar; arriving at the top brings it back.
    LaunchedEffect(camera) {
        if (camera == null) return@LaunchedEffect
        val threshold = with(density) { 12.dp.toPx() }
        var anchor = 0f
        var wasAtTop = true
        snapshotFlow { camera.offset.y to camera.zoom }.collect { (y, _) ->
            if (y - anchor > threshold) {
                barVisible = false
                anchor = y
            } else if (y < anchor) {
                anchor = y
            }
            val atTop = camera.atTop
            if (atTop && !wasAtTop) barVisible = true
            wasAtTop = atTop
        }
    }

    BackHandler(enabled = searching) { closeSearch() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .onSizeChanged { size = it },
    ) {
        when {
            camera != null -> {
                PdfPages(
                    document = document!!,
                    camera = camera,
                    matches = matches,
                    selected = matches.getOrNull(selected),
                    onTap = { barVisible = !barVisible },
                    onPullPastTop = { barVisible = true },
                )
                ScrollHandle(camera, document.pageCount, bottomInset, Modifier.align(Alignment.TopEnd))
            }
            result == null -> LoadingIndicator(Modifier.align(Alignment.Center))
            else -> Text(
                text = when {
                    result.exceptionOrNull() is SecurityException -> "This PDF is password protected"
                    else -> "Can't open this PDF"
                },
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Keeps the status bar readable when pages scroll under it.
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Color.Black))

        AnimatedVisibility(
            visible = barVisible || searching || camera == null,
            enter = slideInVertically(tween(150, easing = LinearOutSlowInEasing)) { -it },
            exit = slideOutVertically(tween(150, easing = FastOutLinearInEasing)) { -it },
        ) {
            Box(Modifier.onSizeChanged { barHeight = it.height }) {
                // The old bar fades out instead of vanishing, so the tapped button finishes its ripple.
                Crossfade(searching, animationSpec = tween(200), label = "bar") { search ->
                    if (search) {
                        SearchTopBar(
                            query = query,
                            status = when {
                                matches.isNotEmpty() -> "${selected + 1}/${matches.size}"
                                searchDone -> "0/0"
                                else -> ""
                            },
                            hasMatches = matches.isNotEmpty(),
                            onQuery = { query = it },
                            onPrevious = { select(selected - 1) },
                            onNext = { select(selected + 1) },
                            onClose = ::closeSearch,
                        )
                    } else {
                        FileTopBar(
                            name = name,
                            ready = camera != null,
                            onBack = onClose,
                            onSearch = { searching = true },
                            onSend = { sendFile(context, uri, name) },
                            onDownload = { document?.let { scope.launch { download(context, it, name) } } },
                            onPrint = { document?.let { printDocument(context, it, name) } },
                        )
                    }
                }
            }
        }
    }
}
