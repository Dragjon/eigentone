package io.github.dragjon.eigentone.engine

import io.github.dragjon.eigentone.data.AppVolumes
import io.github.dragjon.eigentone.data.BtCodec
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.Processing
import io.github.dragjon.eigentone.data.ReverbRoom
import io.github.dragjon.eigentone.data.Crossfeed
import io.github.dragjon.eigentone.data.RealWidth
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import io.github.dragjon.eigentone.BuildConfig
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.adb.ShellHelper
import io.github.dragjon.eigentone.data.Mono
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.data.TrueBalance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.dragjon.eigentone.shell.ShellEngine
import io.github.dragjon.eigentone.shell.StageHost
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume
import kotlin.math.abs

/**
 * Mono and blending for presets that ask for them. Full mono switches Android's Mono audio; anything between blends
 * media as the shell. Both need shell access: Eigentone's own [ShellHelper], or the Shizuku app for people who run
 * it. Runs for as long as the app's process does, so Mono audio is handed back even after the service has stopped.
 * What to do is decided by [Mono]; this only carries it out.
 */
object MonoSwitch {
    /** How far shell access is from being usable, in the order the user would fix it. */
    enum class Access {
        /** Neither Eigentone's own shell access nor Shizuku is set up. */
        NONE,

        /** Paired, but the helper isn't running, as after a restart, and couldn't be started by itself. */
        HELPER_STOPPED,
        SHIZUKU_NOT_RUNNING,
        SHIZUKU_NOT_ALLOWED,
        SHIZUKU_DENIED,
        READY,
    }

    data class Status(
        val access: Access = Access.NONE,
        /** What the sound asks for now, from 0 to 1. */
        val wanted: Double = 0.0,
        /** Whether Android's Mono audio is on now, by whoever turned it on. */
        val isOn: Boolean = false,
        /** Whether Eigentone turned it on. */
        val owned: Boolean = false,
        /** How much is being blended now. */
        val blending: Double = 0.0,
        /** Why blending isn't running, when it should be. */
        val blendError: String? = null,
        /** Whether the built-in shell access is the one in use, rather than Shizuku. */
        val builtIn: Boolean = true,
        /** The balance wanted now, from -1 (left only) to 1 (right only). */
        val balanceWanted: Double = 0.0,
        /** Android's own balance now, by whoever set it. */
        val balanceNow: Double = 0.0,
        /** Whether Eigentone set Android's balance. */
        val balanceOwned: Boolean = false,
        /** The real stereo width wanted now, from 0 to 1. */
        val widthWanted: Double = 0.0,
        /** The real stereo width running now. */
        val widening: Double = 0.0,
        /** Why the real width isn't running, when it should be. */
        val widthError: String? = null,
        /** The crossfeed wanted now, from 0 to 1. */
        val crossfeedWanted: Double = 0.0,
        /** The crossfeed running now. */
        val crossfeeding: Double = 0.0,
        /** Why crossfeed isn't running, when it should be. */
        val crossfeedError: String? = null,
        /** Studio's mix wanted now, from 0 to 1. */
        val studioWanted: Double = 0.0,
        /** Studio's mix running now. */
        val studioMix: Double = 0.0,
        /** Why Studio isn't running, when it should be. */
        val studioError: String? = null,
        /** The audio session every app's media plays on through shell access, for the reverb, or 0. */
        val reverbSession: Int = 0,
        /** Why reverb can't reach every app, when it should. */
        val reverbError: String? = null,
        /**
         * Whether the stage can run, for Studio, width, crossfeed, blending and reverb: through the helper, or in
         * Eigentone itself once [StageHost] holds the permission, which lasts off Wi-Fi when the helper doesn't.
         */
        val stageReady: Boolean = false,
        /** Whether the Bluetooth codec can be read and set, through the helper or in Eigentone itself. */
        val codecReady: Boolean = false,
    ) {
        /** Whether the width is real, mixing the channels, so the EQ's leaning steps aside. */
        val realWidth: Boolean get() = widening > 0.0

        val leftOn: Boolean get() = Mono.leftOn(Mono.full(wanted), owned, isOn)

        /** Whether Android's balance carries Eigentone's, with no delay and for every sound. */
        val trueBalance: Boolean get() = TrueBalance.active(balanceWanted, balanceOwned, balanceNow)

        val balanceLeftOn: Boolean get() = TrueBalance.leftOn(balanceWanted, balanceOwned, balanceNow)
    }

    private const val TAG = "EigentoneMono"
    private const val VOLUME_SETTLE_MS = 250L
    private const val CODEC_SETTLE_MS = 1_500L

    /** How long after wireless debugging changes the helper is checked, so it has had time to go with adbd. */
    private const val DEBUGGING_SETTLE_MS = 2_000L

    /** How long after Wi-Fi connects shell access is started, so the network is settled for wireless debugging. */
    private const val WIFI_SETTLE_MS = 3_000L
    private const val BREAKUP_READ_MS = 10_000L
    private const val BREAKUP_BACKGROUND_MS = 45_000L
    /** On screen, every this many reads is a full one, with the breakup count: every 30 seconds. */
    private const val BREAKUP_FULL_EVERY = 3
    /** [codecError] when Android said yes but kept the codec it had. */
    const val CODEC_KEPT = "kept"
    private const val CODEC_SWITCH_MS = 2_000L
    private const val SETTING = "master_mono"
    private const val BALANCE_SETTING = "master_balance"
    private const val KEY_BALANCE_OWNED = "balance_owned"
    private const val KEY_BALANCE_WRITTEN = "balance_written"
    private const val BALANCE_NOTIFICATION_ID = 44
    private const val KEY_SET_UP = "set_up"
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val PREFS = "mono"
    private const val KEY_OWNED = "owned"
    private const val PERMISSION_CODE = 4107
    private const val CHANNEL_ID = "mono"
    private const val NOTIFICATION_ID = 41
    private const val BIND_TIMEOUT_MS = 10_000L

    /** How long to give Shizuku to connect when the app starts, before deciding it isn't running. */
    private const val STARTUP_WAIT_MS = 3_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private lateinit var app: Context

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    private var remote: IMonoService? = null
    private var connection: ServiceConnection? = null

    /** The Bluetooth codec playing now, read through shell access, or null with no Bluetooth or no shell access. */
    private val _codec = MutableStateFlow<BtCodec.Status?>(null)
    val codec: StateFlow<BtCodec.Status?> = _codec.asStateFlow()

    /** Why the chosen codec couldn't be set, when it couldn't. */
    private val _codecError = MutableStateFlow<String?>(null)
    val codecError: StateFlow<String?> = _codecError.asStateFlow()
    private var codecJob: kotlinx.coroutines.Job? = null

