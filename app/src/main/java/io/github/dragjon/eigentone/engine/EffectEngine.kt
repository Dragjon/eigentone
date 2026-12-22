package io.github.dragjon.eigentone.engine

import io.github.dragjon.eigentone.data.anyPhoneSurround
import io.github.dragjon.eigentone.data.withoutPhoneSurround
import android.media.AudioFormat
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.EnvironmentalReverb
import android.media.audiofx.Virtualizer
import android.util.Log
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.Compressor
import io.github.dragjon.eigentone.data.Dynamics
import io.github.dragjon.eigentone.data.EngineMode
import io.github.dragjon.eigentone.data.EngineStatus
import io.github.dragjon.eigentone.data.GainRamp
import io.github.dragjon.eigentone.data.PlannedBand
import io.github.dragjon.eigentone.data.Processing
import io.github.dragjon.eigentone.data.ProcessingTarget
import io.github.dragjon.eigentone.data.ReverbRoom
import io.github.dragjon.eigentone.dsp.CurveMapper
import kotlin.math.abs

/**
 * Drives android.media.audiofx.DynamicsProcessing.
 *
 * Global mode attaches to session 0, which is deprecated and varies by device. Per-app mode attaches
 * to the sessions music players announce, and exists as the fallback. They never run together,
 * because stacking them would apply the EQ twice.
 *
 * Not thread safe: all calls must come from the service's single engine dispatcher.
 */
class EffectEngine(private val onStatus: (EngineStatus) -> Unit) {

    private class Chain(val dp: DynamicsProcessing, val session: Int, val label: String, bandCount: Int) {
        var virtualizer: Virtualizer? = null
        /** Surround was just added behind Eigentone's effect, which then has to be put in front of it. */
        var surroundAdded = false
        var lastSurround = Double.NaN
        var lastLimiterThreshold = Double.NaN
        var lastLimiterSettings: io.github.dragjon.eigentone.data.LimiterSettings? = null
        val lastGains = FloatArray(bandCount) { Float.NaN }
        val lastRightGains = FloatArray(bandCount) { Float.NaN }
        var lastInput = Float.NaN
        var lastBalance = Double.NaN
        /** The compressor's bands as last sent, with the tamers and dynamic filters among them. */
        var lastPlan: List<PlannedBand>? = null
        var lastOff: Boolean? = null
        var moving = false
        var movingTo: FloatArray? = null
        var movingToRight: FloatArray? = null
        var movingToInput = Float.NaN
        var moveStepDb = GainRamp.MAX_STEP_DB
        var movingSince = 0L
        var lastLimiter: Boolean? = null

        /** Whether the compressor stage was last sent switched on, for checking the phone still has it so. */
        var lastMbcOn: Boolean? = null
        var lastEnabled: Boolean? = null
        var verified = false
        var verifiedSeparately = false
        /** Why the last update failed. Cleared by the next one that works, so a recovery isn't still shown as a problem. */
        var failure: String? = null

        /** Parts this phone wouldn't take, with what it said. */
        val refused = LinkedHashMap<String, String>()
    }

    private val chains = LinkedHashMap<Int, Chain>()

    /**
     * Reverbs on the sessions apps have announced. These run beside the EQ whichever route it uses, because
     * Android only gives a working reverb on one app's session: on session 0 it gets one that hears nothing.
     */
    private val reverbs = HashMap<Int, EnvironmentalReverb>()
    private val reverbSent = HashMap<Int, Pair<ReverbRoom, Short>>()
    private val reverbRefused = HashSet<Int>()
    private var reverbRoom = ReverbRoom.OFF
    private var reverbLevel: Short = 0
    private val pendingSessions = LinkedHashMap<Int, String>()
    private var mapper: CurveMapper? = null
    private var mbcBands: Int? = null
    private var activeMode: EngineMode? = null
    private var builtLowLatency: Boolean? = null
    private var builtFineEq: Boolean? = null
    private var builtMode: EngineMode? = null
    private var error: String? = null
    private var spatialError: String? = null
    private var latest: AppState? = null

    private var rebuilds = 0
    private var readback: String? = null

    /** Set by the service before [apply]. */
    var attenuationDb = 0.0

    /** Set by the service before [apply]. Whether the time of day is inside the night mode schedule. */
    var scheduledNight = false

    /** Set by the service before [apply]. Takes the sound out of the path during the hearing check. */
    var suspended = false

