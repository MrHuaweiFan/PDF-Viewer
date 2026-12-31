package barepdf.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Expressive icon buttons change shape while pressed. [tonal] ones sit in a filled container. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BarButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    tonal: Boolean = true,
    onClick: () -> Unit,
) {
    val content = @Composable { Icon(icon, contentDescription = label) }
    if (tonal) {
        FilledTonalIconButton(onClick, IconButtonDefaults.shapes(), enabled = enabled, content = content)
    } else {
        IconButton(onClick, IconButtonDefaults.shapes(), enabled = enabled, content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun barColors() = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
)

/** Rounded at the bottom with the Material 3 "extra large" corner (28dp). */
@Composable
private fun barModifier() =
    Modifier.clip(MaterialTheme.shapes.extraLarge.copy(topStart = CornerSize(0.dp), topEnd = CornerSize(0.dp)))

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FileTopBar(
    name: String,
    ready: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onSend: () -> Unit,
    onDownload: () -> Unit,
    onPrint: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    TopAppBar(
        modifier = barModifier(),
        colors = barColors(),
        navigationIcon = { BarButton(Icons.Back, "Back", onClick = onBack) },
        title = {
            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMediumEmphasized)
        },
        actions = {
            BarButton(Icons.Search, "Search", enabled = ready, onClick = onSearch)
            Box {
                BarButton(Icons.More, "More options", enabled = ready) { menuOpen = true }
                DropdownMenuPopup(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
                        val items = listOf(
                            Triple("Send file", Icons.Share, onSend),
                            Triple("Download", Icons.Download, onDownload),
                            Triple("Print", Icons.Print, onPrint),
                        )
                        items.forEachIndexed { index, (label, icon, action) ->
                            DropdownMenuItem(
                                onClick = {
                                    menuOpen = false
                                    action()
                                },
                                text = { Text(label) },
                                shape = when (index) {
                                    0 -> MenuDefaults.leadingItemShape
                                    items.lastIndex -> MenuDefaults.trailingItemShape
                                    else -> MenuDefaults.middleItemShape
                                },
                                leadingIcon = { Icon(icon, contentDescription = null) },
                            )
                        }
                    }
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchTopBar(
    query: String,
    status: String,
    hasMatches: Boolean,
    onQuery: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    TopAppBar(
        modifier = barModifier(),
        colors = barColors(),
        navigationIcon = { BarButton(Icons.Back, "Close search", onClick = onClose) },
        title = {
            TextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                placeholder = { Text("Search") },
                suffix = { Text(status, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onNext() }),
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().padding(end = 4.dp).focusRequester(focus),
            )
        },
        actions = {
            BarButton(Icons.Up, "Previous match", enabled = hasMatches, tonal = false, onClick = onPrevious)
            BarButton(Icons.Down, "Next match", enabled = hasMatches, tonal = false, onClick = onNext)
        },
    )
}
