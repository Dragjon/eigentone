package io.github.dragjon.eigentone.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.IBinder
import android.service.quicksettings.TileService
import android.content.ComponentName
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.KnownOutputs
import io.github.dragjon.eigentone.data.LeaveAlone
import io.github.dragjon.eigentone.data.Profiles
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Keeps the effect alive in the background and reacts to players and output changes. */
class AudioService : Service() {

    private data class Inputs(
        val state: AppState,
        val attenuation: Double,
        val night: Boolean,
        val suspended: Boolean,
        val comparing: Boolean,
        val outputKey: String,
        val systemBalance: Boolean,
        val realWidth: Boolean,
        val reverbSession: Int,
        val leftAlone: String?,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val engineDispatcher = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + engineDispatcher)

    private val engine = EffectEngine { Repo.status.value = it }
    private lateinit var audioManager: AudioManager
    private val mediaWatcher by lazy {
        MediaWatcher(this, Repo::onPlayingAppChanged, { Repo.nowPlaying.value = it }, shellPlayers = MonoSwitch::playingApps)
    }
    private var lastNotified: List<Any?>? = null
    private var settleJob: Job? = null
    @Volatile private var outputDeviceType = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1) == AudioManager.STREAM_MUSIC) {
                MonoSwitch.requestVolume()
                volumeChanged.trySend(Unit)
            }
        }
    }

    private val power by lazy { getSystemService(android.os.PowerManager::class.java) }

    /** Wakes the volume check when Android says the volume changed, so it needn't check often to follow a press. */
    private val volumeChanged = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)

    private val sessionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val session = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, AudioEffect.ERROR)
            val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: "Unknown app"
            scope.launch {
                when (intent.action) {
                    AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION ->
                        engine.sessionOpened(session, pkg)
                    AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION ->
                        engine.sessionClosed(session)
                }
            }
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            onOutputChanged()
            // Android lists what's already connected as soon as it's asked to tell of changes, and making the effect
            // afresh for that broke up the music a moment after each start.
            if (knownOutputs.added(outputs(added))) resyncSoon("output added")
        }

        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
            onOutputChanged()
            if (knownOutputs.removed(outputs(removed), outputs(audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)))) resyncSoon("output removed")
        }
    }

    /** The outputs already connected. */
    private val knownOutputs = KnownOutputs()

    private fun outputs(devices: Array<out AudioDeviceInfo>) = devices.filter(::realOutput).map {
        KnownOutputs.Output(
            it.id, it.type, it.productName?.toString().orEmpty(),
            it.sampleRates.sorted(), it.encodings.sorted(), it.channelMasks.sorted(),
        )
    }

    /** Somewhere sound is heard, rather than a microphone or the stage's own route. */
    private fun realOutput(device: AudioDeviceInfo) = device.isSink && device.type != AudioDeviceInfo.TYPE_REMOTE_SUBMIX

    /**
     * Sends every setting again now, and makes the effect afresh once the change has settled, since some phones reset
     * the effect as sound moves to another output or back from a call, a moment after saying so, and some in a way
     * resending can't undo (issue #5).
     */
    private fun resyncSoon(reason: String) {
        resyncJob?.cancel()
        resyncJob = scope.launch {
            OutputFormat.log(this@AudioService, reason)
            engine.resync(reason)
            delay(RESYNC_SETTLE_MS)
            OutputFormat.log(this@AudioService, "$reason, settled")
            engine.recreate("$reason, settled")
        }
    }
    private var resyncJob: Job? = null

    /** The phone's audio mode when last checked, so the end of a call can be noticed. */
    private var lastAudioMode = AudioManager.MODE_NORMAL

    /** A call hands the sound to the phone app and back, which can reset the effect like an output change. */
    @Synchronized
    private fun onAudioMode(mode: Int) {
        val ended = mode == AudioManager.MODE_NORMAL && lastAudioMode != AudioManager.MODE_NORMAL
        lastAudioMode = mode
        if (ended) resyncSoon("call ended")
    }

    /**
     * Android's word that a call started or ended, from Android 12. Checked for once a second otherwise, which left
     * the sound wrong for up to that much longer as a podcast resumed (issue #5).
     */
    private var modeListener: Any? = null

    private fun listenForCalls() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val listener = AudioManager.OnModeChangedListener(::onAudioMode)
        runCatching { audioManager.addOnModeChangedListener(mainExecutor, listener) }.onSuccess { modeListener = listener }
    }

    private fun stopListeningForCalls() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        (modeListener as? AudioManager.OnModeChangedListener)?.let { runCatching { audioManager.removeOnModeChangedListener(it) } }
        modeListener = null
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        audioManager = getSystemService(AudioManager::class.java)
        createChannel()
        startInForeground(Repo.state.value)

        registerReceiver(
            sessionReceiver,
            IntentFilter().apply {
                addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
                addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
            },
            // Players are other apps, so this has to accept external broadcasts.
            RECEIVER_EXPORTED,
        )
        // Android's own, sent by the system alone. It also comes for a finer step within a step, which the step itself
        // doesn't show, so the volume is read again through shell access.
        registerReceiver(volumeReceiver, IntentFilter(VOLUME_CHANGED_ACTION), RECEIVER_NOT_EXPORTED)
        knownOutputs.added(outputs(audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)))
        audioManager.registerAudioDeviceCallback(deviceCallback, null)
        listenForCalls()
        onOutputChanged()
        scope.launch {
            combine(Repo.comparing, Repo.hearingCheckRunning) { comparing, checking -> comparing || checking }
                .distinctUntilChanged()
                .collect { busy -> if (!busy) onOutputChanged() }
        }

        scope.launch {
            // The notification names the device and the apps, which change without the settings changing.
            combine(Repo.nowPlaying, Repo.status.map { it.mode to it.announcedApps }, Repo.output, Repo.leftAlone) { _, _, _, _ -> }
                .collect { if (Repo.state.value.enabled) updateNotification(Repo.state.value) }
        }
        scope.launch {
            combine(Repo.nowPlaying, Repo.state.map { it.leaveAlone }.distinctUntilChanged()) { playing, listed -> playing to listed }
                .collectLatest { (playing, listed) ->
                    val next = LeaveAlone.next(playing, Repo.leftAlone.value, listed)
                    Repo.leftAlone.value = next.app
                    if (next.holding) {
                        delay(LeaveAlone.HOLD_MS)
                        Repo.leftAlone.value = null
                    }
                }
        }
        engine.refreshRequested = { scope.launch { engine.refresh() } }
        // Safe volume's line, kept going while the analyser is off screen. Only when the analyser or Safe volume's own
        // level switch is on, as that's the person's choice to have the output measured. With only the level switch
        // on, it's all that runs, on screen too, so Safe volume's graph works without the spectrum (user request).
        scope.launch(kotlinx.coroutines.Dispatchers.Default) {
            // Only for Safe volume's graph, which only its own switch puts the music on.
            BackgroundLevel.run(audioManager, { power.isInteractive }) {
                Repo.state.value.measureLevel &&
                    checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        }
        scope.launch {
            while (true) {
                delay(WATCHDOG_INTERVAL_MS)
                engine.watchdog()
            }
        }
        scope.launch {
            while (true) {
                // Also on Android 12 and later, in case Android doesn't say.
                onAudioMode(audioManager.mode)
                val state = Repo.state.value
                // Volume set between steps belongs to the step it was set on. Changed another way, such as with the
                // phone's buttons, it's cleared, so the buttons move by Android's own steps from where they land.
                val trimmed = state.volumeTrimDb < 0.0
                if (trimmed && audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) != state.volumeTrimIndex) {
                    // Only if the slider hasn't set a new one meanwhile: it sets Android's step first, then its own.
                    Repo.update {
                        if (it.volumeTrimIndex == state.volumeTrimIndex && it.volumeTrimDb == state.volumeTrimDb) {
                            it.copy(volumeTrimDb = 0.0, volumeTrimIndex = -1)
                        } else {
                            it
                        }
                    }
                }
                Repo.attenuationDb.value = currentAttenuationDb() - Repo.state.value.volumeTrimDb.coerceAtMost(0.0)
                // Checked again as soon as Android says the volume changed, so a button press is followed at once,
                // and once a second in case it doesn't say. Checking 4 times a second instead, while between steps,
                // woke the phone all day with nothing playing (measured on a Galaxy A54).
                // Less often with the screen off. Before Android 12 this is also the only way to hear of a call, so it
                // keeps its pace there.
                val dark = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !power.isInteractive
                kotlinx.coroutines.withTimeoutOrNull(if (dark) VOLUME_POLL_DARK_MS else VOLUME_POLL_MS) { volumeChanged.receive() }
            }
        }
        scope.launch {
            // Restarts when the schedule is edited, so a change is heard at once rather than at the next check.
            Repo.state.map { it.nightSchedule }.distinctUntilChanged().collectLatest { schedule ->
                while (true) {
                    val now = java.time.LocalTime.now()
                    Repo.scheduledNight.value = schedule.isActive(now.hour * 60 + now.minute)
                    delay(SCHEDULE_POLL_MS)
                }
            }
        }
        scope.launch {
            while (true) {
                mediaWatcher.attachIfAllowed()
                delay(MEDIA_ACCESS_POLL_MS)
            }
        }
        // Shell access names apps without a media session. When it becomes ready, as just after a restart or an
        // update, an app already playing is looked up then, since its player won't change to prompt it.
        scope.launch {
            MonoSwitch.status.map { it.access == MonoSwitch.Access.READY }.distinctUntilChanged().collect { ready ->
                if (ready) mediaWatcher.refreshPlayers()
            }
        }
        scope.launch {
            combine(
                Repo.state, Repo.attenuationDb, Repo.scheduledNight, Repo.hearingCheckRunning,
                combine(
                    Repo.comparing,
                    Repo.output,
                    MonoSwitch.status.map { Triple(it.trueBalance, it.realWidth, it.reverbSession) }.distinctUntilChanged(),
                    Repo.leftAlone,
                ) { comparing, output, shell, left -> Triple(comparing, output.key, shell to left) },
            ) { state, attenuation, night, suspended, (comparing, outputKey, others) ->
                val (shell, left) = others
                // A comparison is heard whichever app plays.
                Inputs(state, attenuation, night, suspended, comparing, outputKey, shell.first, shell.second, shell.third, left.takeUnless { comparing })
            }
                .conflate()
                .collect { inputs ->
                    // Media through the stage is heard as long after a change as the sound it has queued takes to
                    // play, and the EQ works after it, on what's mixed. So every change waits that long before
                    // reaching the EQ, and the stage's effects and the EQ change together. Applied at once, Bypass,
                    // a new preset or either side of a comparison changed the level twice, about 90 ms apart (user
                    // report). Eigentone's own test tones don't pass through the stage, so they aren't held back.
                    val lag = if (inputs.state.enabled && !inputs.suspended) stageLagMs(inputs.state) else 0L
                    val due = android.os.SystemClock.uptimeMillis() + lag
                    synchronized(pending) { pending.addLast(due to inputs) }
                    pendingSignal.trySend(Unit)
                }
        }
        scope.launch {
            while (true) {
                val head = synchronized(pending) { pending.firstOrNull() }
                if (head == null) {
                    pendingSignal.receive()
                    continue
                }
                val wait = head.first - android.os.SystemClock.uptimeMillis()
                if (wait > 0) {
                    delay(wait)
                    continue
                }
                // Everything now due, of which only the latest matters.
                val ready = synchronized(pending) {
                    var last: Inputs? = null
                    while (pending.isNotEmpty() && pending.first().first <= android.os.SystemClock.uptimeMillis()) last = pending.removeFirst().second
                    last
                } ?: continue
                applyInputs(ready)
                delay(APPLY_INTERVAL_MS)
            }
        }
    }

    /** Changes waiting to reach the EQ, with when each is due, oldest first. */
    private val pending = ArrayDeque<Pair<Long, Inputs>>()
    private val pendingSignal = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    /** The state the EQ was last given, which finishing a move keeps to rather than one still waiting. */
    @Volatile private var appliedState: AppState? = null

    /**
     * How long a change waits for the stage's sound to catch up, in milliseconds: the sound it has queued, while it
     * runs in Eigentone. A change that starts the stage waits for it to start playing first, so its effects and the
     * EQ still arrive together.
     */
    private suspend fun stageLagMs(state: AppState): Long {
        val engine = io.github.dragjon.eigentone.shell.ShellEngine
        engine.queuedMs()?.let { return it.toLong() }
        if (engine.asleep || !MonoSwitch.stageWantedHere(state)) return 0L
        val queued = kotlinx.coroutines.withTimeoutOrNull(STAGE_START_WAIT_MS) {
            var q = engine.queuedMs()
            while (q == null) {
                delay(STAGE_START_POLL_MS)
                q = engine.queuedMs()
            }
            q
        }
        return queued?.toLong() ?: 0L
    }

    private fun applyInputs(inputs: Inputs) {
        val (state, attenuation, night, suspended, comparing, outputKey, systemBalance, realWidth, reverbSession, leftAlone) = inputs
        if (!state.enabled) {
            stopSelf()
            return
        }
        engine.attenuationDb = attenuation
        engine.scheduledNight = night
        engine.suspended = suspended
        engine.comparing = comparing
        engine.outputKey = outputKey
        engine.systemBalance = systemBalance
        engine.realWidth = realWidth
        engine.captureSession = reverbSession
        engine.leaveAlone = state.leaveAlone
        engine.leftAlone = leftAlone
        appliedState = state
        engine.apply(state)
        keepSettling()
        updateNotification(state)
    }

    /** Finishes a move to a new sound. Only runs during one, so an idle service has no timer to wake for. */
    private fun keepSettling() {
        if (!engine.settling || settleJob?.isActive == true) return
        settleJob = scope.launch {
            while (engine.settling) {
                delay(SETTLE_INTERVAL_MS)
                engine.apply(appliedState ?: Repo.state.value)
            }
        }
    }

    /**
     * How far the music volume is below full. Some Bluetooth setups report 0 dB at every step, as their headphones set
     * their own volume. With shell access, the finer step some phones keep within each step counts too.
     */
    private fun currentAttenuationDb(): Double {
        val stream = AudioManager.STREAM_MUSIC
        val index = audioManager.getStreamVolume(stream)
        val max = audioManager.getStreamMaxVolume(stream)
        if (index != lastVolumeIndex || outputDeviceType != lastVolumeDevice) {
            lastVolumeIndex = index
            lastVolumeDevice = outputDeviceType
            MonoSwitch.requestVolume()
        }
        // Only a reading of this step: an older one, from before a press, would put the volume where it no longer is.
        MonoSwitch.volume.value?.takeIf { it.index == index && it.max == max && it.fine != null }?.let { reading ->
            return io.github.dragjon.eigentone.data.ShellVolume.attenuationDb(reading.position, max, FALLBACK_RANGE_DB) { step ->
                runCatching { audioManager.getStreamVolumeDb(stream, step, outputDeviceType).toDouble() }.getOrNull()
                    ?.takeIf { it.isFinite() && it < 0.0 }
            }.coerceAtMost(MAX_ATTENUATION_DB)
        }
        return stepAttenuationDb(audioManager, index, max, outputDeviceType)
    }

    private var lastVolumeIndex = -1
    private var lastVolumeDevice = -1

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TURN_OFF -> Repo.update { it.copy(enabled = false) }
            ACTION_TOGGLE_BYPASS -> Repo.update { it.copy(bypass = !it.bypass) }
            ACTION_NEXT_PRESET -> Repo.nextPreset()
        }
        // A redelivered start after the process was killed must also respect the saved state.
        if (!Repo.state.value.enabled) stopSelf()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        Repo.leftAlone.value = null
        Repo.flush()
        unregisterReceiver(sessionReceiver)
        unregisterReceiver(volumeReceiver)
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        stopListeningForCalls()
        mediaWatcher.release()
        EigentoneWidget.refresh(this)
        engine.refreshRequested = null
        // Release on the engine dispatcher so it cannot overlap an apply in progress.
        CoroutineScope(engineDispatcher).launch { engine.release() }
        scope.cancel()
        requestTileRefresh(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * Compares with the output last acted on, which is saved, so turning the EQ off and on keeps a preset
     * picked by hand, while headphones changed during that time are still noticed. Waits for an open tool,
     * which is using the sound and is checked again when it closes.
     */
    @Synchronized
    private fun onOutputChanged() {
        val detected = OutputDetector.current(this)
        val info = detected.info
        outputDeviceType = detected.deviceType
        Repo.output.value = info
        Repo.updateDevice { it.withLegacyEarsMovedTo(info).withLegacyBalanceMovedTo(info) }
        if (Repo.toolBusy) return
        val state = Repo.state.value
        if (state.lastOutputKey == info.key) return
        Repo.update { it.copy(lastOutputKey = info.key) }
        if (!state.autoSwitch) return
        Profiles.presetForNewOutput(state, state.lastOutputKey, info.key, Repo::findPreset)?.let(Repo::loadPreset)
    }

    private fun createChannel() {
        // Low importance files it under silent notifications at the bottom. This ranks it with ordinary
        // ones, and it still makes no sound. A channel's importance can't be raised later, hence a new one.
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.engine_channel), NotificationManager.IMPORTANCE_DEFAULT)
        channel.setShowBadge(false)
        channel.setSound(null, null)
        channel.enableVibration(false)
        val manager = getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(OLD_CHANNEL_ID)
        manager.createNotificationChannel(channel)
    }

    private fun startInForeground(state: AppState) {
        // The special-use type only exists from Android 14, and earlier versions don't ask for a type.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, buildNotification(state), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, buildNotification(state))
        }
    }

    private fun updateNotification(state: AppState) {
        // A blind comparison's sound is named after its preset, which would give the answer away.
        if (Repo.comparing.value) return
        val apps = appsUsing(state)
        val device = Repo.output.value.label
        val key = listOf(state.bypass, state.current.name, device, apps, Repo.leftAlone.value)
        if (key == lastNotified) return
        lastNotified = key
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(state))
        requestTileRefresh(this)
        EigentoneWidget.refresh(this)
    }

    private fun buildNotification(state: AppState): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val bypassLabel = getString(if (state.bypass) R.string.engine_resume else R.string.widget_bypass)
        // Laid out as Wavelet's is (user decision, checked against its screenshots): "Eigentone · Speaker" in the
        // header, then the apps whose sound it's shaping under a bold heading, one to a line when opened, and nothing
        // else.
        val apps = appsUsing(state)
        val left = Repo.leftAlone.value
        val list = when {
            apps.isNotEmpty() -> apps
            left != null -> listOf(getString(R.string.engine_left_alone, io.github.dragjon.eigentone.ui.appLabel(this, left)))
            // Global mode reaches every app, but without media access Android won't say which is playing.
            !io.github.dragjon.eigentone.engine.MediaWatcher.isAllowed(this) && Repo.status.value.sessions.isEmpty() -> listOf(getString(R.string.engine_every_app))
            else -> listOf(getString(R.string.engine_no_apps))
        }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_eigentone)
            .setSubText(Repo.output.value.label)
            .setContentTitle(getString(R.string.engine_apps_using))
            .setContentText(list.joinToString(", "))
            .setStyle(Notification.BigTextStyle().bigText(list.joinToString(LINE_BREAK)))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setColor(NOTIFICATION_COLOUR)
            .addAction(Notification.Action.Builder(null, getString(R.string.engine_next_preset), servicePending(ACTION_NEXT_PRESET, 3)).build())
            .addAction(Notification.Action.Builder(null, bypassLabel, servicePending(ACTION_TOGGLE_BYPASS, 1)).build())
            .addAction(Notification.Action.Builder(null, getString(R.string.engine_turn_off), servicePending(ACTION_TURN_OFF, 2)).build())
            .build()
    }

    /**
     * The names of the apps whose sound Eigentone is shaping now: the one Android says is playing, and in per-app mode
     * every app it's attached to. Global mode reaches every app, so there only the playing one can be named.
     */
    private fun appsUsing(state: AppState): List<String> {
        val packages = listOfNotNull(Repo.nowPlaying.value) +
            if (Repo.status.value.mode == "Per app") Repo.status.value.announcedApps else emptyList()
        return packages.distinct().filter { it !in state.leaveAlone }.map { io.github.dragjon.eigentone.ui.appLabel(this, it) }.distinct()
    }

    private fun servicePending(action: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code,
        Intent(this, AudioService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        /** How far the music volume is below full by Android's own steps, for when the service isn't running. */
        fun plainAttenuationDb(context: Context): Double {
            val audio = context.getSystemService(AudioManager::class.java)
            val index = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            return stepAttenuationDb(audio, index, max, OutputDetector.current(context).deviceType)
        }

        private fun stepAttenuationDb(audio: AudioManager, index: Int, max: Int, device: Int): Double {
            if (index >= max) return 0.0
            val reported = runCatching { audio.getStreamVolumeDb(AudioManager.STREAM_MUSIC, index, device).toDouble() }.getOrDefault(0.0)
            val fallback = FALLBACK_RANGE_DB * (1.0 - index.toDouble() / max)
            return if (reported.isFinite() && reported < 0.0) (-reported).coerceAtMost(MAX_ATTENUATION_DB) else fallback
        }

        /**
         * Whether it's running. After a restart with Start on boot off, Eigentone is still set to on but nothing runs,
         * so the tile and widget go by this too, or the first tap on them turned it off instead of on.
         */
        @Volatile var running = false
            private set

        private const val CHANNEL_ID = "engine_status"
        /** Puts each app on its own line in the opened notification. */
        private const val LINE_BREAK = "\n"
        private const val OLD_CHANNEL_ID = "engine"
        private const val NOTIFICATION_ID = 1
        // The logo's blue, which Android 13 and older tint the notification's icon with (it was the old amber).
        private const val NOTIFICATION_COLOUR = 0xFF1A73E8.toInt()
        private const val APPLY_INTERVAL_MS = 30L
        /** Between the steps of a move to a new sound, so a whole move takes about 150 ms. */
        private const val SETTLE_INTERVAL_MS = 10L
        /** How long a change that starts the stage waits for it to play, at most. */
        private const val STAGE_START_WAIT_MS = 1_500L
        private const val STAGE_START_POLL_MS = 20L
        private const val WATCHDOG_INTERVAL_MS = 10_000L
        private const val VOLUME_POLL_MS = 1_000L
        private const val VOLUME_POLL_DARK_MS = 5_000L
        private const val RESYNC_SETTLE_MS = 1_500L
        private const val SCHEDULE_POLL_MS = 30_000L
        private const val MEDIA_ACCESS_POLL_MS = 15_000L
        const val FALLBACK_RANGE_DB = 45.0
        private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
        private const val MAX_ATTENUATION_DB = 60.0
        private const val ACTION_NEXT_PRESET = "io.github.dragjon.eigentone.NEXT_PRESET"
        private const val ACTION_TURN_OFF = "io.github.dragjon.eigentone.TURN_OFF"
        private const val ACTION_TOGGLE_BYPASS = "io.github.dragjon.eigentone.TOGGLE_BYPASS"

        /** Throws ForegroundServiceStartNotAllowedException if the app may not start it right now. */
        fun start(context: Context) {
            context.startForegroundService(Intent(context, AudioService::class.java))
        }

        fun requestTileRefresh(context: Context) {
            TileService.requestListeningState(context, ComponentName(context, EigentoneTile::class.java))
        }
    }
}