    /**
     * Set by the service before [apply]. Apps to leave alone, and the one playing now. On every app's sound at once
     * the EQ steps aside while one plays; on an app's own session, only that app's does.
     */
    var leaveAlone: Set<String> = emptySet()
    var leftAlone: String? = null

    private fun leftAlone(chain: Chain): Boolean =
        if (chain.session == 0) leftAlone != null else !comparing && pendingSessions[chain.session] in leaveAlone

    /** The phone refused its surround effect, so stereo width stands in until the service next starts. */
    private var systemSurroundRefused = false

    /** Set by the service before [apply]. Which output is in use, since ear correction belongs to one. */
    var outputKey = ""

    /** Set by the service before [apply]. Android's own balance carries the balance, so this one stays centred. */
    var systemBalance = false

    /** Real stereo width runs through shell access, so the EQ's leaning steps aside. */
    var realWidth = false

    /**
     * The session every app's media plays on through shell access, or 0. While there is one, the reverb goes there
     * alone: on the apps' own sessions too, those that announce would get it twice.
     */
    var captureSession = 0

    /** Set by the service before [apply]. Two sounds are being compared, so changes shouldn't blur together. */
    var comparing = false

    /** Whether the sound is still moving to its target, so [apply] needs calling again shortly. */
    val settling: Boolean get() = chains.values.any { it.moving }

    fun apply(state: AppState) {
        latest = state
        if (builtMode != state.engineMode || builtLowLatency != state.lowLatency || builtFineEq != state.fineEq) rebuild(state)
        chains.values.forEach { push(it, state) }
        chains.values.filter { it.surroundAdded }.forEach {
            it.surroundAdded = false
            putEffectBeforeSurround(it, state)
        }
        reverbRoom = Processing.reverbFor(state, suspended)
        reverbLevel = ReverbRoom.reverbLevel(state.current.tone.reverbAmount)
        syncReverbs()
        publish()
    }

    /**
     * Matches the reverbs to the sessions and the chosen room. A session that refuses one isn't retried
     * until it's announced again, because this runs many times a second during a change.
     */
    private fun syncReverbs() {
        if (reverbRoom == ReverbRoom.OFF) {
            reverbs.keys.toList().forEach(::releaseReverb)
            return
        }
        val targets = if (captureSession != 0) listOf(captureSession) else pendingSessions.filterValues { it !in leaveAlone }.keys.toList()
        reverbs.keys.filter { it !in targets }.forEach(::releaseReverb)
        for (session in targets) {
            if (session in reverbRefused) continue
            try {
                val reverb = reverbs[session] ?: EnvironmentalReverb(Int.MAX_VALUE, session).also {
                    reverbs[session] = it
                    Log.i(TAG, "Reverb on session $session for ${pendingSessions[session] ?: "every app"}: ${it.descriptor.name}")
                }
                val wanted = reverbRoom to reverbLevel
                if (reverbSent[session] != wanted) {
                    reverb.roomLevel = 0
                    reverb.roomHFLevel = reverbRoom.roomHfLevel
                    reverb.decayTime = reverbRoom.decayMs
                    reverb.decayHFRatio = reverbRoom.decayHfRatio
                    reverb.diffusion = reverbRoom.diffusion
                    reverb.density = reverbRoom.density
                    reverb.reverbLevel = reverbLevel
                    reverbSent[session] = wanted
                    Log.i(TAG, "Reverb on session $session: $reverbRoom at level $reverbLevel, reads ${reverb.reverbLevel}")
                }
                if (!reverb.enabled) reverb.enabled = true
            } catch (e: Exception) {
                Log.w(TAG, "Session $session refused the reverb: ${e.message}")
                releaseReverb(session)
                reverbRefused += session
            }
        }
    }

    private fun releaseReverb(session: Int) {
        reverbSent.remove(session)
        reverbs.remove(session)?.let { reverb ->
            runCatching {
                reverb.enabled = false
                reverb.release()
            }
        }
    }

    /** A music player opened a session. Remembered even in global mode, so switching works. */
    fun sessionOpened(session: Int, packageName: String) {
        if (session <= 0) return
        pendingSessions[session] = packageName
        reverbRefused -= session
        if (activeMode == EngineMode.SESSIONS && session !in chains) attach(session, packageName)
        latest?.let { state -> chains[session]?.let { push(it, state) } }
        syncReverbs()
        publish()
    }

    fun sessionClosed(session: Int) {
        pendingSessions.remove(session)
        releaseReverb(session)
        reverbRefused -= session
        if (activeMode == EngineMode.SESSIONS) {
            chains.remove(session)?.let { releaseChain(it) }
            // A failure for a session that has since gone is no longer worth showing.
            error = null
        }
        publish()
    }