    /** How many times Bluetooth broke up in the last minute, while [watchBreakups] runs and it can tell. */
    private val _breakups = MutableStateFlow<Int?>(null)
    val breakups: StateFlow<Int?> = _breakups.asStateFlow()
    private val breakupReadings = ArrayDeque<Pair<Long, Long>>()
    private var breakupsOf: Triple<String, Int, String?>? = null

    /**
     * Reads the codec, with its count of breakups, every [BREAKUP_READ_MS] while the caller runs, which the Bluetooth
     * section does only while it's on screen. The count starts again when the headphones, codec or quality change, as
     * each holds the connection differently.
     */
    suspend fun watchBreakups() {
        watchingOnScreen++
        try {
            var reads = 0
            while (true) {
                readBreakups(full = reads++ % BREAKUP_FULL_EVERY == 0)
                delay(BREAKUP_READ_MS)
            }
        } finally {
            watchingOnScreen--
        }
    }

    private var watchingOnScreen = 0

    /** Reads the codec and its breakup count, keeping the last minute of counts, and warns once if it should. */
    private val breakupLock = kotlinx.coroutines.sync.Mutex()

    private suspend fun readBreakups(full: Boolean = true) = breakupLock.withLock { readBreakupsNow(full) }

    private suspend fun readBreakupsNow(full: Boolean) {
        if (!codecReady() || codecJob?.isActive == true) return
        val read = readCodec(full) ?: return
        if (codecJob?.isActive == true) return
        if (!full) {
            // Only the codec and what's on offer: LDAC's real mode and bitrate are kept from the last full read while
            // the codec and its asked-for quality are the same, and the breakup count waits for the next.
            val before = _codec.value
            _codec.value = if (before != null && before.type == read.type && before.specific1 == read.specific1) {
                read.copy(ldacMode = before.ldacMode, kbps = before.kbps)
            } else {
                read
            }
            return
        }
        val status = read
        _codec.value = status
        val key = Repo.output.value.key
        val of = Triple(key, status.type, status.ldacMode)
        if (of != breakupsOf) {
            breakupReadings.clear()
            breakupsOf = of
        }
        val now = android.os.SystemClock.elapsedRealtime()
        status.dropouts?.let { breakupReadings.addLast(now to it) }
        while (breakupReadings.size > 1 && now - breakupReadings.first().first > BtCodec.BREAKUP_WINDOW_MS) {
            breakupReadings.removeFirst()
        }
        val count = BtCodec.breakupsLastMinute(breakupReadings.toList(), now)
        _breakups.value = count
        // Once a connection, and only for a quality chosen in Eigentone: Android's own choices are its to manage.
        val chosen = Repo.state.value.codecChoices[key]?.let(BtCodec.Choice::parse)
        val steadier = if (status.type == BtCodec.LDAC && chosen?.type == BtCodec.LDAC) BtCodec.steadier(status.ldac) else null
        if (count != null && count >= BtCodec.BREAKUPS_TO_WARN && steadier != null && alertedFor != key && watchingOnScreen == 0) {
            alertedFor = key
            BreakupAlert.show(app, key, count, steadier)
        }
    }

    /** The headphones warned about on this connection, so it's said once until they connect again. */
    private var alertedFor: String? = null

    /**
     * Keeps reading the breakup count in the background, every [BREAKUP_BACKGROUND_MS], only while sound plays on
     * headphones whose LDAC quality was chosen in Eigentone, as breakups are heard while listening.
     */
    private fun watchBreakupsInBackground() {
        val audio = app.getSystemService(android.media.AudioManager::class.java) ?: return
        // Other headphones, or these connecting again, so a warning may be given again.
        scope.launch { Repo.output.map { it.key }.distinctUntilChanged().collect { alertedFor = null } }
        scope.launch {
            while (true) {
                delay(BREAKUP_BACKGROUND_MS)
                val key = Repo.output.value.key
                val chosen = Repo.state.value.codecChoices[key]?.let(BtCodec.Choice::parse)
                val fixedLdac = chosen?.type == BtCodec.LDAC && chosen.ldac != null && chosen.ldac != BtCodec.LdacQuality.ADAPTIVE
                if (fixedLdac && watchingOnScreen == 0 && audio.isMusicActive) readBreakups()
            }
        }
    }

    /** The output a codec was last asked for on, so choosing Automatic hands the choice back to Android once. */
    private var codecAskedFor: String? = null

    /**
     * Reads the codec, and asks for the chosen one if it isn't playing. [waitMs] gives Bluetooth time to settle,
     * as it negotiates the codec a moment after connecting. Headphones that don't offer the chosen codec now, such as
     * LDAC turned off in their own app, are left as they are.
     */
    fun requestCodec(waitMs: Long = CODEC_SETTLE_MS) {
        if (!::app.isInitialized) return
        codecJob?.cancel()
        codecJob = scope.launch {
            delay(waitMs)
            if (!codecReady()) {
                _codec.value = null
                return@launch
            }
            val key = Repo.output.value.key
            var status = readCodec()
            val choice = Repo.state.value.codecChoices[key]?.let(BtCodec.Choice::parse)
            var error: String? = null
            if (status != null && choice != null && BtCodec.needsChange(status, choice)) {
                error = writeCodec(choice.type, choice.ldac?.code ?: 0L)
                codecAskedFor = key
                delay(CODEC_SWITCH_MS)
                status = readCodec()
                // Android answers yes even when it then keeps the codec, as Samsung's phones do while the device's
                // own HD audio switch is off, so the codec is checked rather than the answer.
                if (error == null && status != null && BtCodec.needsChange(status, choice)) error = CODEC_KEPT
            } else if (status != null && choice == null && codecAskedFor == key) {
                error = writeCodec(BtCodec.SYSTEM, 0L)
                codecAskedFor = null
                delay(CODEC_SWITCH_MS)
                status = readCodec()
            }
            _codecError.value = error
            _codec.value = status
        }
    }

    /**
     * Whether the codec can be read and set: through the helper, which also reads LDAC's real mode and the breakups,
     * or else in Eigentone itself once it has borrowed Bluetooth's permissions.
     */
    private fun codecReady(): Boolean = _status.value.codecReady

    private fun codecHere(): Boolean = _status.value.access != Access.READY && stageAt == StageAt.HERE && StageHost.heldBluetooth(app)

    private suspend fun readCodec(full: Boolean = true): BtCodec.Status? {
        val line = if (codecHere()) {
            here { ShellEngine.codec(full) }
        } else if (ShellHelper.paired()) {
            ShellHelper.send(if (full) "codec" else "codec quick")
        } else {
            shizukuService()?.let { runCatching { it.codec() }.getOrNull() }
        }
        return line?.takeIf { it.startsWith("ok ") }?.removePrefix("ok ")?.let(BtCodec::decode)
    }

