package io.github.dragjon.eigentone.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import io.github.dragjon.eigentone.engine.MediaWatcher

/** A refusal faster than this came from Android itself, without asking, as nobody answers that quickly. */
private const val REFUSED_UNASKED_MS = 350L

/**
 * Asks for the microphone, then says whether it's allowed. After two refusals Android stops asking and refuses at once,
 * which left the control that needs it doing nothing, so that opens App info instead, where it can still be allowed.
 */
@Composable
internal fun rememberMicRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val result by rememberUpdatedState(onResult)
    val askedAt = remember { longArrayOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val unasked = SystemClock.elapsedRealtime() - askedAt[0] < REFUSED_UNASKED_MS
        if (!granted && unasked && context.activity()?.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) == false) {
            runCatching { context.startActivity(MediaWatcher.appInfoIntent(context)) }
        }
        if (granted) micGrants.intValue++
        result(granted)
    }
    return {
        if (context.micAllowed()) result(true) else {
            askedAt[0] = SystemClock.elapsedRealtime()
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

private val micGrants = androidx.compose.runtime.mutableIntStateOf(0)

/** Whether the microphone is allowed, looked up again once it's granted and on coming back from Android's settings. */
@Composable
internal fun rememberMicAllowed(): Boolean {
    val context = LocalContext.current
    val onScreen = rememberOnScreen()
    return remember(micGrants.intValue, onScreen) { context.micAllowed() }
}

internal fun Context.micAllowed(): Boolean =
    checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