    /**
     * Sends every setting again, with [reason] in the log. Some phones, Samsung's among them, reset parts of the effect
     * when sound moves to another output or comes back after a call, such as the compressor, the limiter and the
     * dynamic filters, while the engine still believes they're set, since it only sends what changes. Only a restart
     * brought them back (GitHub issue #5).
     */
    fun resync(reason: String) {
        if (chains.isEmpty()) return
        Log.i(TAG, "Resending every setting: $reason")
        refresh()
    }

    /**
     * Makes the effect afresh, with [reason] in the log. On some phones, a Galaxy Fold8 among them, moving the sound to
     * another output or back from a call resets the effect's processing while it still reads back every setting as
     * sent, so resending changes nothing and only turning Eigentone off and on brought the sound back (GitHub issue
     * #5). Making it afresh does what that did. The sound plays without the effect for the moment it takes, about
     * 40 ms, so it's only done once a change has settled.
     */
    fun recreate(reason: String) {
        val state = latest ?: return
        if (chains.isEmpty()) return
        Log.i(TAG, "Making the effect afresh: $reason")
        builtMode = null
        apply(state)
    }

    /** Another app took or returned control of an effect, so resend everything. */
    fun refresh() {
        chains.values.forEach { chain ->
            chain.lastGains.fill(Float.NaN)
            chain.lastRightGains.fill(Float.NaN)
            chain.lastInput = Float.NaN
            chain.lastBalance = Double.NaN
            chain.lastPlan = null
            chain.moving = false
            chain.lastLimiter = null
            chain.lastMbcOn = null
            chain.lastEnabled = null
            chain.lastLimiterThreshold = Double.NaN
            chain.lastLimiterSettings = null
            chain.lastSurround = Double.NaN
        }
        latest?.let { apply(it) }
    }

    /**
     * Rebuilds the effect if it died, for example when Android's audio server restarted, or retries
     * global attachment if it failed earlier. Without this, the EQ would silently stay off.
     */
    fun watchdog() {
        val state = latest ?: return
        val broken = chains.values.any { chain ->
            runCatching { chain.dp.getPreEqBandByChannelIndex(0, 0) }.isFailure
        }
        // Auto went over to per-app mode though every app at once has worked here before, as when Android's audio server
        // was still starting. It's tried again, further apart each time, or the EQ stayed off for most apps.
        val fellBack = activeMode == EngineMode.SESSIONS && state.engineMode == EngineMode.AUTO && globalWorked
        val shouldBeAttached = (activeMode != EngineMode.SESSIONS && chains.isEmpty()) || (fellBack && ++fallbackChecks >= fallbackWait)
        if (broken || shouldBeAttached) {
            if (fellBack) {
                fallbackChecks = 0
                fallbackWait = (fallbackWait * 2).coerceAtMost(MAX_FALLBACK_WAIT)
            }
            Log.w(TAG, "Watchdog rebuilding effect: broken=$broken unattached=$shouldBeAttached")
            rebuilds++
            builtMode = null
            apply(state)
            return
        }
        // A reset nobody announced, caught by reading back what the phone has kept. If resending doesn't make it
        // read back right, the phone is rounding what it keeps rather than losing it, so it stops trying, rather than
        // resending every check.
        val lost = chains.values.firstOrNull { !it.moving && drifted(it) }
        if (lost == null) {
            driftResends = 0
        } else if (driftResends < MAX_DRIFT_RESENDS) {
            driftResends++
            resync("${lost.label} no longer had what was sent")
        }
    }

    private var driftResends = 0

    /** Every app at once has worked since the app started. */
    private var globalWorked = false
    private var fallbackChecks = 0
    /** How many watchdog checks to wait before trying every app at once again. */
    private var fallbackWait = 1

