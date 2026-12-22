package io.github.dragjon.eigentone.shell

import android.annotation.SuppressLint
import android.app.Application
import android.content.AttributionSource
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.os.Build
import android.os.Looper
import android.util.Log
import java.util.concurrent.TimeUnit

/**
 * What Eigentone does as the shell, in a process of its own: switching Android's Mono audio, and blending left
 * and right part of the way. Android allows neither to apps, as its effects work on each channel alone and Mono
 * audio is a setting only the system and the shell may change.
 *
 * Blending reroutes media playback into a loopback, which Android allows the shell, then mixes some of each
 * channel into the other and plays the result. That adds about 90 ms, so it only runs while it's in use.
 *
 * The same stage also runs inside Eigentone's own process once [StageHost] has lent it the shell's audio routing
 * permission, so it keeps going when the helper stops with wireless debugging.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi", "SoonBlockedPrivateApi")
object ShellEngine {
    private const val TAG = "EigentoneShell"
    private const val SHELL_PACKAGE = "com.android.shell"
    private const val SHELL_UID = 2000
    private const val RATE = 48000

    /** 5 ms, small enough to add little delay and large enough to keep up. */
    /** Past this, the reading is taken as wrong rather than as the stage's queue. */
    private const val MAX_QUEUED_MS = 500.0
    private const val CHUNK_FRAMES = 240

    /** Below this, about -100 dB, the stage's output counts as silence, a reverb's tail included. */
    private const val SILENT = 1e-5f

    /**
     * How long the stage's output has to be silent before it pauses. Past the gap between songs, which in Spotify
     * is the song's quiet end and then about half a second of loading the next: half a second paused the stage
     * there, and the next song's start broke up (user report, A54 over Bluetooth). Short enough that a pause still
     * stops the stream soon, so earbuds' taps resume.
     */
    private const val PAUSE_AFTER_FRAMES = RATE * 2

    /**
     * Queued ahead of what the stage plays, so a moment's stall in the capture doesn't break the sound up. The capture
     * comes in uneven bursts and stops for a moment when an app ends or starts a song: with about 5 ms queued, the
     * next song broke up on any codec (user report, Galaxy A54). Changes to the EQ wait for what's queued, so they
     * still land with the sound.
     */
    private const val CUSHION_FRAMES = RATE * 100 / 1000

    /** How long nothing plays before the stage ends until an app plays again. */
    private const val SLEEP_AFTER_FRAMES = RATE * 60L

    /** How long the stage's sound fades in over as it starts. */
    private const val START_FADE_FRAMES = RATE * 30 / 1000

    /** Silence this long is a quiet moment, where the stage can end or let Studio go without it being heard. */
    private const val QUIET_MOMENT_FRAMES = RATE / 4

    /** How fast blending, width and crossfeed fade, as a share of their whole range a frame: all of it in 150 ms. */
    private const val EFFECT_GLIDE_PER_FRAME = 1f / (RATE * 150 / 1000)

    /** The stage's playback buffer, room for the cushion and more, so topping it up never waits. */
    private const val TRACK_BUFFER_FRAMES = RATE * 250 / 1000

    /**
     * How much the stage reads at once while paused, waiting for sound. In its usual 5 ms pieces, it woke the phone
     * 200 times a second all night with nothing playing (user report: Eigentone 96% of the battery between 3 and 4
     * am on a vivo V70). Longer pieces saved little, as the capture wakes about 50 times a second whatever is read
     * (measured on a Galaxy A54), and delayed the sound that starts it.
     */
    private const val IDLE_READ_FRAMES = RATE / 50

    /**
     * Above this much sound waiting to be read, silence is skipped. Measured on a Galaxy A54 the stage runs steadily
     * with about 12 to 25 ms waiting, so this leaves room for the capture's own 21 ms steps.
     */
    private const val SKIP_SILENCE_ABOVE_FRAMES = RATE * 40 / 1000

    @Volatile private var blend = 0f

    /** How much wider than as recorded, from 0 to 1. */
    @Volatile private var widen = 0f

    /** How much crossfeed, from 0 to 1. */
    @Volatile private var cross = 0f



    /** Whether the stage runs for reverb, which Eigentone attaches to the stage's own playback. */
    @Volatile private var forReverb = false

    /** Studio's convolution, while it's on, and which file it came from, so a mix change doesn't load it again. */
    @Volatile private var studio: io.github.dragjon.eigentone.dsp.StudioStream? = null
    private var studioKey: String? = null

    /**
     * Studio, turned off while the stage plays: faded out, and let go at the next quiet moment. Cut at once, its
     * room's sound stopped dead and the sound jumped by its delay, a hiccup (user report).
     */
    @Volatile private var studioLeaving = false

    /**
     * With nothing left for it to do, the stage ends at the next quiet moment rather than at once. Its sound is about
     * 200 ms behind apps' own, so handing it back mid-song skipped that much and broke the sound up (user report).
     */
    @Volatile private var stopWhenQuiet = false

    /** Set by the stage as it ends on its own, at a quiet moment, so a stage wanted again waits for it to go. */
    @Volatile private var quitting = false

    /**
     * Set as the stage ends after nothing has played for [SLEEP_AFTER_FRAMES], to start again as soon as an app
     * plays. Left waiting for sound all night, it kept the phone from sleeping (user report: Eigentone 96% of the
     * battery between 3 and 4 am on a vivo V70).
     */
    @Volatile private var sleeping = false
    private var watchingForSound = false

    /** Starts a sleeping stage the moment another app plays, before much of its sound has gone out unprocessed. */
    private fun watchForSound() {
        if (watchingForSound) return
        watchingForSound = true
        routeManager().registerAudioPlaybackCallback(object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<android.media.AudioPlaybackConfiguration>?) {
                if (!sleeping) return
                val own = android.os.Process.myUid()
                val playing = configs.orEmpty().any { config ->
                    val state = runCatching { config.javaClass.getMethod("getPlayerState").invoke(config) as Int }.getOrNull()
                    val uid = runCatching { config.javaClass.getMethod("getClientUid").invoke(config) as Int }.getOrNull() ?: -1
                    // Only what the stage takes, so a notification's sound doesn't wake it for nothing.
                    val usage = config.audioAttributes.usage
                    val taken = usage == AudioAttributes.USAGE_MEDIA || usage == AudioAttributes.USAGE_UNKNOWN ||
                        (usage == AudioAttributes.USAGE_GAME && !skipGames)
                    state == PLAYER_STARTED && taken && uid >= android.os.Process.FIRST_APPLICATION_UID && uid != own &&
                        uid !in skipUids
                }
                if (playing) Thread({ runCatching { wake() } }, "wake").start()
            }
        }, android.os.Handler(Looper.getMainLooper()))
    }

    @Synchronized
    private fun wake() {
        if (!sleeping) return
        sleeping = false
        runStereo()
    }

    /** Taken by the stage, which never takes the object's own lock, as [stopStage] holds that while it waits. */
    private val stageLock = Any()

    /** The audio session the stage plays on, for Eigentone to attach its reverb to, or 0 while it isn't running. */
    @Volatile private var stageSession = 0
    private var blendThread: Thread? = null
    private var context: Context? = null

    /** Turns Android's Mono audio on or off. Returns the settings command's exit code, 0 when it worked. */
    fun setMono(on: Boolean): Int = runCatching {
        val process = ProcessBuilder("/system/bin/settings", "put", "system", "master_mono", if (on) "1" else "0")
            .redirectErrorStream(true)
            .start()
        process.inputStream.readBytes()
        if (process.waitFor(5, TimeUnit.SECONDS)) process.exitValue() else -1
    }.getOrDefault(-1)

    /**
     * Grants Eigentone what it otherwise asks for one screen at a time: its notification, notification access, which
     * names the app playing, and leaving it out of battery optimisation. Only ever for this APK's own package.
     * Returns what didn't work, or null.
     */
    fun setUp(): String? {
        val pkg = io.github.dragjon.eigentone.BuildConfig.APPLICATION_ID
        val failed = mutableListOf<String>()
        if (android.os.Build.VERSION.SDK_INT >= 33 && run("/system/bin/pm", "grant", pkg, "android.permission.POST_NOTIFICATIONS") != 0) {
            failed += "notifications"
        }
        if (run("/system/bin/cmd", "notification", "allow_listener", "$pkg/$pkg.engine.EigentoneListener") != 0) failed += "notification access"
        if (run("/system/bin/cmd", "deviceidle", "whitelist", "+$pkg") != 0) failed += "battery"
        return failed.takeIf { it.isNotEmpty() }?.joinToString()
    }

    private fun run(vararg command: String): Int = runCatching {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        val code = if (process.waitFor(10, TimeUnit.SECONDS)) process.exitValue() else -1
        if (code != 0) Log.w(TAG, "${command.joinToString(" ")} exited with $code: $output")
        code
    }.getOrDefault(-1)

    /**
     * The apps playing now, as `package:usage` pairs, from Android's list of players. Android shows other apps only
     * which players exist; the shell also sees whose they are. Only started players are listed.
     */
    fun players(): String {
        val configs = if (local) {
            routeManager().activePlaybackConfigurations
        } else {
            val binder = Class.forName("android.os.ServiceManager").getMethod("getService", String::class.java).invoke(null, "audio")
            val audio = Class.forName("android.media.IAudioService\$Stub").getMethod("asInterface", android.os.IBinder::class.java).invoke(null, binder)
            audio.javaClass.getMethod("getActivePlaybackConfigurations").invoke(audio) as List<*>
        }
        return configs.mapNotNull { config ->
            config as android.media.AudioPlaybackConfiguration
            val state = config.javaClass.getMethod("getPlayerState").invoke(config) as Int
            if (state != PLAYER_STARTED) return@mapNotNull null
            val uid = config.javaClass.getMethod("getClientUid").invoke(config) as Int
            if (uid < android.os.Process.FIRST_APPLICATION_UID) return@mapNotNull null
            val pkg = packageOf(uid) ?: return@mapNotNull null
            "$pkg:${config.audioAttributes.usage}"
        }.distinct().joinToString(",")
    }

    /** Each app's volume, from 0 to [io.github.dragjon.eigentone.data.AppVolumes.MAX], by its app ID. */
    private var appVolumes: Map<Int, Float> = emptyMap()
    private var watchingPlayers = false

    /** The boosts made, by audio session, with the app each is for. */
    private val boosts = mutableMapOf<Int, Pair<Int, android.media.audiofx.LoudnessEnhancer>>()

    /**
     * Sets apps' volumes from [spec], as `package=gain` pairs, replacing those before. Below 1, Android scales each of
     * the app's players, as it does to quieten one for a notification. Above 1, a loudness effect on each of the app's
     * own audio sessions raises it, with its own limiter so peaks are held rather than clipped. Neither captures the
     * sound or adds delay. Apps make new players as they go, so it's applied again whenever the players change.
     * Returns how many players it set now.
     */
    @Synchronized
    fun setAppVolumes(spec: String): Int {
        val before = appVolumes
        appVolumes = spec.split(',').mapNotNull { pair ->
            val pkg = pair.substringBefore('=', "").trim()
            val gain = pair.substringAfter('=', "").toFloatOrNull()
                ?.coerceIn(0f, io.github.dragjon.eigentone.data.AppVolumes.MAX.toFloat()) ?: return@mapNotNull null
            uidOf(pkg)?.let { it to gain }
        }.toMap()
        if (appVolumes.isNotEmpty() && !watchingPlayers) {
            routeManager().registerAudioPlaybackCallback(object : AudioManager.AudioPlaybackCallback() {
                override fun onPlaybackConfigChanged(configs: MutableList<android.media.AudioPlaybackConfiguration>?) {
                    Thread({ runCatching { synchronized(this@ShellEngine) { applyAppVolumes(appVolumes.keys) } } }, "volumes").start()
                }
            }, android.os.Handler(Looper.getMainLooper()))
            watchingPlayers = true
            // A volume stays on the app's players after this process ends, until the app makes new ones, so they're
            // handed back their full volume as it stops. The boosts end with the process anyway.
            Runtime.getRuntime().addShutdownHook(Thread {
                runCatching { synchronized(this) { val all = appVolumes.keys; appVolumes = emptyMap(); applyAppVolumes(all) } }
            })
        }
        // Apps taken off the list are handed back their own volume.
        return applyAppVolumes(appVolumes.keys + before.keys)
    }

    /** Sets the volume and boost of every player of the apps in [uids], plain for those no longer listed. */
    private fun applyAppVolumes(uids: Set<Int>): Int {
        var set = 0
        val wantedSessions = mutableMapOf<Int, Int>()
        for (config in routeManager().activePlaybackConfigurations) {
            val uid = runCatching { config.javaClass.getMethod("getClientUid").invoke(config) as Int }.getOrNull() ?: continue
            if (uid !in uids) continue
            val gain = appVolumes[uid] ?: 1f
            runCatching {
                val proxy = config.javaClass.getMethod("getPlayerProxy").invoke(config) ?: return@runCatching
                proxy.javaClass.getMethod("setVolume", Float::class.javaPrimitiveType).invoke(proxy, gain.coerceAtMost(1f))
                set++
            }.onFailure { Log.i(TAG, "Player volume not set: ${it.cause?.message ?: it.message}") }
            // Session 0 is the whole phone's output, where a boost would raise everything, so only an app's own count.
            val session = runCatching { config.javaClass.getMethod("getSessionId").invoke(config) as Int }.getOrNull() ?: 0
            if (gain > 1f && session != 0) wantedSessions[session] = uid
        }
        // Boosts for sessions gone or no longer raised are let go, and the rest made or set.
        boosts.keys.filter { it !in wantedSessions }.forEach { session -> boosts.remove(session)?.second?.let(::letGo) }
        for ((session, uid) in wantedSessions) {
            val millibels = io.github.dragjon.eigentone.data.AppVolumes.boostMillibels(appVolumes[uid]?.toDouble() ?: 1.0)
            runCatching {
                val effect = boosts[session]?.second ?: android.media.audiofx.LoudnessEnhancer(session).also { boosts[session] = uid to it }
                effect.setTargetGain(millibels)
                effect.enabled = true
            }.onFailure { Log.i(TAG, "No boost on session $session: ${it.message}") }
        }
        return set
    }

    /** A level meter on each playing app's own audio session. */
    private val meters = mutableMapOf<Int, android.media.audiofx.Visualizer>()

    /**
     * How loud each app playing now is, as `package=dB` pairs of its average level below full scale, from a meter on
     * each of its own audio sessions, the loudest where it has several. Apps that are silent are left out. Meters are
     * made as apps start and let go as they stop. [stop] lets them all go.
     */
    @Synchronized
    fun levels(stop: Boolean = false): String {
        if (stop) {
            meters.values.forEach { runCatching { it.release() } }
            meters.clear()
            return ""
        }
        val playing = playingSessions()
        meters.keys.filter { it !in playing }.forEach { meters.remove(it)?.let { m -> runCatching { m.release() } } }
        val loudest = mutableMapOf<String, Double>()
        for ((session, pkg) in playing) {
            val meter = meters[session] ?: runCatching {
                android.media.audiofx.Visualizer(session).apply {
                    measurementMode = android.media.audiofx.Visualizer.MEASUREMENT_MODE_PEAK_RMS
                    enabled = true
                }
            }.onFailure { Log.i(TAG, "No meter on session $session: ${it.message}") }.getOrNull()?.also { meters[session] = it } ?: continue
            val reading = android.media.audiofx.Visualizer.MeasurementPeakRms()
            if (meter.getMeasurementPeakRms(reading) != android.media.audiofx.Visualizer.SUCCESS) continue
            val db = reading.mRms / 100.0
            if (db > (loudest[pkg] ?: Double.NEGATIVE_INFINITY)) loudest[pkg] = db
        }
        return loudest.entries.joinToString(",") { (pkg, db) -> "$pkg=${"%.1f".format(java.util.Locale.ROOT, db)}" }
    }

    /** Each app session with a started player, to its package. Session 0, the whole phone's output, is left out. */
    private fun playingSessions(): Map<Int, String> {
        val playing = mutableMapOf<Int, String>()
        for (config in routeManager().activePlaybackConfigurations) {
            val state = runCatching { config.javaClass.getMethod("getPlayerState").invoke(config) as Int }.getOrNull()
            if (state != PLAYER_STARTED) continue
            val uid = runCatching { config.javaClass.getMethod("getClientUid").invoke(config) as Int }.getOrNull() ?: continue
            if (uid < android.os.Process.FIRST_APPLICATION_UID) continue
            val session = runCatching { config.javaClass.getMethod("getSessionId").invoke(config) as Int }.getOrNull() ?: 0
            // Session 0 is the whole phone's output, not the app's own.
            if (session == 0) continue
            val pkg = packageOf(uid) ?: continue
            playing[session] = pkg
        }
        return playing
    }

    /**
     * Turns a boost down and off before letting it go. Android can keep an effect on a session after its last user
     * releases it, still on, so a boost let go while on stayed on (tested on a Galaxy A54).
     */
    private fun letGo(effect: android.media.audiofx.LoudnessEnhancer) {
        runCatching { effect.setTargetGain(0) }
        runCatching { effect.enabled = false }
        runCatching { effect.release() }
    }

    private var routeManager: AudioManager? = null

    /** An AudioManager of the helper's own, made on the main thread, which Android's audio calls expect. */
    private fun routeManager(): AudioManager = routeManager ?: (
        if (local) context!!.getSystemService(AudioManager::class.java)
        else AudioManager::class.java.getDeclaredConstructor(Context::class.java).apply { isAccessible = true }.newInstance(prepareOnMain())
        ).also { routeManager = it }

    private fun uidOf(pkg: String): Int? = runCatching {
        if (local) return@runCatching context!!.packageManager.getPackageUid(pkg, 0).takeIf { it > 0 }
        val packages = Class.forName("android.app.ActivityThread").getMethod("getPackageManager").invoke(null)
        val method = packages.javaClass.methods.first { it.name == "getPackageUid" && it.parameterTypes.size == 3 }
        val flags: Any = if (method.parameterTypes[1] == Long::class.javaPrimitiveType) 0L else 0
        (method.invoke(packages, pkg, flags, 0) as Int).takeIf { it > 0 }
    }.getOrNull()

    /**
     * The music volume as Android holds it, with the finer step some phones keep, as one line, or null if it couldn't
     * be read. From `dumpsys audio`, which only the shell may run.
     */
    fun volume(): String? = runCatching {
        val process = ProcessBuilder("/system/bin/dumpsys", "audio").redirectErrorStream(true).start()
        val text = process.inputStream.bufferedReader().readText()
        process.waitFor(5, TimeUnit.SECONDS)
        io.github.dragjon.eigentone.data.ShellVolume.parse(text)?.let(io.github.dragjon.eigentone.data.ShellVolume::encode)
    }.getOrNull()

    @Volatile private var a2dp: android.bluetooth.BluetoothProfile? = null

    /**
     * Android's A2DP service, connected once and kept. Its answer comes on the main thread. The private call below
     * only runs in the helper, started as the shell with app_process, where Android doesn't restrict its own APIs.
     */
    @SuppressLint("MissingPermission", "BlockedPrivateApi")
    private fun a2dp(): android.bluetooth.BluetoothProfile? {
        a2dp?.let { return it }
        val ctx = prepareOnMain()
        // An app gets Bluetooth's service handles as it starts, which this process, started as the shell, skips.
        // Android's own step for it, once; it refuses a second time, which is fine.
        if (!local) runCatching {
            Class.forName("android.app.ActivityThread").getDeclaredMethod("initializeMainlineModules")
                .apply { isAccessible = true }.invoke(null)
        }.onFailure { Log.i(TAG, "Mainline modules: ${it.cause?.message ?: it.message}") }
        @Suppress("DEPRECATION")
        val adapter = ctx.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter
            ?: android.bluetooth.BluetoothAdapter.getDefaultAdapter() ?: return null
        val connected = java.util.concurrent.CountDownLatch(1)
        adapter.getProfileProxy(ctx, object : android.bluetooth.BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: android.bluetooth.BluetoothProfile) {
                a2dp = proxy
                connected.countDown()
            }
            override fun onServiceDisconnected(profile: Int) {
                a2dp = null
            }
        }, android.bluetooth.BluetoothProfile.A2DP)
        connected.await(START_TIMEOUT_S, TimeUnit.SECONDS)
        return a2dp
    }

    private fun activeDevice(proxy: Any): android.bluetooth.BluetoothDevice? =
        proxy.javaClass.getMethod("getActiveDevice").invoke(proxy) as android.bluetooth.BluetoothDevice?

    private fun Any.get(name: String): Any? = javaClass.getMethod(name).invoke(this)

    /**
     * The Bluetooth codec playing now and the ones on offer, as one line; "none" with no Bluetooth playing. [full] also
     * reads LDAC's real mode and the breakup count from Bluetooth's own state, which makes the phone copy and compress
     * its whole Bluetooth debug log each time (seen on a Galaxy A54), so it's asked for only now and then.
     */
    @Synchronized
    fun codec(full: Boolean = true): String {
        val proxy = a2dp() ?: return "error Bluetooth isn't available"
        val device = activeDevice(proxy) ?: return "none"
        val status = proxy.javaClass.getMethod("getCodecStatus", android.bluetooth.BluetoothDevice::class.java).invoke(proxy, device)
            ?: return "none"
        val config = status.get("getCodecConfig") ?: return "none"
        val selectable = (status.get("getCodecsSelectableCapabilities") as List<*>).mapNotNull { it?.get("getCodecType") as Int? }
        val type = config.get("getCodecType") as Int
        val dump = if (full) bluetoothDump() else ""
        val (mode, kbps) = if (type == io.github.dragjon.eigentone.data.BtCodec.LDAC) io.github.dragjon.eigentone.data.BtCodec.ldacState(dump) else null to null
        return "ok " + io.github.dragjon.eigentone.data.BtCodec.encode(
            io.github.dragjon.eigentone.data.BtCodec.Status(
                type = config.get("getCodecType") as Int,
                rate = config.get("getSampleRate") as Int,
                bits = config.get("getBitsPerSample") as Int,
                specific1 = config.get("getCodecSpecific1") as Long,
                selectable = selectable,
                ldacMode = mode,
                kbps = kbps,
                dropouts = io.github.dragjon.eigentone.data.BtCodec.dropouts(dump),
            ),
        )
    }

    /**
     * Asks for [type] on the Bluetooth headphones playing now, with [specific1], such as LDAC's quality.
     * [io.github.dragjon.eigentone.data.BtCodec.SYSTEM] hands the choice back to Android.
     */
    @Synchronized
    fun setCodec(type: Int, specific1: Long): String {
        val proxy = a2dp() ?: return "error Bluetooth isn't available"
        val device = activeDevice(proxy) ?: return "error no Bluetooth headphones playing"
        allowOnSamsung(proxy, device, type)
        // Some phones, Samsung's among them, take a new LDAC quality only as LDAC starts, and otherwise keep the
        // old one while reporting the new, so LDAC is restarted by way of another codec for a moment.
        if (type == io.github.dragjon.eigentone.data.BtCodec.LDAC && specific1 != 0L) {
            val (mode, _) = ldacState()
            val running = mode?.let(io.github.dragjon.eigentone.data.BtCodec.LdacQuality::ofMode)
            val playing = runCatching {
                val status = proxy.javaClass.getMethod("getCodecStatus", android.bluetooth.BluetoothDevice::class.java).invoke(proxy, device)
                status?.get("getCodecConfig")?.get("getCodecType") as Int?
            }.getOrNull()
            if (playing == type && running != null && running.code != specific1) {
                preferCodec(proxy, device, io.github.dragjon.eigentone.data.BtCodec.SBC, 0L)
                Thread.sleep(CODEC_RESTART_MS)
            }
        }
        preferCodec(proxy, device, type, specific1)
        return "ok"
    }

    /** LDAC's mode and bitrate as Bluetooth itself runs them, read from its state. */
    private fun ldacState(): Pair<String?, Int?> = io.github.dragjon.eigentone.data.BtCodec.ldacState(bluetoothDump())

    /** Bluetooth's own account of itself, which holds what the codec really runs and how often it broke up. */
    private fun bluetoothDump(): String = if (local) "" else runCatching {
        // Not in Eigentone itself, which doesn't borrow the right to read every service's state, so LDAC's real mode
        // and the breakup count are read only while the helper runs.
        val process = ProcessBuilder("/system/bin/dumpsys", "bluetooth_manager").redirectErrorStream(true).start()
        val text = process.inputStream.bufferedReader().readText()
        process.waitFor(5, TimeUnit.SECONDS)
        text
    }.getOrDefault("")

    private fun preferCodec(proxy: Any, device: android.bluetooth.BluetoothDevice, type: Int, specific1: Long) {
        val configClass = Class.forName("android.bluetooth.BluetoothCodecConfig")
        val builderClass = Class.forName("android.bluetooth.BluetoothCodecConfig\$Builder")
        val builder = builderClass.getConstructor().newInstance()
        builderClass.getMethod("setCodecType", Int::class.javaPrimitiveType).invoke(builder, type)
        // The highest priority, as Android's own developer settings ask, or the default to hand the choice back.
        val highest = configClass.getField("CODEC_PRIORITY_HIGHEST").getInt(null)
        val default = configClass.getField("CODEC_PRIORITY_DEFAULT").getInt(null)
        builderClass.getMethod("setCodecPriority", Int::class.javaPrimitiveType)
            .invoke(builder, if (type == io.github.dragjon.eigentone.data.BtCodec.SYSTEM) default else highest)
        builderClass.getMethod("setCodecSpecific1", Long::class.javaPrimitiveType).invoke(builder, specific1)
        val config = builderClass.getMethod("build").invoke(builder)
        proxy.javaClass.getMethod("setCodecConfigPreference", android.bluetooth.BluetoothDevice::class.java, configClass)
            .invoke(proxy, device, config)
    }

    /**
     * Samsung's own switch for a codec on these headphones, the one in their Bluetooth settings, which Samsung's phones
     * check before allowing it, whatever is asked. Turned on when that codec is chosen and the switch is off, as the
     * choice says it's wanted. Phones without Samsung's switch skip this.
     */
    private fun allowOnSamsung(proxy: Any, device: android.bluetooth.BluetoothDevice, type: Int) {
        val semType = when (type) {
            io.github.dragjon.eigentone.data.BtCodec.LDAC -> runCatching { proxy.javaClass.getField("SEM_CODEC_TYPE_LDAC").getInt(null) }.getOrNull()
            else -> null
        } ?: return
        val deviceClass = android.bluetooth.BluetoothDevice::class.java
        runCatching {
            val supported = proxy.javaClass.getMethod("semIsCodecSupported", deviceClass, Int::class.javaPrimitiveType).invoke(proxy, device, semType) as Boolean
            val enabled = proxy.javaClass.getMethod("semIsCodecEnabled", deviceClass, Int::class.javaPrimitiveType).invoke(proxy, device, semType) as Boolean
            if (supported && !enabled) {
                proxy.javaClass.getMethod("semSetCodecEnabled", deviceClass, Boolean::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                    .invoke(proxy, device, true, semType)
                Log.i(TAG, "Turned on Samsung's switch for codec $type")
                // It reconnects the codec, so the choice is asked for once that's done.
                Thread.sleep(SAMSUNG_SWITCH_MS)
            }
        }.onFailure { Log.i(TAG, "No Samsung codec switch: ${it.cause?.message ?: it.message}") }
    }

    /** Sets Android's own left and right balance, from -1 (left only) to 1 (right only). Returns the exit code. */
    fun setBalance(value: Float): Int = runSettings("put", "system", "master_balance", value.coerceIn(-1f, 1f).toString())

    private fun runSettings(vararg args: String): Int = runCatching {
        val process = ProcessBuilder("/system/bin/settings", *args).redirectErrorStream(true).start()
        process.inputStream.readBytes()
        if (process.waitFor(5, TimeUnit.SECONDS)) process.exitValue() else -1
    }.getOrDefault(-1)

    /**
     * Blends left and right by [amount], from 0, which stops blending and hands the sound back, to 1, where both
     * channels are the same. Returns null when it's running as asked, or what went wrong.
     */
    @Synchronized
    fun setBlend(amount: Float): String? {
        blend = amount.coerceIn(0f, 1f)
        return runStereo()
    }

    /** Widens the sound by [amount], from 0, as recorded, to 1, the widest. Returns null when it's running as asked. */
    @Synchronized
    fun setWidth(amount: Float): String? {
        widen = amount.coerceIn(0f, 1f)
        return runStereo()
    }

    /** Feeds each channel's lows to the other ear by [amount], from 0 to 1. Returns null when it's running as asked. */
    @Synchronized
    fun setCrossfeed(amount: Float): String? {
        cross = amount.coerceIn(0f, 1f)
        return runStereo()
    }

    /**
     * Keeps the stage running for reverb, so every app's media passes through one playback Eigentone can attach its
     * reverb to. Returns that playback's audio session, 0 when it isn't running, or what went wrong.
     */
    @Synchronized
    fun setReverb(on: Boolean): Pair<Int, String?> {
        forReverb = on
        val error = runStereo()
        return stageSession to error
    }

    /**
     * Convolves the stage's sound with the impulse response saved at [path], [mix] of the way from dry to all
     * convolved, or stops, with an empty path or no mix. Returns null when it runs, or what went wrong.
     */
    @Synchronized
    fun setStudio(path: String, mix: Float): String? {
        if (path.isEmpty() || mix <= 0f) {
            synchronized(stageLock) {
                val playing = studio
                if (playing != null && blendThread?.isAlive == true && !quitting) {
                    playing.mix = 0f
                    studioLeaving = true
                } else {
                    playing?.close()
                    studio = null
                    studioKey = null
                    studioLeaving = false
                }
            }
            return runStereo()
        }
        val file = java.io.File(path)
        val key = "$path:${file.lastModified()}:${file.length()}"
        // A Studio that faded out no longer keeps its room's sound up, so it's started afresh.
        if (key != studioKey || studio?.resting == true) {
            val paths = runCatching { io.github.dragjon.eigentone.data.ImpulseResponse.decode(file.readBytes()) }
                .getOrElse { return "couldn't read the impulse response (${it.message ?: it.javaClass.simpleName})" }
            // Made before the lock is taken, as it's hundreds of transforms and the stage takes the lock too.
            val next = io.github.dragjon.eigentone.dsp.StudioStream(paths.paths).also { it.mix = mix.coerceIn(0f, 1f) }
            synchronized(stageLock) {
                val old = studio
                studio = next
                // A playing stage fades the old one out and closes it, as cut off at once it was a click.
                if (blendThread?.isAlive != true) old?.close()
                studioKey = key
                studioLeaving = false
            }
        } else {
            synchronized(stageLock) {
                studio?.mix = mix.coerceIn(0f, 1f)
                studioLeaving = false
            }
        }
        return runStereo()
    }

    @Volatile private var stageTrack: AudioTrack? = null
    @Volatile private var stageRecord: AudioRecord? = null
    @Volatile private var framesWritten = 0L
    @Volatile private var framesRead = 0L

    /** Where the stage's delay is, in milliseconds, for checking it from a computer. */
    fun latency(): String {
        val track = stageTrack ?: return "stage off"
        val record = stageRecord ?: return "stage off"
        val now = System.nanoTime()
        val ms = { frames: Long -> "%.1f".format(java.util.Locale.ROOT, frames * 1000.0 / RATE) }
        val out = android.media.AudioTimestamp()
        val heard = if (track.getTimestamp(out)) {
            val played = out.framePosition + (now - out.nanoTime) * RATE / 1_000_000_000L
            ms(framesWritten - played)
        } else "?"
        val inTs = android.media.AudioTimestamp()
        val backlog = if (record.getTimestamp(inTs, android.media.AudioTimestamp.TIMEBASE_MONOTONIC) == AudioRecord.SUCCESS) {
            val captured = inTs.framePosition + (now - inTs.nanoTime) * RATE / 1_000_000_000L
            ms(captured - framesRead)
        } else "?"
        return "record backlog ${backlog}ms, track queue ${ms(framesWritten - track.playbackHeadPosition.toLong())}ms, " +
            "written to heard ${heard}ms, underruns ${track.underrunCount}, track buffer ${track.bufferSizeInFrames}/${track.bufferCapacityInFrames}, " +
            "studio ${studio?.let { ms(it.delayFrames.toLong()) } ?: "off"}ms"
    }

    /** Frames captured but not yet read, or 0 if Android can't tell. */
    private fun backlogFrames(record: AudioRecord, stamp: android.media.AudioTimestamp): Long {
        if (record.getTimestamp(stamp, android.media.AudioTimestamp.TIMEBASE_MONOTONIC) != AudioRecord.SUCCESS) return 0L
        val captured = stamp.framePosition + (System.nanoTime() - stamp.nanoTime) * RATE / 1_000_000_000L
        return captured - framesRead
    }

    /** Apps whose sound skips the stage, by user id. Video apps, so their picture stays in step with their sound. */
    @Volatile private var skipUids: List<Int> = emptyList()

    /** Whether sound marked as a game's skips the stage, whichever app plays it. */
    @Volatile private var skipGames = false

    /**
     * Sets the apps that skip the stage, as comma-separated user ids, and whether game sound does, starting the stage
     * again if it's running.
     */
    @Synchronized
    fun setSkipped(list: String, games: Boolean): String? {
        val uids = list.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it >= android.os.Process.FIRST_APPLICATION_UID }.distinct().sorted()
        if (uids == skipUids && games == skipGames) return null
        skipUids = uids
        skipGames = games
        if (blendThread?.isAlive != true) return null
        // Android's rule for what the stage takes can't be changed in place, so the stage starts again with the new one.
        stopStage()
        return runStereo()
    }

    /**
     * Stops the stage and waits for it to let go. An interrupt alone isn't always enough: a read or write that's
     * waiting on Android doesn't notice it, and a stage left running kept its rule, so a new stage beside it heard
     * nothing while apps' sound went to the old one, and music went silent (user report). Stopping its capture and
     * playback wakes it, and if it still hasn't gone, its rule is taken away here so no sound is left going to it.
     */
    private fun stopStage() {
        val thread = blendThread ?: return
        stopping = true
        thread.interrupt()
        runCatching { stageTrack?.pause() }
        runCatching { stageRecord?.stop() }
        thread.join(STOP_WAIT_MS)
        if (thread.isAlive) {
            Log.w(TAG, "Stage didn't stop, so its route is taken away")
            stageRelease?.invoke()
            thread.join(STOP_WAIT_MS)
        }
        blendThread = null
        stopping = false
        stopWhenQuiet = false
    }

    /** Takes the running stage's rule away, handing apps' sound back to the outputs. */
    @Volatile private var stageRelease: (() -> Unit)? = null

    /**
     * Runs the stage with nothing to do, playing the plain sound, so effects coming and going never start or stop
     * it. Each start made Android restart the playing app's sound to send it to the stage, a burst of hiccups, and
     * each stop handed the sound back about 200 ms sooner (user reports).
     */
    @Volatile private var hold = false

    @Synchronized
    fun setHold(on: Boolean): String? {
        hold = on
        return runStereo()
    }

    /**
     * How long sound the stage has written waits before Android mixes it, in milliseconds, or null when it isn't
     * running. A change to the stage's effects is heard this much later than one to the EQ, which works after it.
     */
    fun queuedMs(): Double? {
        if (blendThread?.isAlive != true) return null
        // Paused with nothing playing, so nothing is waiting. Its position starts again from nothing then, which read
        // as no stage at all, and every change to the EQ waited a second and a half for one to start.
        if (stagePaused) return 0.0
        val track = stageTrack ?: return null
        val frames = framesWritten - (runCatching { track.playbackHeadPosition }.getOrElse { return null }.toLong() and 0xFFFFFFFFL)
        return (frames * 1000.0 / RATE).takeIf { it in 0.0..MAX_QUEUED_MS }
    }

    /** The stage is paused, with nothing playing. */
    @Volatile private var stagePaused = false

    /** The stage has gone to sleep until an app plays, so nothing will start it for a change to the sound. */
    val asleep: Boolean get() = sleeping

    /** Called when the stage ends by a fault after it had started, such as Android's audio server restarting. */
    @Volatile var onStageLost: (() -> Unit)? = null

    /** Set while the stage is being stopped on purpose, so its end isn't taken as a fault. */
    @Volatile private var stopping = false

    /**
     * Stops the stage at once, with everything it was doing, as it moves to another process. Left to end at the next
     * quiet moment, it ran on beside the new one while music played, each taking the other's sound.
     */
    @Synchronized
    fun stopNow() {
        hold = false
        blend = 0f
        widen = 0f
        cross = 0f
        forReverb = false
        stopStage()
        synchronized(stageLock) {
            studio?.close()
            studio = null
            studioKey = null
            studioLeaving = false
        }
        sleeping = false
        quitting = false
    }

    fun studioMix(): Float = if (blendThread?.isAlive == true) studio?.mix ?: 0f else 0f

    /** Runs the mid and side stage while it's blending or widening, and stops it, handing the sound back, otherwise. */
    private fun runStereo(): String? {
        val idle = blend <= 0f && widen <= 0f && cross <= 0f && !forReverb && (studio == null || studioLeaving)
        val alive = blendThread?.isAlive == true
        if (idle && !hold) {
            // Playing: it goes at the next quiet moment. Already ending on its own, or not running, it goes now.
            if (alive && !quitting) stopWhenQuiet = true else stopStage()
            return null
        }
        synchronized(stageLock) { stopWhenQuiet = false }
        sleeping = false
        // Ended on its own just as it was wanted again: it's let go, and a new one started.
        if (quitting) stopStage()
        quitting = false
        if (blendThread?.isAlive == true) return null
        val ready = java.util.concurrent.CountDownLatch(1)
        var error: String? = null
        blendThread = Thread({
            var started = false
            runCatching { runBlend { started = true; ready.countDown() } }.onFailure {
                Log.w(TAG, "Stereo stage stopped", it)
                error = it.cause?.message ?: it.message ?: it.javaClass.simpleName
                if (started && !stopping) onStageLost?.invoke()
            }
            ready.countDown()
        }, "stereo").apply { start() }
        if (!ready.await(START_TIMEOUT_S, TimeUnit.SECONDS)) return "took too long to start"
        runCatching { watchForSound() }
        return error
    }

    fun widthAmount(): Float = if (blendThread?.isAlive == true) widen else 0f

    fun blendAmount(): Float = if (blendThread?.isAlive == true) blend else 0f

    private fun runBlend(onStarted: () -> Unit) {
        val ctx = prepareOnMain()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setSampleRate(RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        // Media, games and unknown use from every app but this process, whose own playback goes out as usual.
        val ruleBuilderClass = Class.forName("android.media.audiopolicy.AudioMixingRule\$Builder")
        val ruleBuilder = ruleBuilderClass.getConstructor().newInstance()
        val addMixRule = ruleBuilderClass.getMethod("addMixRule", Int::class.javaPrimitiveType, Any::class.java)
        val usages = if (skipGames) intArrayOf(AudioAttributes.USAGE_MEDIA, AudioAttributes.USAGE_UNKNOWN)
        else intArrayOf(AudioAttributes.USAGE_MEDIA, AudioAttributes.USAGE_GAME, AudioAttributes.USAGE_UNKNOWN)
        for (usage in usages) {
            addMixRule.invoke(ruleBuilder, RULE_MATCH_ATTRIBUTE_USAGE, AudioAttributes.Builder().setUsage(usage).build())
        }
        // This process's own uid: the shell in the helper, Eigentone's own where the stage runs in the app.
        ruleBuilderClass.getMethod("excludeMixRule", Int::class.javaPrimitiveType, Any::class.java)
            .invoke(ruleBuilder, RULE_MATCH_UID, android.os.Process.myUid())
        for (uid in skipUids) {
            ruleBuilderClass.getMethod("excludeMixRule", Int::class.javaPrimitiveType, Any::class.java).invoke(ruleBuilder, RULE_MATCH_UID, uid)
        }
        val rule = ruleBuilderClass.getMethod("build").invoke(ruleBuilder)

        val mixBuilderClass = Class.forName("android.media.audiopolicy.AudioMix\$Builder")
        val mixBuilder = mixBuilderClass.getConstructor(rule.javaClass).newInstance(rule)
        mixBuilderClass.getMethod("setFormat", AudioFormat::class.java).invoke(mixBuilder, format)
        mixBuilderClass.getMethod("setRouteFlags", Int::class.javaPrimitiveType).invoke(mixBuilder, ROUTE_FLAG_LOOP_BACK)
        val mix = mixBuilderClass.getMethod("build").invoke(mixBuilder)

        val policyBuilderClass = Class.forName("android.media.audiopolicy.AudioPolicy\$Builder")
        val policyBuilder = policyBuilderClass.getConstructor(Context::class.java).newInstance(ctx)
        policyBuilderClass.getMethod("addMix", mix.javaClass).invoke(policyBuilder, mix)
        val policy = policyBuilderClass.getMethod("build").invoke(policyBuilder)
        val policyClass = policy.javaClass

        val manager = AudioManager::class.java.getDeclaredConstructor(Context::class.java).apply { isAccessible = true }.newInstance(ctx)
        val registered = AudioManager::class.java.getMethod("registerAudioPolicy", policyClass).invoke(manager, policy) as Int
        if (registered != 0) throw IllegalStateException("Android refused the audio route ($registered)")
        val release: () -> Unit = { runCatching { AudioManager::class.java.getMethod("unregisterAudioPolicy", policyClass).invoke(manager, policy) } }
        stageRelease = release

        var record: AudioRecord? = null
        var track: AudioTrack? = null
        var studioSwap: StudioSwap? = null
        try {
            record = policyClass.getMethod("createAudioRecordSink", mix.javaClass).invoke(policy, mix) as AudioRecord
            track = stageTrackOffFastPath(buildStageTrack(format, AudioTrack.PERFORMANCE_MODE_LOW_LATENCY, null), format)
            // Audio's own priority, so the phone's other work doesn't hold up the stage and leave gaps.
            runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO) }
            record.startRecording()
            track.play()
            stageSession = track.audioSessionId
            framesWritten = 0L
            framesRead = 0L
            cushion(track)
            stageTrack = track
            stageRecord = record
            stagePaused = false
            onStarted()
            val buffer = FloatArray(IDLE_READ_FRAMES * 2)
            val stereo = io.github.dragjon.eigentone.dsp.StereoStage(RATE)
            // Paused while there's nothing but silence, so Android and the headphones see nothing playing. Playing
            // silence on kept the Bluetooth stream going, so earbuds took every tap as "pause" and couldn't resume
            // a paused song (user report).
            var quietFrames = 0
            var paused = false
            val stamp = android.media.AudioTimestamp()
            var sinceRouteCheck = 0
            var underruns = 0
            val swap = StudioSwap().also { studioSwap = it }
            val plainDelay = PlainDelay(io.github.dragjon.eigentone.dsp.StudioStream.HEAD)
            var pausedFrames = 0L
            // Faded in from the start, as the stage starts mid-song wherever the sound has got to: without it, the
            // first sound after its cushion was a click.
            var fadeIn = 0
            var blendNow = 0f
            var widenNow = 0f
            var crossNow = 0f
            while (!Thread.currentThread().isInterrupted) {
                val n = record.read(buffer, 0, if (paused) buffer.size else CHUNK_FRAMES * 2, AudioRecord.READ_BLOCKING)
                if (n < 0) throw IllegalStateException("capture stopped ($n)")
                framesRead += n / 2
                // At a quiet moment, what was let go goes, so nothing is cut short or jumps where it's heard.
                if (paused || quietFrames >= QUIET_MOMENT_FRAMES) {
                    if (studioLeaving) synchronized(stageLock) {
                        if (studioLeaving) {
                            studio?.close()
                            studio = null
                            studioKey = null
                            studioLeaving = false
                        }
                    }
                    if (stopWhenQuiet && synchronized(stageLock) { stopWhenQuiet.also { if (it) quitting = true } }) break
                }
                // Nothing played for a while: it ends, and starts again when an app plays.
                pausedFrames = if (paused) pausedFrames + n / 2 else 0L
                if (pausedFrames > SLEEP_AFTER_FRAMES && synchronized(stageLock) { (!stopWhenQuiet).also { if (it) { quitting = true; sleeping = true } } }) break
                // Android puts the track back on the fast path when the output changes, as from earbuds to the
                // speaker, so it's looked at again a couple of times a second and moved off it if so.
                sinceRouteCheck += n / 2
                if (sinceRouteCheck >= RATE / 2) {
                    sinceRouteCheck = 0
                    val now = track!!
                    if (now.performanceMode == AudioTrack.PERFORMANCE_MODE_LOW_LATENCY) {
                        val moved = stageTrackOffFastPath(now, format)
                        if (moved !== now) {
                            track = moved
                            stageTrack = moved
                            framesWritten = 0L
                            underruns = 0
                            if (!paused) {
                                moved.play()
                                cushion(moved)
                            }
                        }
                    }
                }
                // Paused, with nothing coming in, there's nothing to make: the effects aren't run on silence, so
                // with nothing playing the stage costs little more than reading. They ran all day on it, Studio's
                // convolution and all, which drained the battery in the background (user report, vivo V70).
                if (paused) {
                    var coming = false
                    for (j in 0 until n) if (buffer[j] > SILENT || buffer[j] < -SILENT) { coming = true; break }
                    if (!coming) continue
                }
                // Each moves towards where it's set by at most [EFFECT_GLIDE_PER_FRAME] a frame, so turning one on or
                // off, or a preset that changes it, is a short fade rather than a step.
                val glide = EFFECT_GLIDE_PER_FRAME * (n / 2)
                blendNow = towards(blendNow, blend, glide)
                widenNow = towards(widenNow, widen, glide)
                crossNow = towards(crossNow, cross, glide)
                stereo.process(buffer, n, blendNow, widenNow, crossNow)
                // Studio last, on what the rest has made, kept from clipping as a convolved peak can rise.
                // The plain sound is always [StudioStream.HEAD] frames late, as late as Studio makes it, so Studio
                // coming and going never moves it.
                val s = studio
                if (s == null) plainDelay.delay(buffer, n) else {
                    if (!s.primed) s.prime(plainDelay.oldestFirstLeft(), plainDelay.oldestFirstRight())
                    plainDelay.keep(buffer, n)
                }
                swap.playing(s)
                s?.let { s ->
                    swap.process(s, buffer, n)
                    val limit = s.mixed / io.github.dragjon.eigentone.data.RealWidth.LIMIT_FULL_AT
                    if (limit > 0f) for (j in 0 until n) buffer[j] = io.github.dragjon.eigentone.data.RealWidth.softLimit(buffer[j], limit)
                }
                // From the first sound, not the silence before Android hands the stage any.
                if (fadeIn == 0) {
                    var heard = false
                    for (j in 0 until n) if (buffer[j] > SILENT || buffer[j] < -SILENT) { heard = true; break }
                    if (heard) fadeIn = 1
                }
                if (fadeIn in 1 until START_FADE_FRAMES) {
                    var j = 0
                    while (j + 1 < n && fadeIn < START_FADE_FRAMES) {
                        val g = fadeIn.toFloat() / START_FADE_FRAMES
                        buffer[j] *= g
                        buffer[j + 1] *= g
                        fadeIn++
                        j += 2
                    }
                }
                var loud = false
                for (j in 0 until n) if (buffer[j] > SILENT || buffer[j] < -SILENT) { loud = true; break }
                if (loud) {
                    quietFrames = 0
                    if (paused) {
                        framesWritten = track!!.playbackHeadPosition.toLong()
                        track!!.play()
                        // Sound that waited while paused is already its own cushion: only the rest is made up, or
                        // both together queued over 200 ms, which only delayed it.
                        cushion(track!!, (CUSHION_FRAMES - backlogFrames(record, stamp)).toInt())
                        underruns = track!!.underrunCount
                        paused = false
                        stagePaused = false
                    }
                } else if (!paused && backlogFrames(record, stamp) > SKIP_SILENCE_ABOVE_FRAMES &&
                    framesWritten - (track!!.playbackHeadPosition.toLong() and 0xFFFFFFFFL) > CUSHION_FRAMES
                ) {
                    // Silence while sound waits behind it, as after a hiccup that left the stage behind: skipped, so
                    // the stage catches up without anything audible lost. The delay would otherwise stay for good.
                    // Never into the cushion: skipping on emptied the queue in the gap between songs, and the next
                    // one broke up.
                    quietFrames += n / 2
                    continue
                } else {
                    quietFrames += n / 2
                    if (!paused && quietFrames > PAUSE_AFTER_FRAMES) {
                        track!!.pause()
                        stagePaused = true
                        track!!.flush()
                        paused = true
                    }
                }
                if (!paused) {
                    track!!.write(buffer, 0, n, AudioTrack.WRITE_BLOCKING)
                    framesWritten += n / 2
                    val queued = framesWritten - (track!!.playbackHeadPosition.toLong() and 0xFFFFFFFFL)
                    // Ran dry anyway, after a stall longer than the cushion: that break has been heard, so the
                    // cushion is put back at once, or it would play on with nothing queued and break up again.
                    val dry = track!!.underrunCount
                    if (dry != underruns) {
                        underruns = dry
                        cushion(track!!, (CUSHION_FRAMES - queued).toInt())
                    }
                }
            }
        } finally {
            // Only its own: a stage that let go late mustn't clear the one that took over.
            if (stageTrack === track) {
                stageSession = 0
                stageTrack = null
                stageRecord = null
            }
            runCatching { track?.stop() }
            track?.release()
            runCatching { record?.stop() }
            record?.release()
            studioSwap?.end(keep = studio)
            // Hands the sound back to the outputs. Android also does this if the process ends.
            runCatching { AudioManager::class.java.getMethod("unregisterAudioPolicy", policyClass).invoke(manager, policy) }
            if (stageRelease === release) stageRelease = null
        }
    }

    /** The last [frames] of the stage's sound, to delay it by as much while Studio is off, and to start Studio from. */
    private class PlainDelay(val frames: Int) {
        private val l = FloatArray(frames)
        private val r = FloatArray(frames)
        private var at = 0

        /** Delays [n] interleaved samples of [buffer] in place by [frames]. */
        fun delay(buffer: FloatArray, n: Int) {
            var i = 0
            while (i + 1 < n) {
                val dl = l[at]
                val dr = r[at]
                l[at] = buffer[i]
                r[at] = buffer[i + 1]
                buffer[i] = dl
                buffer[i + 1] = dr
                if (++at == frames) at = 0
                i += 2
            }
        }

        /** Keeps the sound without delaying it, while Studio does. */
        fun keep(buffer: FloatArray, n: Int) {
            var i = 0
            while (i + 1 < n) {
                l[at] = buffer[i]
                r[at] = buffer[i + 1]
                if (++at == frames) at = 0
                i += 2
            }
        }

        fun oldestFirstLeft(): FloatArray = FloatArray(frames) { l[(at + it) % frames] }
        fun oldestFirstRight(): FloatArray = FloatArray(frames) { r[(at + it) % frames] }
    }

    /** Fades from one Studio to another, such as between presets with different rooms, and closes the one left behind. */
    private class StudioSwap {
        private var current: io.github.dragjon.eigentone.dsp.StudioStream? = null
        private var leaving: io.github.dragjon.eigentone.dsp.StudioStream? = null
        private var at = 0
        private var copy = FloatArray(0)

        /** Says which plays now. One that has faded out already, or that nothing takes over from, has nothing to fade. */
        fun playing(next: io.github.dragjon.eigentone.dsp.StudioStream?) {
            val before = current
            if (next === before) return
            current = next
            leaving?.close()
            leaving = null
            if (before == null) return
            if (next == null || before.resting) before.close() else {
                leaving = before
                at = 0
            }
        }

        /** Runs [now] on [buffer], with the one leaving mixed in while it fades. Both are equally late, so they line up. */
        fun process(now: io.github.dragjon.eigentone.dsp.StudioStream, buffer: FloatArray, n: Int) {
            val old = leaving
            if (old == null) {
                now.process(buffer, n)
                return
            }
            if (copy.size < n) copy = FloatArray(n)
            System.arraycopy(buffer, 0, copy, 0, n)
            now.process(buffer, n)
            old.process(copy, n)
            var i = 0
            while (i + 1 < n) {
                val g = if (at >= SWAP_FRAMES) 1f else (0.5 - 0.5 * kotlin.math.cos(Math.PI * at++ / SWAP_FRAMES)).toFloat()
                buffer[i] = copy[i] + (buffer[i] - copy[i]) * g
                buffer[i + 1] = copy[i + 1] + (buffer[i + 1] - copy[i + 1]) * g
                i += 2
            }
            if (at >= SWAP_FRAMES) {
                old.close()
                leaving = null
            }
        }

        /** The stage has ended: closes what it was fading, and what it played unless that's [keep], still wanted. */
        fun end(keep: io.github.dragjon.eigentone.dsp.StudioStream?) {
            leaving?.close()
            leaving = null
            current?.let { if (it !== keep) it.close() }
            current = null
        }

        private companion object {
            /** About 85 ms at 48 kHz. */
            const val SWAP_FRAMES = 4096
        }
    }

    private fun towards(now: Float, to: Float, by: Float): Float = if (to > now) minOf(to, now + by) else maxOf(to, now - by)

    private val cushionSilence = FloatArray(CUSHION_FRAMES * 2)

    /** Queues [frames] of silence on [track], the whole cushion unless told less, counted as written. */
    private fun cushion(track: AudioTrack, frames: Int = CUSHION_FRAMES) {
        val size = frames.coerceIn(0, CUSHION_FRAMES) * 2
        val written = track.write(cushionSilence, 0, size, AudioTrack.WRITE_NON_BLOCKING)
        if (written > 0) framesWritten += written / 2
    }

    /** The stage's playback, asking Android for [mode], on [session] if given so effects on it stay attached. */
    private fun buildStageTrack(format: AudioFormat, mode: Int, session: Int?): AudioTrack = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setAudioFormat(format)
        // Room for the cushion and more, so writing it never waits. At the smallest size Android allows, a cushion
        // filled it and held the stage up while the capture overflowed, and with none, about 5 ms was queued and
        // any small delay on the phone broke the sound up (user report, Galaxy A54 over Bluetooth).
        .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT), TRACK_BUFFER_FRAMES * 8))
        .setPerformanceMode(mode)
        .setTransferMode(AudioTrack.MODE_STREAM)
        .apply { if (session != null) setSessionId(session) }
        .build()

    /**
     * The stage's playback, kept off Android's fast path. A fast track is mixed apart from the rest, where effects on
     * the whole output don't reach it, so on the phone speaker the equaliser and everything else Eigentone does, and
     * the analyser, missed the music (user report: no spectrum on the speaker). Low latency is asked for first, as
     * it costs nothing where the fast path isn't given, as over Bluetooth; where it is, the track is made again
     * without it, on the same session. Never latency at the cost of the effects (user decision).
     */
    private fun stageTrackOffFastPath(track: AudioTrack, format: AudioFormat): AudioTrack {
        if (track.performanceMode != AudioTrack.PERFORMANCE_MODE_LOW_LATENCY) return track
        Log.i(TAG, "Stage was given the fast path, where effects don't reach it, so it's made again without")
        val session = track.audioSessionId
        val playing = track.playState == AudioTrack.PLAYSTATE_PLAYING
        runCatching { track.pause() }
        runCatching { track.flush() }
        track.release()
        return buildStageTrack(format, AudioTrack.PERFORMANCE_MODE_NONE, session).also { if (playing) it.play() }
    }

    /**
     * Runs the stage in Eigentone's own process, with its own context, rather than as the shell. Called before
     * anything else there, as [prepare] would otherwise dress the app's process up as the shell.
     */
    fun useContext(app: Context) = synchronized(prepareLock) {
        if (context == null) {
            context = app.applicationContext
            local = true
        }
    }

    /** Whether this runs in Eigentone's own process, where the app's own ways in are used rather than the shell's. */
    @Volatile private var local = false

    /** The app installed as [uid], through the app's own package manager here and the system's in the helper. */
    private fun packageOf(uid: Int): String? = if (local) {
        context?.packageManager?.getPackagesForUid(uid)?.firstOrNull()
    } else {
        val packages = Class.forName("android.app.ActivityThread").getMethod("getPackageManager").invoke(null)
        val forUid = packages.javaClass.getMethod("getPackagesForUid", Int::class.javaPrimitiveType)
        (forUid.invoke(packages, uid) as? Array<*>)?.firstOrNull() as? String
    }

    /** [prepare] has to run on the main thread, as Android's app classes make handlers for the thread they're made on. */
    private fun prepareOnMain(): Context {
        context?.let { return it }
        val main = Looper.getMainLooper() ?: throw IllegalStateException("no main thread")
        if (main.isCurrentThread) return prepare()
        val done = java.util.concurrent.CountDownLatch(1)
        var result: Result<Context>? = null
        android.os.Handler(main).post {
            result = runCatching { prepare() }
            done.countDown()
        }
        if (!done.await(START_TIMEOUT_S, TimeUnit.SECONDS)) throw IllegalStateException("main thread busy")
        return result!!.getOrThrow()
    }

    /**
     * Sets up just enough of what an app has for Android's audio classes to accept this process as the shell.
     * The same as scrcpy, which also runs as the shell. Android doesn't restrict its private APIs for a process started
     * as the shell with app_process, which lint can't tell from an app's own code.
     */
    @SuppressLint("BlockedPrivateApi")
    private fun prepare(): Context = synchronized(prepareLock) {
        context?.let { return it }
        if (Looper.getMainLooper() == null) Looper.prepareMainLooper()
        val atClass = Class.forName("android.app.ActivityThread")
        val existing = atClass.getMethod("currentActivityThread").invoke(null)
        val at = existing ?: atClass.getDeclaredConstructor().apply { isAccessible = true }.newInstance().also { thread ->
            atClass.getDeclaredField("sCurrentActivityThread").apply { isAccessible = true }.set(null, thread)
            atClass.getDeclaredField("mSystemThread").apply { isAccessible = true }.setBoolean(thread, true)
        }
        runCatching {
            val controllerField = atClass.getDeclaredField("mConfigurationController").apply { isAccessible = true }
            if (controllerField.get(at) == null) {
                val controllerClass = Class.forName("android.app.ConfigurationController")
                val controller = controllerClass.declaredConstructors[0].apply { isAccessible = true }.newInstance(at)
                controllerClass.getDeclaredMethod("setConfiguration", Configuration::class.java).apply { isAccessible = true }
                    .invoke(controller, Configuration())
                controllerField.set(at, controller)
            }
        }
        val system = atClass.getDeclaredMethod("getSystemContext").invoke(at) as Context
        val fake = ShellContext(system)
        if (existing == null) {
            val bindClass = Class.forName("android.app.ActivityThread\$AppBindData")
            val bind = bindClass.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
            bindClass.getDeclaredField("appInfo").apply { isAccessible = true }
                .set(bind, ApplicationInfo().apply { packageName = SHELL_PACKAGE; uid = SHELL_UID })
            atClass.getDeclaredField("mBoundApplication").apply { isAccessible = true }.set(at, bind)
            val app = Application()
            ContextWrapper::class.java.getDeclaredMethod("attachBaseContext", Context::class.java).apply { isAccessible = true }.invoke(app, fake)
            atClass.getDeclaredField("mInitialApplication").apply { isAccessible = true }.set(at, app)
        }
        context = fake
        fake
    }

    /** Its own lock, as [setBlend] holds the object's while it waits for this to run on the main thread. */
    private val prepareLock = Any()

    private class ShellContext(base: Context) : ContextWrapper(base) {
        override fun getPackageName() = SHELL_PACKAGE
        override fun getOpPackageName() = SHELL_PACKAGE
        override fun getAttributionSource(): AttributionSource =
            AttributionSource.Builder(SHELL_UID).setPackageName(SHELL_PACKAGE).build()
        override fun getApplicationContext(): Context = this
        override fun getDeviceId(): Int = 0
    }

    private const val RULE_MATCH_ATTRIBUTE_USAGE = 1
    private const val RULE_MATCH_UID = 4
    private const val ROUTE_FLAG_LOOP_BACK = 2
    private const val START_TIMEOUT_S = 8L
    private const val STOP_WAIT_MS = 2_000L
    private const val SAMSUNG_SWITCH_MS = 2_500L
    private const val CODEC_RESTART_MS = 1_500L

    /** AudioPlaybackConfiguration.PLAYER_STATE_STARTED, hidden from apps. */
    private const val PLAYER_STARTED = 2

    init {
        Log.i(TAG, "Shell engine on Android ${Build.VERSION.SDK_INT}")
    }
}