    private suspend fun writeCodec(type: Int, specific1: Long): String? {
        val answer = if (codecHere()) {
            here { ShellEngine.setCodec(type, specific1) } ?: "error"
        } else if (ShellHelper.paired()) {
            ShellHelper.send("codec set $type $specific1") ?: "error shell access stopped"
        } else {
            shizukuService()?.let { runCatching { it.setCodec(type, specific1) }.getOrElse { e -> "error ${e.message}" } } ?: "error Shizuku isn't connected"
        }
        return if (answer == "ok") null else answer.removePrefix("error ").trim()
    }

    /** The music volume as Android holds it, read through shell access, or null while it can't be. */
    private val _volume = MutableStateFlow<io.github.dragjon.eigentone.data.ShellVolume.Reading?>(null)
    val volume: StateFlow<io.github.dragjon.eigentone.data.ShellVolume.Reading?> = _volume.asStateFlow()
    private var volumeJob: kotlinx.coroutines.Job? = null

    /**
     * Reads the volume again, a moment after it changes, so a run of button presses is read once. Only on a change,
     * not on a timer, as reading it asks Android for its whole audio state.
     */
    fun requestVolume() {
        if (!::app.isInitialized) return
        volumeJob?.cancel()
        volumeJob = scope.launch {
            delay(VOLUME_SETTLE_MS)
            if (_status.value.access != Access.READY) {
                _volume.value = null
                return@launch
            }
            val line = if (ShellHelper.paired()) {
                ShellHelper.send("volume")?.takeIf { it.startsWith("ok ") }?.removePrefix("ok ")
            } else {
                shizukuService()?.let { runCatching { it.volume() }.getOrNull() }
            }
            _volume.value = line?.let(io.github.dragjon.eigentone.data.ShellVolume::decode)
        }
    }

    /** The blend last confirmed, so it's only sent again when it changes or the helper restarted. */
    private var applied = 0.0

    /** The width last confirmed, the same way. */
    private var appliedWidth = 0.0

    /** The crossfeed last confirmed, the same way. */
    private var appliedCrossfeed = 0.0

    /** Studio's file and mix last confirmed, as "path|mix", or null when off. */
    private var appliedStudio: String? = null
    /** Whether the stage is told to run, with nothing to do or not. */
    private var appliedHold = false

    /**
     * Whether [state] has an effect for the stage, while it runs in Eigentone, so a change that starts it can wait
     * for it to play before the EQ changes too.
     */
    /** Whether the current preset or any saved one, app presets among them, uses an effect of the stage's. */
    private fun usesStage(state: AppState): Boolean = (listOf(state.current) + state.presets).any { preset ->
        val on = state.copy(current = preset, bypass = false)
        val mono = Mono.amount(on, false)
        mono > 0.0 || RealWidth.amount(on, false, mono) > 0.0 || Crossfeed.amount(on, false, mono) > 0.0 ||
            io.github.dragjon.eigentone.data.Studio.amount(on, false) > 0.0 || Processing.reverbFor(on, false) != ReverbRoom.OFF
    }

    fun stageWantedHere(state: AppState): Boolean {
        if (stageAt != StageAt.HERE) return false
        val checking = Repo.hearingCheckRunning.value
        val mono = Mono.amount(state, checking)
        return mono > 0.0 || RealWidth.amount(state, checking, mono) > 0.0 || Crossfeed.amount(state, checking, mono) > 0.0 ||
            io.github.dragjon.eigentone.data.Studio.amount(state, checking) > 0.0 ||
            Processing.reverbFor(state, checking) != ReverbRoom.OFF
    }

    /** The apps last confirmed as skipping the stage, as comma-separated user ids, or null when unknown. */
    private var appliedSkip: String? = null

    /** The session the stage gave for reverb, or 0. */
    private var reverbSession = 0

    /** Which helper was last spoken to, by its generation. */
    private var stageHelper: Any? = null

    /** Faults this far apart are counted afresh. */
    private const val LOST_FORGET_MS = 60_000L
    private const val LOST_WAIT_MS = 1_500L
    private const val MAX_LOST = 3

    /** Whether starting the helper by itself was tried for what's wanted now, so a failure isn't retried in a loop. */
    private var startTried = false

    /** Where the stage runs. */
    private enum class StageAt { NONE, HELPER, HERE }

    private var stageAt = StageAt.NONE

    /** The helper that was last asked to attach [StageHost], so each helper is asked once. */
    private var hostAskedOf = -1

    /** Until when the permission just asked for is waited on, before the stage runs in the helper instead. */
    private var hostDueBy = 0L