    /**
     * Whether the phone has lost what was sent, read back from a sample of the settings: the level, a spread of EQ
     * bands, the limiter, the compressor and whether the effect is on. Only what was sent and not since forgotten on
     * purpose is compared, so nothing still on its way counts.
     */
    private fun drifted(chain: Chain): Boolean = runCatching {
        val dp = chain.dp
        val enabled = chain.lastEnabled
        if (enabled != null && dp.enabled != enabled) return@runCatching true
        if (!chain.lastInput.isNaN() && !chain.lastBalance.isNaN()) {
            val left = chain.lastInput + Processing.leftTrimDb(chain.lastBalance).toFloat()
            if (abs(dp.getInputGainByChannelIndex(0) - left) > DRIFT_DB) return@runCatching true
        }
        val bands = chain.lastGains.size
        for (k in 0 until DRIFT_SAMPLES) {
            val i = k * (bands - 1) / (DRIFT_SAMPLES - 1).coerceAtLeast(1)
            val sent = chain.lastGains[i]
            if (!sent.isNaN() && abs(dp.getPreEqBandByChannelIndex(0, i).gain - sent) > DRIFT_DB) return@runCatching true
        }
        val limiter = chain.lastLimiter
        val settings = chain.lastLimiterSettings
        if (limiter != null && settings != null) {
            val kept = dp.getLimiterByChannelIndex(0)
            if (kept.isEnabled != limiter || abs(kept.threshold - settings.thresholdDb.toFloat()) > DRIFT_DB) return@runCatching true
        }
        val mbcOn = chain.lastMbcOn
        mbcOn != null && dp.getMbcByChannelIndex(0).isEnabled != mbcOn
    }.getOrDefault(false)

    fun release() {
        reverbs.keys.toList().forEach(::releaseReverb)
        releaseAll()
        mapper = null
        activeMode = null
        builtMode = null
        builtLowLatency = null
        builtFineEq = null
        onStatus(EngineStatus())
    }

    private fun releaseAll() {
        chains.values.forEach { releaseChain(it) }
        chains.clear()
    }

    private fun releaseChain(chain: Chain) {
        releaseVirtualizer(chain)
        runCatching {
            chain.dp.enabled = false
            chain.dp.release()
        }
    }

    private fun rebuild(state: AppState) {
        releaseAll()
        error = null
        builtMode = state.engineMode
        builtLowLatency = state.lowLatency
        builtFineEq = state.fineEq
        // Each rebuild asks the phone again from the finest count it wants, so changing EQ precision takes effect.
        // Within one build, every session keeps the count the first was given.
        mapper = null
        activeMode = null

        if (state.engineMode != EngineMode.SESSIONS) {
            if (attach(GLOBAL_SESSION, "All apps")) {
                activeMode = EngineMode.GLOBAL
                globalWorked = true
                fallbackWait = 1
                return
            }
            if (state.engineMode == EngineMode.GLOBAL) return
        }
        // Per-app mode. Any error from a failed Auto attempt stays visible in status.
        activeMode = EngineMode.SESSIONS
        pendingSessions.forEach { (session, name) -> attach(session, name) }
    }

    /**
     * The phone's surround, made but switched off, while any preset uses it. Added only once a preset turned it on, it
     * came with Eigentone's own effect being made again to go in front of it, mid-song, and Bypass or a preset without
     * it took it away again: two clicks about a quarter of a second apart each time (user report). Switched on and off
     * in place, it fades by itself. Off, it isn't run, so it costs nothing.
     */
    private fun readySurround(session: Int): Virtualizer? {
        if (systemSurroundRefused || latest?.anyPhoneSurround != true) return null
        return try {
            Virtualizer(Int.MAX_VALUE, session)
        } catch (e: Exception) {
            Log.w(TAG, "Surround couldn't be made ready", e)
            null
        }
    }

