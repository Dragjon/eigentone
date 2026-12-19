package io.github.dragjon.eigentone.engine

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.util.Log
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Exists only because Android requires it before an app may ask which media is playing. It ignores
 * every notification, and it's only active if the user grants access.
 */
class EigentoneListener : NotificationListenerService()

/**
 * Reports which app is playing, for per-app presets, and which is playing right now, or none, for the strip.
 * Media sessions need notification access. With shell access, the players Android lists fill in for apps without a
 * session, such as games, and work without notification access.
 */
class MediaWatcher(
    private val context: Context,
    private val onPlaying: (String) -> Unit,
    private val onNowPlaying: (String?) -> Unit = {},
    /** The apps with a started player, as package and audio usage, or null without shell access. */
    private val shellPlayers: suspend () -> List<Pair<String, Int>>? = { null },
) {
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    private val audio = context.getSystemService(android.media.AudioManager::class.java)
    private var playersAttached = false
    private var playerQuery: kotlinx.coroutines.Job? = null

    /** The app shell access last saw playing, for when no media session says. */
    private var playerApp: String? = null
    private var controllersNow: List<MediaController> = emptyList()

    // Android only says that players changed, not whose they are; shell access is asked that. A short wait folds the
    // several changes of one app starting into one question.
    private val playersChanged = object : android.media.AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<android.media.AudioPlaybackConfiguration>?) = askPlayers()
    }

    /**
     * Asks shell access again, for when it has just become ready. Players only report changes, so an app already
     * playing when Eigentone or its shell access started would otherwise go unnamed until it paused or changed.
     */
    fun refreshPlayers() {
        handler.post { if (playersAttached && !released) askPlayers() }
    }

    private fun askPlayers() {
        playerQuery?.cancel()
        playerQuery = scope.launch {
            kotlinx.coroutines.delay(PLAYERS_SETTLE_MS)
            val players = shellPlayers()
            handler.post {
                if (released) return@post
                playerApp = players?.let { io.github.dragjon.eigentone.data.PlayingApp.pick(it, context.packageName, playerApp) }
                report(controllersNow)
            }
        }
    }
    private val handler = Handler(Looper.getMainLooper())
    private val component = ComponentName(context, EigentoneListener::class.java)
    private val sessions = context.getSystemService(MediaSessionManager::class.java)
    private val watched = mutableMapOf<MediaController, MediaController.Callback>()
    private var attached = false

    /** Set once the service is done with it, so a poll already queued can't attach it again. */
    @Volatile private var released = false

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        track(controllers.orEmpty())
    }

    /**
     * Safe to call repeatedly, so access granted while the service is running gets picked up. Android
     * drops the listener when access is revoked, so that has to be noticed for a re-grant to work.
     */
    fun attachIfAllowed() {
        handler.post {
            if (released) return@post
            if (!playersAttached) {
                audio.registerAudioPlaybackCallback(playersChanged, handler)
                playersAttached = true
                askPlayers()
            }
            val allowed = isAllowed(context)
            if (attached && !allowed) detach()
            if (attached || !allowed) return@post
            try {
                sessions.addOnActiveSessionsChangedListener(sessionsChanged, component, handler)
                attached = true
                track(sessions.getActiveSessions(component))
            } catch (e: SecurityException) {
                Log.w(TAG, "Media access not available", e)
            }
        }
    }

    fun release() {
        released = true
        scope.cancel()
        handler.post {
            if (playersAttached) runCatching { audio.unregisterAudioPlaybackCallback(playersChanged) }
            playersAttached = false
            detach()
        }
    }

    private fun detach() {
        if (attached) runCatching { sessions.removeOnActiveSessionsChangedListener(sessionsChanged) }
        attached = false
        untrack()
        controllersNow = emptyList()
        report(controllersNow)
    }

    private fun track(controllers: List<MediaController>) {
        untrack()
        controllersNow = controllers
        controllers.forEach { controller ->
            val callback = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = report(controllers)
            }
            controller.registerCallback(callback, handler)
            watched[controller] = callback
        }
        report(controllers)
    }

    private fun untrack() {
        watched.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        watched.clear()
    }

    /**
     * A media session that's playing comes first, then what shell access saw playing. Pausing keeps the last app, so
     * resuming can't undo a preset chosen by hand in between.
     */
    private fun report(controllers: List<MediaController>) {
        val playing = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }?.packageName ?: playerApp
        onNowPlaying(playing)
        if (playing != null) onPlaying(playing)
    }

    companion object {
        private const val TAG = "EigentoneMedia"
        private const val PLAYERS_SETTLE_MS = 300L

        fun isAllowed(context: Context): Boolean =
            context.getSystemService(NotificationManager::class.java)
                .isNotificationListenerAccessGranted(ComponentName(context, EigentoneListener::class.java))

        /**
         * Whether Android blocks this access as a restricted setting. From Android 13 it does for apps installed from
         * a file, with no word from the app, so the switch just refused to turn on (user report on a Redmi). Android
         * keeps this in an app op, allowed once someone lifts it in App info. From Android 14 an app may not read the
         * op (SecurityException, seen on a Redmi Note 12), so then it goes by where the app came from, and the steps
         * stay until access is on. Both steps are shown at once, each with its own button, rather than one button
         * guessing which step comes next, which got it wrong where the op can't be read (user decision).
         */
        fun restricted(context: Context): Boolean {
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) return false
            val mode = runCatching {
                context.getSystemService(android.app.AppOpsManager::class.java)
                    .unsafeCheckOpNoThrow(RESTRICTED_SETTINGS_OP, android.os.Process.myUid(), context.packageName)
            }.getOrNull()
            return when (mode) {
                android.app.AppOpsManager.MODE_ERRORED, android.app.AppOpsManager.MODE_IGNORED -> true
                android.app.AppOpsManager.MODE_ALLOWED -> false
                // Unreadable, or left at its default until the first try on some phones.
                else -> fromFile(context)
            }
        }

        private const val RESTRICTED_SETTINGS_OP = "android:access_restricted_settings"

        /** Installed from a file someone opened or downloaded, which is what Android restricts. */
        @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.TIRAMISU)
        private fun fromFile(context: Context): Boolean = runCatching {
            val source = context.packageManager.getInstallSourceInfo(context.packageName).packageSource
            source == android.content.pm.PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE ||
                source == android.content.pm.PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE
        }.getOrDefault(false)

        fun accessIntent(): android.content.Intent =
            android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)

        fun appInfoIntent(context: Context): android.content.Intent =
            android.content.Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.fromParts("package", context.packageName, null),
            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