    private val serviceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(BuildConfig.APPLICATION_ID, MonoUserService::class.java.name))
            .daemon(false)
            .processNameSuffix("mono")
            .tag("mono")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    fun start(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        ShellHelper.init(app)
        Shizuku.addBinderReceivedListenerSticky { sync(changed = true) }
        Shizuku.addBinderDeadListener {
            remote = null
            sync(changed = false)
        }
        Shizuku.addRequestPermissionResultListener { code, _ -> if (code == PERMISSION_CODE) sync(changed = true) }
        // Followed so the screen and the left-on warning keep up with changes made in Android's settings.
        app.contentResolver.registerContentObserver(
            Settings.System.getUriFor(SETTING),
            false,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = sync(changed = false)
            },
        )
        app.contentResolver.registerContentObserver(
            Settings.System.getUriFor(BALANCE_SETTING),
            false,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = sync(changed = false)
            },
        )
        scope.launch {
            // Shizuku connects a moment after the app starts. Without the wait, Mono audio Eigentone turned on
            // before would be reported as stuck on while Shizuku is in fact on its way.
            withTimeoutOrNull(STARTUP_WAIT_MS) {
                while (!pingShizuku() && !ShellHelper.refresh()) delay(200)
            }
            combine(Repo.state, Repo.hearingCheckRunning, Repo.output, LoudnessWatcher.changes) { state, checking, output, evened ->
                val mono = Mono.amount(state, checking)
                listOf(mono, TrueBalance.wanted(state, output.key, checking), AppVolumes.spec(state, evened), RealWidth.amount(state, checking, mono), Crossfeed.amount(state, checking, mono), Processing.reverbFor(state, checking),
                    // Which impulse response too, so picking another one is sent even at the same mix.
                    io.github.dragjon.eigentone.data.Studio.amount(state, checking), state.current.tone.studio,
                    // And what decides whether the stage is held running, and which apps skip it.
                    state.enabled, state.videoInSync, state.gamesInSync, state.leaveAlone, usesStage(state))
            }
                .distinctUntilChanged()
                // Dragging the slider changes this many times a second. Only the latest matters, so a slow answer
                // from the helper doesn't leave the sound trailing behind the slider.
                .conflate()
                .collect {
                    startTried = false
                    syncNow(changed = true)
                }
        }
        ShellEngine.onStageLost = { scope.launch { stageLost() } }
        watchBreakupsInBackground()
        LoudnessWatcher.start(
            app,
            scope,
            // Wherever the stage runs, as the levels come with its permission, so it keeps going without the helper
            // (user report: apps weren't learned once the helper had stopped).
            ready = { _status.value.stageReady },
            levels = { readLevels(false)?.takeIf { it.startsWith("ok") }?.removePrefix("ok")?.trim() },
            stop = { readLevels(true) },
        )
        // The codec is read when the headphones or the choice change, and once shell access is ready.
        scope.launch {
            combine(Repo.output.map { it.key }, Repo.state.map { it.codecChoices }, _status.map { it.access }) { key, choices, access ->
                Triple(key, choices[key], access)
            }.distinctUntilChanged().collect { requestCodec() }
        }
        // The helper's own state, so pairing or starting it from the screen takes effect at once.
        scope.launch {
            ShellHelper.status.map { it.state }.distinctUntilChanged().drop(1).collect { syncNow(changed = true) }
        }
        watchDebugging()
    }

    /**
     * Android ends the helper with wireless debugging, which it turns off by itself when Wi-Fi drops or changes. With
     * nothing sent meanwhile, the helper was still shown as running until a command failed (user report), so this
     * checks again as soon as either debugging setting changes, and says why it stopped.
     */
    private fun watchDebugging() {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                if (!ShellHelper.paired()) return
                scope.launch {
                    // adbd takes a moment to go, and the helper with it.
                    delay(DEBUGGING_SETTLE_MS)
                    val wireless = Settings.Global.getInt(app.contentResolver, "adb_wifi_enabled", 0) == 1
                    val running = ShellHelper.refresh()
                    if (!running && !wireless) {
                        ShellHelper.stoppedBecause(app.getString(R.string.ui_shell_stopped_wifi))
                    }
                    // Started again only where wireless debugging can work. Off Wi-Fi it can't, so it waits for Wi-Fi.
                    if (onWifi) startTried = false
                    syncNow(changed = true)
                }
            }
        }
        listOf("adb_wifi_enabled", Settings.Global.ADB_ENABLED).forEach { name ->
            app.contentResolver.registerContentObserver(Settings.Global.getUriFor(name), false, observer)
        }
        // Back on Wi-Fi, shell access is started again by itself if the sound needs it, rather than waiting for the
        // person to turn wireless debugging on (user decision).
        val wifi = android.net.NetworkRequest.Builder().addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI).build()
        app.getSystemService(android.net.ConnectivityManager::class.java).registerNetworkCallback(
            wifi,
            object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    onWifi = true
                    if (!ShellHelper.paired()) return
                    scope.launch {
                        delay(WIFI_SETTLE_MS)
                        startTried = false
                        syncNow(changed = true)
                    }
                }

                override fun onLost(network: android.net.Network) {
                    onWifi = false
                }
            },
        )
    }

    /** Whether Wi-Fi is connected, which wireless debugging needs. */
    @Volatile private var onWifi = true


    /**
     * The stage in Eigentone ended by itself, as when Android's audio server restarts. Started again after a moment, as
     * it was otherwise still shown as running, with the EQ's own width left off for it. Not more than a few times
     * close together, in case the phone keeps refusing it.
     */
    private suspend fun stageLost() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastLostAt > LOST_FORGET_MS) lostInARow = 0
        lastLostAt = now
        lostInARow++
        mutex.withLock { if (stageAt == StageAt.HERE) forgetApplied() }
        if (lostInARow > MAX_LOST) Log.w(TAG, "The stage keeps stopping, so it waits for the next change") else {
            delay(LOST_WAIT_MS)
            syncNow(changed = true)
        }
    }
    private var lastLostAt = 0L
    private var lostInARow = 0

    /** Nothing is taken as sent, so everything the sound needs is sent again. */
    private fun forgetApplied() {
        appliedSkip = null
        applied = 0.0
        appliedWidth = 0.0
        appliedCrossfeed = 0.0
        appliedStudio = null
        appliedHold = false
        reverbSession = 0
        volumesSent = null
    }

    /** Checks again, such as on returning from Settings or the Shizuku app. */
    fun refresh() {
        if (!::app.isInitialized) return
        scope.launch {
            // A real check here, as the helper can stop without Eigentone sending anything, as after a restart.
            if (ShellHelper.paired()) ShellHelper.refresh()
            startTried = false
            syncNow(changed = true)
        }
    }

    /** Asks Shizuku to allow Eigentone, with Shizuku's own prompt. */
    fun requestShizukuAccess() {
        runCatching { Shizuku.requestPermission(PERMISSION_CODE) }.onFailure { Log.w(TAG, "Couldn't ask Shizuku", it) }
    }

    /** Opens the Shizuku app, or null if it isn't installed. */
    fun shizukuLaunchIntent(context: Context): Intent? =
        context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun sync(changed: Boolean) {
        if (!::app.isInitialized) return
        scope.launch { syncNow(changed) }
    }

    /**
     * Brings Mono audio and blending in line with the sound. Mono audio is only turned on after a change, such as
     * picking a preset or shell access becoming usable, so Mono audio turned off in Android's settings isn't turned
     * back on.
     */
    private suspend fun syncNow(changed: Boolean): Unit = mutex.withLock {
        val amount = Mono.amount(Repo.state.value, Repo.hearingCheckRunning.value)
        val widthWant = RealWidth.amount(Repo.state.value, Repo.hearingCheckRunning.value, amount)
        val crossfeedWant = Crossfeed.amount(Repo.state.value, Repo.hearingCheckRunning.value, amount)
        val studioMixWant = io.github.dragjon.eigentone.data.Studio.amount(Repo.state.value, Repo.hearingCheckRunning.value)
        val balanceWant = TrueBalance.wanted(Repo.state.value, Repo.output.value.key, Repo.hearingCheckRunning.value)
        var access = access()
        // Eigentone's own balance does the job wherever it runs, so Android's is no longer set: needing it was the
        // last thing that switched wireless debugging on, and off Wi-Fi it couldn't follow a change (user decision).
        // The helper is only wanted to centre a balance an earlier version set there.
        val balanceNeedsHelper = prefs().getBoolean(KEY_BALANCE_OWNED, false) && abs(readBalance()) > TrueBalance.SAME
        // The stage runs in Eigentone itself once it holds the shell's audio routing, so only Mono audio, the balance
        // and lending that need the helper then.
        val held = StageHost.held(app)
        // Likewise full Mono comes from the stage blending all the way, so the helper is only wanted to turn off a
        // Mono audio an earlier version turned on (user decision).
        val monoNeedsHelper = prefs().getBoolean(KEY_OWNED, false) && readMono()
        // The helper's main job is lending the permissions, after a restart or an update. Lent, it isn't wanted.
        val helperWanted = monoNeedsHelper || balanceNeedsHelper || !held
        // Only on Wi-Fi, where wireless debugging can run. Off it, switching wireless debugging on only made Android
        // refuse, again each time the Mono row was shown (seen on a Galaxy A54 while Mono changed off Wi-Fi).
        if (helperWanted && access == Access.HELPER_STOPPED && !startTried && onWifi) {
            startTried = true
            if (ShellHelper.start(allowSwitchingOn = true, automatically = true)) access = access()
        }
        // Each helper lends the stage's permission to Eigentone, which keeps it until its process ends.
        if (!held && access == Access.READY && ShellHelper.paired() && hostAskedOf != ShellHelper.generation) {
            hostAskedOf = ShellHelper.generation
            val answer = ShellHelper.send("host ${app.packageName}")
            if (answer != "ok") Log.w(TAG, "Stage host not attached: $answer") else {
                hostDueBy = android.os.SystemClock.elapsedRealtime() + HOST_WAIT_MS
                scope.launch {
                    delay(HOST_WAIT_MS)
                    if (!StageHost.held(app)) syncNow(changed = true)
                }
            }
        }
        val at = when {
            held -> StageAt.HERE
            // About to be lent, so it starts once, here. Started in the helper meanwhile, it moved a few seconds later,
            // and the song broke up both times (user report).
            access == Access.READY && stageAt != StageAt.HELPER && android.os.SystemClock.elapsedRealtime() < hostDueBy -> StageAt.NONE
            access == Access.READY -> StageAt.HELPER
            else -> StageAt.NONE
        }
        // A helper started again is a new process, which has been told nothing yet.
        if (at == StageAt.HELPER && stageAt == at && stageHelper != ShellHelper.generation) forgetApplied()
        stageHelper = ShellHelper.generation
        if (at != stageAt) {
            // Moving, so the old place lets go before the new one starts, and everything is sent again.
            Log.i(TAG, "Stage moves from $stageAt to $at")
            // A helper from before Eigentone last restarted may still run one, though this process never used it.
            stopStage(if (stageAt == StageAt.NONE && at == StageAt.HERE) StageAt.HELPER else stageAt, access)
            stageAt = at
            forgetApplied()
        }
        val stage = at != StageAt.NONE
        val wantFull = Mono.full(amount)
        // Full Mono is the stage blending all the way, rather than Android's Mono audio setting, which only the helper
        // can change and so needed wireless debugging (user decision). The same sound for what the stage carries.
        val blend = if (wantFull) 1.0 else Mono.blend(amount)
        // Video apps skip the stage, so it's set before anything starts the stage, the hold below included: sent after,
        // it started the stage again at once, and the song broke up twice (user report). Not while blending, which is
        // for hearing and matters more than sync.
        val inSync = blend <= 0.0
        val videoSkip = inSync && Repo.state.value.videoInSync
        val gamesSkip = inSync && Repo.state.value.gamesInSync
        // Apps left alone skip it whatever else is on, Mono included, as they were chosen by name.
        val skipList = (VideoApps.uids(app, videoSkip, gamesSkip) + VideoApps.uidsOf(app, Repo.state.value.leaveAlone)).distinct().sorted().joinToString(",").ifEmpty { "-" }
        val skipWant = "$skipList ${if (gamesSkip) 1 else 0}"
        if (stage && skipWant != appliedSkip) {
            val error = writeSkip(skipWant)
            appliedSkip = if (error == null) skipWant else null
            if (error != null) Log.w(TAG, "Video apps not left out of the stage: $error")
        } else if (!stage) {
            appliedSkip = null
        }
        // While the current preset or any saved one uses an effect of the stage's, it runs all the time Eigentone is
        // on, playing the plain sound when the one in use doesn't need it. Started and stopped as effects came and
        // went, each start made Android restart the playing app's sound to send it to the stage, and switching to a
        // preset with Studio broke up (user report). Without any such preset it isn't run, as it delays media.
        val holdWant = stage && Repo.state.value.enabled && usesStage(Repo.state.value)
        if (holdWant && !appliedHold) appliedHold = writeHold(true) == null
        // The first time shell access works, it grants what Eigentone otherwise asks for screen by screen. Only once,
        // so turning one off afterwards stays the user's choice.
        if (access == Access.READY && !prefs().getBoolean(KEY_SET_UP, false)) {
            val failed = setUpLocked()
            prefs().edit().putBoolean(KEY_SET_UP, true).apply()
            if (failed != null) Log.w(TAG, "Setup through shell access left out: $failed")
        }
        var owned = prefs().getBoolean(KEY_OWNED, false)
        val isOn = readMono()
        when (Mono.step(false, owned, isOn)) {
            Mono.Step.TURN_ON -> if (changed && access == Access.READY && writeMono(true)) owned = setOwned(true)
            Mono.Step.TURN_OFF -> if (access == Access.READY && writeMono(false)) owned = setOwned(false)
            Mono.Step.FORGET -> owned = setOwned(false)
            Mono.Step.NONE -> Unit
        }
        var blendError: String? = null
        if (stage && (blend != applied || (blend > 0.0 && changed))) {
            blendError = writeBlend(blend)
            applied = if (blendError == null) blend else 0.0
        } else if (!stage) {
            applied = 0.0
        }
        var widthError: String? = null
        if (stage && (widthWant != appliedWidth || (widthWant > 0.0 && changed))) {
            widthError = writeWidth(widthWant)
            appliedWidth = if (widthError == null) widthWant else 0.0
        } else if (!stage) {
            appliedWidth = 0.0
        }
        var crossfeedError: String? = null
        if (stage && (crossfeedWant != appliedCrossfeed || (crossfeedWant > 0.0 && changed))) {
            crossfeedError = writeAmount("crossfeed", crossfeedWant) { it.setCrossfeed(crossfeedWant.toFloat()) }
            appliedCrossfeed = if (crossfeedError == null) crossfeedWant else 0.0
        } else if (!stage) {
            appliedCrossfeed = 0.0
        }
        // Studio: the chosen impulse response's file, which the helper loads once, and the mix.
        val studioPath = if (studioMixWant > 0.0) StudioFiles.pathOf(app, Repo.state.value.current.tone.studio) else null
        val studioWant = studioPath?.let { "$it|${"%.3f".format(java.util.Locale.ROOT, studioMixWant)}" }
        var studioError: String? = if (studioMixWant > 0.0 && studioPath == null) "the impulse response file is missing" else null
        if (stage && (studioWant != appliedStudio || (studioWant != null && changed))) {
            studioError = writeStudio(studioPath.orEmpty(), if (studioPath == null) 0.0 else studioMixWant)
            appliedStudio = if (studioError == null) studioWant else null
        } else if (!stage) {
            appliedStudio = null
        }
        // Reverb runs on the stage's own playback, which carries every app's media, so it isn't limited to apps that
        // announce their audio. Asked each time, as the stage's session changes whenever it starts again.
        val reverbWant = Processing.reverbFor(Repo.state.value, Repo.hearingCheckRunning.value) != ReverbRoom.OFF
        var reverbError: String? = null
        if (stage && (reverbWant || reverbSession != 0)) {
            val answer = if (stageAt == StageAt.HERE) {
                here { ShellEngine.setReverb(reverbWant).let { (session, error) -> if (error == null) "ok $session" else "error $error" } } ?: "error"
            } else if (ShellHelper.paired()) {
                ShellHelper.send("reverb ${if (reverbWant) 1 else 0}") ?: "error shell access stopped"
            } else {
                shizukuService()?.let { runCatching { it.setReverb(reverbWant) }.getOrElse { e -> "error ${e.message}" } } ?: "error Shizuku isn't connected"
            }
            reverbSession = if (reverbWant && answer.startsWith("ok ")) answer.removePrefix("ok ").trim().toIntOrNull() ?: 0 else 0
            if (reverbWant && reverbSession == 0) reverbError = answer.removePrefix("error ").removePrefix("ok ").trim()
        } else if (!stage) {
            reverbSession = 0
        }
        if (!holdWant && appliedHold) {
            if (stage) writeHold(false)
            appliedHold = false
        }
        syncAppVolumes(access)
        var balanceOwned = prefs().getBoolean(KEY_BALANCE_OWNED, false)
        val written = prefs().getFloat(KEY_BALANCE_WRITTEN, 0f).toDouble()
        when (TrueBalance.step(0.0, balanceOwned, readBalance(), written, changed)) {
            TrueBalance.Step.WRITE -> if (access == Access.READY && writeBalance(balanceWant)) balanceOwned = setBalanceOwned(true, balanceWant)
            TrueBalance.Step.RELEASE -> if (access == Access.READY && writeBalance(0.0)) balanceOwned = setBalanceOwned(false, 0.0)
            TrueBalance.Step.FORGET -> balanceOwned = setBalanceOwned(false, 0.0)
            TrueBalance.Step.NONE -> Unit
        }
        // Wireless debugging is only switched on to lend the permissions. Once Eigentone holds them, and nothing an
        // earlier version set waits to be undone, it goes back off, ending the helper (user decision).
        if (held || StageHost.held(app)) {
            val undone = !(prefs().getBoolean(KEY_OWNED, false) && readMono()) &&
                !(balanceOwned && abs(readBalance()) > TrueBalance.SAME)
            if (undone && ShellHelper.switchOffIfOurs()) access = access()
        }
        val status = Status(
            access = access,
            wanted = amount,
            isOn = readMono(),
            owned = owned,
            blending = applied,
            blendError = blendError ?: _status.value.blendError.takeIf { blend > 0.0 && applied == 0.0 },
            builtIn = usesBuiltIn(),
            balanceWanted = balanceWant,
            balanceNow = readBalance(),
            balanceOwned = balanceOwned,
            widthWanted = widthWant,
            widening = appliedWidth,
            widthError = widthError ?: _status.value.widthError.takeIf { widthWant > 0.0 && appliedWidth == 0.0 },
            reverbSession = reverbSession,
            reverbError = reverbError,
            crossfeedWanted = crossfeedWant,
            crossfeeding = appliedCrossfeed,
            crossfeedError = crossfeedError ?: _status.value.crossfeedError.takeIf { crossfeedWant > 0.0 && appliedCrossfeed == 0.0 },
            studioWanted = studioMixWant,
            studioMix = if (appliedStudio != null) studioMixWant else 0.0,
            studioError = studioError ?: _status.value.studioError.takeIf { studioMixWant > 0.0 && appliedStudio == null },
            stageReady = stage,
            codecReady = access == Access.READY || (at == StageAt.HERE && StageHost.heldBluetooth(app)),
        )
        if (status.access != _status.value.access) requestVolume()
        val wasLeftOn = _status.value.leftOn
        val balanceWasLeftOn = _status.value.balanceLeftOn
        _status.value = status
        if (status.leftOn && !wasLeftOn) warnLeftOn() else if (!status.leftOn && wasLeftOn) clearWarning()
        if (status.balanceLeftOn && !balanceWasLeftOn) {
            warn(BALANCE_NOTIFICATION_ID, R.string.balance_left_on_title, R.string.balance_left_on_body)
        } else if (!status.balanceLeftOn && balanceWasLeftOn) {
            app.getSystemService(NotificationManager::class.java)?.cancel(BALANCE_NOTIFICATION_ID)
        }
    }

    /** The built-in shell access is used once it's paired, and Shizuku only otherwise. */
    private fun usesBuiltIn(): Boolean = ShellHelper.paired() || !shizukuInstalled()

    private suspend fun access(): Access {
        if (ShellHelper.paired()) {
            // Trusted while running, as a command that fails marks it stopped. Checked otherwise.
            if (ShellHelper.status.value.state == ShellHelper.State.RUNNING) return Access.READY
            return if (ShellHelper.refresh()) Access.READY else Access.HELPER_STOPPED
        }
        return runCatching {
            when {
                !pingShizuku() -> if (shizukuInstalled()) Access.SHIZUKU_NOT_RUNNING else Access.NONE
                Shizuku.isPreV11() -> Access.SHIZUKU_NOT_RUNNING
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> Access.READY
                Shizuku.shouldShowRequestPermissionRationale() -> Access.SHIZUKU_DENIED
                else -> Access.SHIZUKU_NOT_ALLOWED
            }
        }.getOrDefault(Access.SHIZUKU_NOT_RUNNING)
    }

    private fun pingShizuku(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    private fun shizukuInstalled(): Boolean = runCatching { app.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0) }.isSuccess

    private fun readMono(): Boolean = runCatching { Settings.System.getInt(app.contentResolver, SETTING, 0) == 1 }.getOrDefault(false)

    /**
     * Grants Eigentone's notification, notification access and battery exemption through shell access. Returns what
     * didn't work, or null when everything did.
     */
    suspend fun setUp(): String? = mutex.withLock {
        if (access() != Access.READY) return@withLock "shell access isn't running"
        setUpLocked()
    }

    private suspend fun setUpLocked(): String? {
        if (ShellHelper.paired()) {
            val answer = ShellHelper.send("setup") ?: return "shell access stopped"
            return if (answer == "ok") null else answer.removePrefix("error ").trim()
        }
        val service = shizukuService() ?: return "Shizuku isn't connected"
        return runCatching { service.setUp() }.getOrElse { it.message ?: "Shizuku failed" }
    }

    /**
     * The apps with a started player, as package and audio usage, or null without shell access. Read without the
     * lock, as it changes nothing and is asked for often.
     */
    suspend fun playingApps(): List<Pair<String, Int>>? {
        if (!::app.isInitialized || !_status.value.stageReady) return null
        val text = if (stageAt == StageAt.HERE) {
            runCatching { withContext(Dispatchers.IO) { ShellEngine.useContext(app); ShellEngine.players() } }.getOrNull() ?: return null
        } else if (ShellHelper.paired()) {
            val answer = ShellHelper.send("players") ?: return null
            if (!answer.startsWith("ok")) return null
            answer.removePrefix("ok").trim()
        } else {
            val service = shizukuService() ?: return null
            runCatching { service.players() }.getOrNull() ?: return null
        }
        return text.split(',').mapNotNull { entry ->
            val (pkg, usage) = entry.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
            pkg to (usage.toIntOrNull() ?: return@mapNotNull null)
        }
    }

    /** What shell access could still grant: the notification, notification access and the battery exemption. */
    fun missingSetup(context: Context): Int {
        var missing = 0
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            missing++
        }
        if (!MediaWatcher.isAllowed(context)) missing++
        if (!context.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)) missing++
        return missing
    }

    private suspend fun readLevels(stop: Boolean): String? = if (stageAt == StageAt.HERE) {
        withContext(Dispatchers.IO) { ShellEngine.useContext(app); runCatching { "ok " + ShellEngine.levels(stop) }.getOrNull() }
    } else if (ShellHelper.paired()) {
        ShellHelper.send(if (stop) "levels stop" else "levels")
    } else {
        shizukuService()?.let { runCatching { "ok " + it.levels(stop) }.getOrNull() }
    }

    private var volumesSent: String? = null

    /** Longer than lending takes: 4.3 seconds measured on a Galaxy A54 just after an update. */
    private const val HOST_WAIT_MS = 10_000L

    /** Marks app volumes as sent to Eigentone's own stage rather than to a helper. */
    private const val VOLUMES_HERE = -2
    private var volumesHelper = -1
    private val _appVolumesError = MutableStateFlow<String?>(null)
    val appVolumesError: StateFlow<String?> = _appVolumesError.asStateFlow()

    /** Sends apps' volumes to the helper when they change, or when a new helper starts. */
    private suspend fun syncAppVolumes(access: Access) {
        val spec = AppVolumes.spec(Repo.state.value, LoudnessWatcher.changes.value)
        // Where the stage runs, as the players' list with whose each is comes with the stage's permission.
        if (stageAt == StageAt.NONE) {
            volumesSent = null
            return
        }
        val where = if (stageAt == StageAt.HERE) VOLUMES_HERE else ShellHelper.generation
        if (spec == volumesSent && volumesHelper == where) return
        if (spec.isEmpty() && volumesSent == null) {
            volumesSent = spec
            volumesHelper = where
            return
        }
        val error = if (stageAt == StageAt.HERE) {
            here { ShellEngine.setAppVolumes(spec); null }
        } else if (ShellHelper.paired()) {
            val answer = ShellHelper.send("appvolume $spec") ?: "error shell access stopped"
            if (answer.startsWith("ok")) null else answer.removePrefix("error ").trim()
        } else {
            val service = shizukuService()
            if (service == null) "Shizuku isn't connected" else runCatching { service.setAppVolumes(spec); null }.getOrElse { it.message ?: "Shizuku failed" }
        }
        _appVolumesError.value = error
        if (error == null) {
            volumesSent = spec
            volumesHelper = where
        }
    }

    /** Android's own balance, centred when it was never set. */
    private fun readBalance(): Double =
        runCatching { Settings.System.getFloat(app.contentResolver, BALANCE_SETTING, 0f).toDouble() }.getOrDefault(0.0)

    private suspend fun writeBalance(value: Double): Boolean {
        val text = "%.3f".format(java.util.Locale.ROOT, value)
        val worked = if (ShellHelper.paired()) {
            ShellHelper.send("balance $text") == "ok"
        } else {
            val service = shizukuService() ?: return false
            runCatching { service.setBalance(value.toFloat()) }.getOrElse {
                Log.w(TAG, "Balance not set", it)
                -1
            } == 0
        }
        return worked && abs(readBalance() - value) <= TrueBalance.SAME
    }

    private fun setBalanceOwned(owned: Boolean, written: Double): Boolean {
        prefs().edit().putBoolean(KEY_BALANCE_OWNED, owned).putFloat(KEY_BALANCE_WRITTEN, written.toFloat()).apply()
        return owned
    }

    private suspend fun writeMono(on: Boolean): Boolean {
        val worked = if (ShellHelper.paired()) {
            ShellHelper.send("mono ${if (on) 1 else 0}") == "ok"
        } else {
            val service = shizukuService() ?: return false
            runCatching { service.setMono(on) }.getOrElse {
                Log.w(TAG, "Mono audio not switched", it)
                remote = null
                -1
            } == 0
        }
        // Checked rather than trusted, as the command can succeed without the setting taking.
        return worked && readMono() == on
    }

    /** Sends [command] with [amount] to the helper, or calls Shizuku's side. Returns null when it worked. */
    /** Keeps the stage running through Bypass, or lets it go. Null when it worked. */
    private suspend fun writeHold(on: Boolean): String? {
        if (stageAt == StageAt.HERE) return here { ShellEngine.setHold(on) }
        if (ShellHelper.paired()) {
            val answer = ShellHelper.send("hold ${if (on) 1 else 0}") ?: return "shell access stopped"
            return if (answer == "ok") null else answer.removePrefix("error ").trim()
        }
        val service = shizukuService() ?: return "Shizuku isn't connected"
        // A Shizuku side left from an older version doesn't know it, which only means the old behaviour.
        return runCatching { service.setHold(on) }.getOrElse { it.message ?: it.javaClass.simpleName }
    }

    private suspend fun writeAmount(command: String, amount: Double, shizuku: (IMonoService) -> String?): String? {
        if (stageAt == StageAt.HERE && command == "crossfeed") return here { ShellEngine.setCrossfeed(amount.toFloat()) }
        if (ShellHelper.paired()) {
            val answer = ShellHelper.send("$command ${"%.3f".format(java.util.Locale.ROOT, amount)}") ?: return "shell access stopped"
            return if (answer == "ok") null else answer.removePrefix("error ").trim()
        }
        val service = shizukuService() ?: return "Shizuku isn't connected"
        return runCatching { shizuku(service) }.getOrElse {
            remote = null
            it.message ?: it.javaClass.simpleName
        }
    }

    /** Sends Studio's file and mix to the helper, or to Shizuku's side. Returns null when it worked. */
    /** Sends "<uids> <games>", as built in [syncNow]. */
    private suspend fun writeSkip(want: String): String? {
        if (stageAt == StageAt.HERE) {
            val (uids, games) = want.split(" ").let { it[0].takeIf { u -> u != "-" }.orEmpty() to (it.getOrNull(1) == "1") }
            return here { ShellEngine.setSkipped(uids, games) }
        }
        if (ShellHelper.paired()) {
            val answer = ShellHelper.send("skip $want") ?: return "shell access stopped"
            return if (answer == "ok") null else answer.removePrefix("error ").trim()
        }
        val service = shizukuService() ?: return "Shizuku isn't connected"
        val (uids, games) = want.split(" ").let { it[0].takeIf { u -> u != "-" }.orEmpty() to (it.getOrNull(1) == "1") }
        return runCatching { service.setSkipped(uids, games) }.getOrElse {
            remote = null
            it.message ?: it.javaClass.simpleName
        }
    }

    private suspend fun writeStudio(path: String, mix: Double): String? {
        val m = "%.3f".format(java.util.Locale.ROOT, mix)
        if (stageAt == StageAt.HERE) return here { ShellEngine.setStudio(path, mix.toFloat()) }
        if (ShellHelper.paired()) {
            val answer = ShellHelper.send("studio $m $path".trim()) ?: return "shell access stopped"
            return if (answer == "ok") null else answer.removePrefix("error ").trim()
        }
        val service = shizukuService() ?: return "Shizuku isn't connected"
        return runCatching { service.setStudio(path, mix.toFloat()) }.getOrElse {
            remote = null
            it.message ?: it.javaClass.simpleName
        }
    }

    /** Returns null when the width is running as asked, or what went wrong. */
    private suspend fun writeWidth(amount: Double): String? {
        if (stageAt == StageAt.HERE) return here { ShellEngine.setWidth(amount.toFloat()) }
        if (ShellHelper.paired()) {
            val answer = ShellHelper.send("width ${"%.3f".format(java.util.Locale.ROOT, amount)}") ?: return "shell access stopped"
            return if (answer == "ok") null else answer.removePrefix("error ").trim()
        }
        val service = shizukuService() ?: return "Shizuku isn't connected"
        return runCatching { service.setWidth(amount.toFloat()) }.getOrElse {
            remote = null
            it.message ?: it.javaClass.simpleName
        }
    }

    /** Returns null when the blend is running as asked, or what went wrong. */
    private suspend fun writeBlend(amount: Double): String? {
        if (stageAt == StageAt.HERE) return here { ShellEngine.setBlend(amount.toFloat()) }
        if (ShellHelper.paired()) {
            val answer = ShellHelper.send("blend ${"%.3f".format(java.util.Locale.ROOT, amount)}") ?: return "shell access stopped"
            return if (answer == "ok") null else answer.removePrefix("error ").trim()
        }
        val service = shizukuService() ?: return "Shizuku isn't connected"
        return runCatching { service.setBlend(amount.toFloat()) }.getOrElse {
            remote = null
            it.message ?: it.javaClass.simpleName
        }
    }

    /** Runs [block] on the stage in Eigentone's own process. Returns null when it worked, or what went wrong. */
    private suspend fun here(block: () -> String?): String? = withContext(Dispatchers.IO) {
        ShellEngine.useContext(app)
        runCatching(block).getOrElse {
            Log.w(TAG, "Stage in Eigentone failed", it)
            it.message ?: it.javaClass.simpleName
        }
    }

    /** Stops the stage where it ran, [from], so it never runs in two places at once. */
    private suspend fun stopStage(from: StageAt, access: Access) {
        // The hold goes first, wherever it was: left on, the old stage ran on beside the new one, each capturing the
        // other's sound, and nothing reached the headphones (seen on a Galaxy A54 as the stage moved into the app).
        when (from) {
            StageAt.HERE -> here {
                ShellEngine.stopNow()
                ShellEngine.setAppVolumes("")
                null
            }
            StageAt.HELPER -> if (access == Access.READY) {
                if (ShellHelper.paired()) {
                    ShellHelper.send("appvolume ")
                    // One that can't stop its stage is ended, as two stages at once leave no sound at all.
                    if (ShellHelper.send("stopstage") != "ok") {
                        Log.w(TAG, "The helper didn't stop its stage, so it's ended")
                        ShellHelper.send("quit")
                    }
                } else {
                    shizukuService()?.let { s -> runCatching { s.stopStage() } }
                }
            }
            StageAt.NONE -> Unit
        }
    }

    /** Shizuku's side of things, started through Shizuku the first time it's needed and kept while the app runs. */
    private suspend fun shizukuService(): IMonoService? {
        remote?.takeIf { runCatching { it.asBinder().pingBinder() }.getOrDefault(false) }?.let { return it }
        remote = null
        return withTimeoutOrNull(BIND_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                val conn = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                        val service = binder?.takeIf { it.pingBinder() }?.let(IMonoService.Stub::asInterface)
                        remote = service
                        if (continuation.isActive) continuation.resume(service)
                    }

                    override fun onServiceDisconnected(name: ComponentName?) {
                        remote = null
                    }
                }
                connection?.let { old -> runCatching { Shizuku.unbindUserService(serviceArgs, old, false) } }
                connection = conn
                runCatching { Shizuku.bindUserService(serviceArgs, conn) }.onFailure {
                    Log.w(TAG, "Couldn't start the Shizuku service", it)
                    if (continuation.isActive) continuation.resume(null)
                }
            }
        }
    }

    private fun prefs() = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Kept on disk, so Mono audio Eigentone turned on is still handed back after the app was closed. */
    private fun setOwned(owned: Boolean): Boolean {
        prefs().edit().putBoolean(KEY_OWNED, owned).apply()
        return owned
    }

    /** Shell access stopped while Mono audio was on, so it has to be turned off in Android's settings. */
    private fun warnLeftOn() = warn(NOTIFICATION_ID, R.string.mono_left_on_title, R.string.mono_left_on_body)

    /** Says a setting Eigentone changed is still on, with a tap to Android's accessibility settings, where it's undone. */
    private fun warn(id: Int, title: Int, body: Int) {
        val manager = app.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, app.getString(R.string.mono_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            app,
            id,
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_eigentone)
            .setContentTitle(app.getString(title))
            .setContentText(app.getString(body))
            .setStyle(Notification.BigTextStyle().bigText(app.getString(body)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(id, notification) }
    }

    private fun clearWarning() {
        app.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }
}