    /** Tries the finest band count first, because support varies between devices. */
    private fun attach(session: Int, label: String, surround: Virtualizer? = null): Boolean {
        // Before Eigentone's effect, which Android then puts in front of it, where it has to be.
        val ahead = surround ?: readySurround(session)
        val lowLatency = builtLowLatency == true
        val counts = mapper?.let { listOf(it.bandCount) } ?: if (builtFineEq == true) FINE_BAND_COUNTS else BAND_COUNTS
        // Fewer compressor bands costs the tamers, which is far better than losing the whole EQ.
        val mbcOptions = mbcBands?.let { listOf(it) } ?: listOf(Dynamics.FULL_BANDS, Dynamics.BASIC_BANDS)
        var failure: Exception? = null
        for (count in counts) for (mbc in mbcOptions) {
            try {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    CHANNELS,
                    /* preEqInUse = */ true, count,
                    /* mbcInUse = */ true, mbc,
                    /* postEqInUse = */ false, 0,
                    /* limiterInUse = */ true,
                )
                    .setPreferredFrameDuration(if (lowLatency) FRAME_MS_LOW_LATENCY else FRAME_MS_PRECISE)
                    .build()
                val dp = DynamicsProcessing(Int.MAX_VALUE, session, config)
                dp.setControlStatusListener { _, _ -> refreshRequested?.invoke() }
                if (mapper?.bandCount != count) mapper = CurveMapper(count, lowLatency)
                mbcBands = mbc
                chains[session] = Chain(dp, session, label, count).also { it.virtualizer = ahead }
                Log.i(TAG, "Attached to session $session with $count bands and $mbc compressor bands")
                return true
            } catch (e: Exception) {
                Log.w(TAG, "Session $session refused $count bands and $mbc compressor bands: ${e.message}")
                failure = e
            }
        }
        if (surround == null) runCatching { ahead?.release() }
        error = "Could not attach to $label: ${failure?.message ?: "unknown error"}"
        return false
    }

    /** Set by the service so a control change hops back onto the engine dispatcher. */
    var refreshRequested: (() -> Unit)? = null

    /** Sends only what changed, because every parameter is a separate call into the audio system. */
    private fun push(chain: Chain, state: AppState) {
        val map = mapper ?: return
        val dp = chain.dp
        val surroundAllowed = if (systemSurroundRefused) state.withoutPhoneSurround() else state
        // A comparison, such as Find my sound's A and B, is heard exactly as it is, without the playing app's preset
        // layered over it, which could hide the difference: with Larger, an app preset that already lifts the bass
        // made two amounts of bass sound the same (tester report).
        val allowed = if (comparing) surroundAllowed.copy(appLayerId = null) else surroundAllowed
        val target = Processing.target(
            if (suspended || leftAlone(chain)) allowed.copy(bypass = true, matchBypass = false) else allowed,
            attenuationDb,
            scheduledNight,
            outputKey,
            leanWidth = !realWidth,
        )
        try {
            val gains = map.gains(target.filters)
            val rightGains = if (target.rightFilters === target.filters) gains else map.gains(target.rightFilters)
            // The hearing check needs the EQ gone at once, and a comparison a clean switch. Bypass glides like any
            // other change: switched at once, it was a jump in the sound (user request).
            val off = suspended || state.bypass
            val instant = suspended || comparing
            // Android's stock virtualizer turns everything down a fixed amount once it's on, whatever its strength,
            // so Surround sounded softer (user report). That much is given back while it's on, ahead of it.
            val makeup = if (target.surround > 0.0 && !off && stockVirtualizer) STOCK_SURROUND_MAKEUP_DB else 0.0
            val wantedInput = (target.inputDb + makeup).toFloat()
            // A new target starts a new move, with its own step, kept until it's there.
            if (!gains.contentEquals(chain.movingTo) || !rightGains.contentEquals(chain.movingToRight) || wantedInput != chain.movingToInput) {
                chain.movingTo = gains
                chain.movingToRight = rightGains
                chain.movingToInput = wantedInput
                chain.moveStepDb = GainRamp.stepFor(chain.lastGains, chain.lastRightGains, chain.lastInput, gains, rightGains, wantedInput)
            }
            val step = GainRamp.next(
                chain.lastGains, chain.lastRightGains, chain.lastInput,
                gains, rightGains, wantedInput,
                instant = instant,
                stepDb = chain.moveStepDb,
            )
            val plan = Dynamics.plan(target.dynamics, target.tamers, mbcBands ?: Dynamics.FULL_BANDS)
            val dynamicsStep = Dynamics.next(chain.lastPlan, plan, instant)
            chain.lastOff = off

            // Each band is a separate call, so a boost could be heard before the level comes down for it.
            // Lowering first and raising last keeps every moment during the update free of clipping.
            val started = System.nanoTime()
            val goingDown = chain.lastInput.isNaN() || step.inputDb < chain.lastInput
            // Bypass is the plain sound to compare against, so it has no balance either.
            // An app left alone keeps it, as it makes up for the headphones, whichever app plays.
            // With Android's own balance set by shell access, this one stays centred, so the two don't add up.
            val balance = if (off || systemBalance) 0.0 else state.balanceFor(outputKey)
            if (goingDown) pushInput(chain, step.inputDb, balance)
            pushBands(dp, map, /* channel = */ 0, step.left, chain.lastGains)
            pushBands(dp, map, /* channel = */ 1, step.right, chain.lastRightGains)
            if (!goingDown) pushInput(chain, step.inputDb, balance)
            logMove(chain, step.done && dynamicsStep.done)
            val tookMs = (System.nanoTime() - started) / 1_000_000
            if (comparing && tookMs >= LOG_SWITCH_MS) Log.i(TAG, "Compare switch on ${chain.label} took $tookMs ms")

            if (!chain.verified) {
                chain.verified = true
                verifyBands(chain, map, gains, rightGains)
            }
            // Checked again the first time the channels differ, which a phone could handle differently.
            if (step.done && !chain.verifiedSeparately && !gains.contentEquals(rightGains)) {
                chain.verifiedSeparately = true
                verifyBands(chain, map, gains, rightGains)
            }

            // Turned off only once the sound is where it's going, as until then it still has the boosts the limiter was
            // holding. Bypass otherwise left them loose for the length of the move.
            if (!target.limiter && chain.lastLimiter == true && !step.done) Unit
            else if (target.limiter != chain.lastLimiter || target.limiterSettings != chain.lastLimiterSettings) {
                val limiter = target.limiterSettings
                orWithout(chain, "limiter") {
                    dp.setLimiterAllChannelsTo(
                        DynamicsProcessing.Limiter(
                            true, target.limiter, /* linkGroup = */ 0,
                            limiter.attackMs.toFloat(), limiter.releaseMs.toFloat(), limiter.ratio.toFloat(),
                            limiter.thresholdDb.toFloat(), limiter.postGainDb.toFloat(),
                        ),
                    )
                }
                chain.lastLimiter = target.limiter
                chain.lastLimiterThreshold = target.limiterThresholdDb
                chain.lastLimiterSettings = limiter
            }

            if (dynamicsStep.bands != chain.lastPlan) {
                orWithout(chain, "compressor") { pushDynamics(chain, dynamicsStep.bands, dynamicsStep.done) }
                chain.lastPlan = dynamicsStep.bands
            }

            // Left on through Bypass, where it passes the sound on unchanged. Android switches it with no fade, and it
            // holds sound back by about a block, so turning it off or on mid-song skipped that much, heard as a click
            // (user report). Only the hearing check turns it off, once it has glided to nothing, as it needs it gone.
            val wanted = target.effectEnabled || !suspended || !(step.done && dynamicsStep.done)
            if (chain.lastEnabled != wanted) {
                dp.enabled = wanted
                chain.lastEnabled = wanted
            }
            chain.failure = chain.refused.entries.firstOrNull()?.let { (part, why) -> "This phone refused the $part, so the EQ plays without it: $why" }
        } catch (e: Exception) {
            Log.w(TAG, "Could not update ${chain.label}", e)
            chain.failure = "Lost connection to ${chain.label}: ${e.message}"
            // Otherwise the settle loop would keep retrying a failing call many times a second.
            chain.moving = false
        }
        pushSurround(chain, target)
    }

    /**
     * Sends one part, going on without it if the phone won't have it. A Galaxy A56 on Android 17 refused one with "bad
     * parameter value" (issue #6), and everything after it was skipped too, switching the EQ on included. Anything
     * else that goes wrong is still a lost connection.
     */
    private inline fun orWithout(chain: Chain, part: String, send: () -> Unit) {
        try {
            send()
            chain.refused.remove(part)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "${chain.label} refused the $part", e)
            chain.refused[part] = e.message ?: e.javaClass.simpleName
        }
    }

    private fun pushInput(chain: Chain, input: Float, balance: Double) {
        if (input == chain.lastInput && balance == chain.lastBalance) return
        chain.dp.setInputGainbyChannel(0, input + Processing.leftTrimDb(balance).toFloat())
        chain.dp.setInputGainbyChannel(1, input + Processing.rightTrimDb(balance).toFloat())
        chain.lastInput = input
        chain.lastBalance = balance
    }

    /** Timed in the log, because how long a move takes depends on how fast the phone accepts bands. */
    private fun logMove(chain: Chain, done: Boolean) {
        if (!done && !chain.moving) chain.movingSince = System.nanoTime()
        if (done && chain.moving) {
            Log.i(TAG, "Sound moved on ${chain.label} in ${(System.nanoTime() - chain.movingSince) / 1_000_000} ms")
        }
        chain.moving = !done
    }

    private fun pushBands(dp: DynamicsProcessing, map: CurveMapper, channel: Int, gains: FloatArray, sent: FloatArray) {
        for (i in gains.indices) {
            val last = sent[i]
            if (last.isNaN() || abs(last - gains[i]) >= GAIN_EPSILON) {
                dp.setPreEqBandByChannelIndex(channel, i, DynamicsProcessing.EqBand(true, map.cutoffs[i], gains[i]))
                sent[i] = gains[i]
            }
        }
    }

    /**
     * Whether this phone's virtualizer is Android's stock one, from NXP, whose level drop was measured. Another maker's
     * may differ, so it gets no correction rather than a guess.
     */
    private val stockVirtualizer: Boolean by lazy {
        runCatching {
            val all = android.media.audiofx.AudioEffect.queryEffects().orEmpty()
                .filter { it.type == android.media.audiofx.AudioEffect.EFFECT_TYPE_VIRTUALIZER }
            all.isNotEmpty() && all.all { it.implementor.contains("NXP", ignoreCase = true) }
        }.getOrDefault(false)
    }

    /** Switched on and off in place, never added or removed as presets change (see [readySurround]). */
    private fun pushSurround(chain: Chain, target: ProcessingTarget) {
        if (target.surround == chain.lastSurround) return
        chain.lastSurround = target.surround
        if (target.surround <= 0.0) {
            // Kept once made, even for a sound that isn't saved, so switching back to it never adds it mid-song.
            if (runCatching { chain.virtualizer?.enabled = false }.isFailure) releaseVirtualizer(chain)
            return
        }
        var added = false
        try {
            val virtualizer = chain.virtualizer ?: Virtualizer(Int.MAX_VALUE, chain.session).also {
                chain.virtualizer = it
                spatialError = null
                added = true
            }
            virtualizer.setStrength((target.surround * MAX_EFFECT_STRENGTH).toInt().toShort())
            // Chosen before it's switched on, as changing it while it plays has no fade.
            // Automatic mode can leave it inactive on Bluetooth, so ask for headphone processing. Left to itself, a
            // Galaxy A54's chose mode 0, off, over Bluetooth.
            val stereo = AudioFormat.CHANNEL_OUT_STEREO
            val canBinaural = virtualizer.canVirtualize(stereo, Virtualizer.VIRTUALIZATION_MODE_BINAURAL)
            val forced = virtualizer.forceVirtualizationMode(Virtualizer.VIRTUALIZATION_MODE_BINAURAL)
            virtualizer.enabled = true
            val mode = virtualizer.virtualizationMode
            Log.i(
                TAG,
                "Surround on ${chain.label}: strength=${virtualizer.roundedStrength} canBinaural=$canBinaural " +
                    "forced=$forced mode=$mode enabled=${virtualizer.enabled} control=${virtualizer.hasControl()} stock=$stockVirtualizer",
            )
            // Don't treat mode 0 as failure: on a Galaxy A54 it reads 0 while audibly working.
            if (added) chain.surroundAdded = true
        } catch (e: Exception) {
            Log.w(TAG, "Surround unavailable on ${chain.label}", e)
            spatialError = "This phone refused its virtual surround, so stereo width is being used instead."
            releaseVirtualizer(chain)
            systemSurroundRefused = true
            latest?.let { push(chain, it) }
        }
    }

    /**
     * Puts Eigentone's effect in front of surround, by making it again while surround stays. Both ask Android to go
     * last, and Android puts the newer one in front, so surround added later sat before Eigentone's effect. Android 14
     * gives the volume only to the last effect that handles volume, and on a Mi 11 Ultra the surround in front of it
     * put out silence. Surround last played, and sounded wider (user test). The effect is off only while it's remade.
     */
    private fun putEffectBeforeSurround(old: Chain, state: AppState) {
        val surround = old.virtualizer ?: return
        old.virtualizer = null
        runCatching {
            old.dp.enabled = false
            old.dp.release()
        }
        chains.remove(old.session)
        if (!attach(old.session, old.label, surround)) {
            runCatching { surround.enabled = false; surround.release() }
            return
        }
        val chain = chains.getValue(old.session)
        chain.lastSurround = old.lastSurround
        push(chain, state)
        Log.i(TAG, "Eigentone's effect put in front of surround on ${chain.label}")
    }

    private fun releaseVirtualizer(chain: Chain) {
        chain.virtualizer?.let { v ->
            runCatching {
                v.enabled = false
                v.release()
            }
        }
        chain.virtualizer = null
    }

    /** Reads bands back once, so a device that silently ignores them shows up as a visible error. */
    private fun verifyBands(chain: Chain, map: CurveMapper, left: FloatArray, right: FloatArray) {
        fun wrong(channel: Int, gains: FloatArray) = gains.indices.count { i ->
            val band = chain.dp.getPreEqBandByChannelIndex(channel, i)
            abs(band.cutoffFrequency - map.cutoffs[i]) > 1f || abs(band.gain - gains[i]) > 0.1f
        }
        val total = left.size + right.size
        val rejected = wrong(0, left) + wrong(1, right)
        Log.i(TAG, "Band readback on ${chain.label}: ${total - rejected}/$total match across both channels")
        readback = "${total - rejected}/$total"
        if (rejected > 0) error = "${chain.label} did not accept $rejected of $total EQ bands"
    }

    private fun pushDynamics(chain: Chain, plan: List<PlannedBand>, finished: Boolean) {
        val slots = mbcBands ?: return
        val on = plan.any { it.active }
        val mbc = DynamicsProcessing.Mbc(true, on, slots)
        plan.forEachIndexed { i, planned ->
            val band = planned.band
            mbc.setBand(
                i,
                DynamicsProcessing.MbcBand(
                    planned.active, planned.cutoffHz.toFloat(), band.attackMs.toFloat(), band.releaseMs.toFloat(),
                    band.ratio.toFloat(), band.thresholdDb.toFloat(), band.kneeDb.toFloat(),
                    /* gate */ -90f, /* expander */ 1f, /* pre */ 0f, band.makeupDb.toFloat(),
                ),
            )
        }
        chain.dp.setMbcAllChannelsTo(mbc)
        chain.lastMbcOn = on
        if (on && finished) logDynamics(chain, slots)
    }

    /** Reads back what the phone kept, so a device that changes these values shows up in the log. */
    private fun logDynamics(chain: Chain, slots: Int) {
        val bands = (0 until slots).map { chain.dp.getMbcBandByChannelIndex(1, it) }
        val summary = bands.joinToString { b ->
            "${b.cutoffFrequency.toInt()}Hz on=${b.isEnabled} ${b.threshold}dB ${b.ratio}:1 +${b.postGain}dB"
        }
        Log.i(TAG, "Compressor on ${chain.label}: $summary")
    }

    private fun publish() {
        val control = chains.values.all { runCatching { it.dp.hasControl() }.getOrDefault(false) }
        onStatus(
            EngineStatus(
                running = chains.isNotEmpty() || activeMode == EngineMode.SESSIONS,
                mode = when (activeMode) {
                    EngineMode.GLOBAL -> "Global"
                    EngineMode.SESSIONS -> "Per app"
                    else -> "Unavailable"
                },
                bandCount = mapper?.bandCount ?: 0,
                hasControl = control,
                sessions = if (activeMode == EngineMode.SESSIONS) chains.values.map { it.label } else emptyList(),
                error = chains.values.firstNotNullOfOrNull { it.failure } ?: error,
                spatialError = spatialError,
                rebuilds = rebuilds,
                readback = readback,
                tamersUnavailable = mbcBands == Dynamics.BASIC_BANDS,
                announcedApps = pendingSessions.values.distinct(),
                reverbApps = reverbs.keys.mapNotNull { pendingSessions[it] }.distinct(),
                reverbEveryApp = captureSession != 0 && captureSession in reverbs,
            ),
        )
    }

    companion object {
        /** How far a read-back value may differ from what was sent before it counts as lost. */
        private const val DRIFT_DB = 0.2f

        /** How many EQ bands, spread across the range, are read back each check. */
        private const val DRIFT_SAMPLES = 8

        /** About five minutes, at the watchdog's pace. */
        private const val MAX_FALLBACK_WAIT = 32

        /** Resends in a row before readback differences are taken as the phone's rounding. */
        private const val MAX_DRIFT_RESENDS = 2

        private const val TAG = "EigentoneEngine"
        private const val GLOBAL_SESSION = 0
        private const val CHANNELS = 2
        private const val GAIN_EPSILON = 0.02f
        private const val FRAME_MS_PRECISE = 20f
        private const val FRAME_MS_LOW_LATENCY = 10f
        private const val MAX_EFFECT_STRENGTH = 1000

        /**
         * How much quieter the stock virtualizer makes everything once on, measured on a Galaxy A54 after the
         * virtualizer on the whole output: 1.3 dB for centred sound and 1.0 dB for wide, the same at 25% as at 100%.
         */
        private const val STOCK_SURROUND_MAKEUP_DB = 1.2
        private val BAND_COUNTS = listOf(128, 64, 32, 16)
        /**
         * Fine precision tries 256 first. Each band is a separate call into the audio system, about 0.3 ms on a
         * Galaxy A54, so a full update takes about 160 ms at 256 bands against 80 ms at 128.
         */
        private val FINE_BAND_COUNTS = listOf(256) + BAND_COUNTS
        private const val LOG_SWITCH_MS = 5L
    }
}
