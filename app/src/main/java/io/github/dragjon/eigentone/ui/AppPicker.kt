package io.github.dragjon.eigentone.ui

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A dialog of the apps on the phone that can be opened, with the one playing now first, as it's the likeliest. */
@Composable
fun AppPicker(title: String, exclude: Set<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val playing by Repo.nowPlaying.collectAsStateWithLifecycle()
    val apps by InstalledApps.apps.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { InstalledApps.load(context) }
    // The app playing now is known at once, so it's offered even before the rest have loaded.
    val playingNow = playing?.takeIf { it !in exclude }?.let { it to appLabel(context, it) }
    val shown = (apps ?: listOfNotNull(playingNow))
        .filter { it.first !in exclude }
        .sortedWith(compareBy({ it.first != playing }, { it.second.lowercase() }))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(shown, key = { it.first }) { (pkg, label) ->
                    DropdownMenuItem(
                        modifier = Modifier.fillMaxWidth().menuPress(),
                        contentPadding = MenuItemPadding,
                        text = {
                            Text(
                                if (pkg == playing) stringResource(R.string.ui_app_playing_now, label) else label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Palette.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        onClick = { onPick(pkg) },
                    )
                }
                if (apps == null) items(LOADING_ROWS) { LoadingRow(it) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_cancel)) } },
    )
}

/**
 * A row the shape of an app's name, pulsing gently while the list loads, so the dialog keeps its size and the names
 * land where the rows were. Each starts a little after the one above, so it reads as loading rather than blinking.
 */
@Composable
private fun LoadingRow(index: Int) {
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "loading")
    val alpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(PULSE_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
            androidx.compose.animation.core.StartOffset(index * PULSE_STAGGER_MS),
        ),
        label = "alpha",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                // Varied widths, as names are.
                .fillMaxWidth(LOADING_WIDTHS[index % LOADING_WIDTHS.size])
                .height(14.dp)
                .graphicsLayer { this.alpha = alpha }
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(7.dp))
                .background(Palette.SurfaceHigh),
        )
    }
}

private const val LOADING_ROWS = 7
private val LOADING_WIDTHS = listOf(0.55f, 0.4f, 0.7f, 0.48f, 0.62f, 0.36f, 0.58f)
private const val PULSE_MS = 700
private const val PULSE_STAGGER_MS = 90

/**
 * The phone's apps that can be opened, with their names, read once and kept, as reading every name takes a moment.
 * Read again each time the section first shows, so new apps appear, while the last list is shown meanwhile.
 */
object InstalledApps {
    private val _apps = kotlinx.coroutines.flow.MutableStateFlow<List<Pair<String, String>>?>(null)
    val apps: kotlinx.coroutines.flow.StateFlow<List<Pair<String, String>>?> = _apps
    private val lock = kotlinx.coroutines.sync.Mutex()

    suspend fun load(context: Context) {
        if (!lock.tryLock()) return
        try {
            _apps.value = withContext(Dispatchers.IO) { launchableApps(context.applicationContext) }
        } finally {
            lock.unlock()
        }
    }
}

private fun launchableApps(context: Context): List<Pair<String, String>> {
    val manager = context.packageManager
    return manager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { it.activityInfo.packageName to it.loadLabel(manager).toString() }
        .distinctBy { it.first }
}
