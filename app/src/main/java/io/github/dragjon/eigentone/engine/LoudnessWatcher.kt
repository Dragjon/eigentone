package io.github.dragjon.eigentone.engine

import android.content.Context
import android.media.AudioManager
import io.github.dragjon.eigentone.data.LoudnessMatch
import io.github.dragjon.eigentone.data.Repo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.round

/**
 * Evens out apps' loudness while it's on: reads each playing app's own level through shell access every
 * [READ_MS], learns each app's typical level, and eases each app's volume towards the middle of them. Only reads
 * while sound plays, so it costs nothing while the phone is quiet.
 */
object LoudnessWatcher {
    private const val READ_MS = 2_000L
    private const val SAVE_MS = 60_000L

    /** The change given to each app now, in dB, eased towards what's wanted. Empty while it's off. */
    private val _changes = MutableStateFlow<Map<String, Double>>(emptyMap())
    val changes: StateFlow<Map<String, Double>> = _changes.asStateFlow()

    private var learned: MutableMap<String, LoudnessMatch.Learned> = mutableMapOf()
        set(value) {
            field = value
            _learnedShown.value = value.toMap()
        }

    /**
     * What's been learned of each app, for the screen, so an app shows as it starts being learned rather than only
     * once its volume changes (user report: an app forgotten and played again didn't come back to the list).
     */
    private val _learnedShown = MutableStateFlow<Map<String, LoudnessMatch.Learned>>(emptyMap())
    val learnedShown: StateFlow<Map<String, LoudnessMatch.Learned>> = _learnedShown.asStateFlow()

    private fun shown() {
        _learnedShown.value = learned.toMap()
    }
    private var metering = false

    /**
     * Starts watching. [ready] says whether shell access runs, [levels] reads the apps' levels as the helper's line,
     * and [stop] lets the helper's meters go.
     */
    fun start(context: Context, scope: CoroutineScope, ready: () -> Boolean, levels: suspend () -> String?, stop: suspend () -> Unit) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        learned = LoudnessMatch.parseAll(Repo.state.value.appLoudness).toMutableMap()
        scope.launch {
            var last = android.os.SystemClock.elapsedRealtime()
            var saved = last
            while (true) {
                delay(READ_MS)
                val now = android.os.SystemClock.elapsedRealtime()
                val seconds = ((now - last) / 1000.0).coerceAtMost(READ_MS * 2.5 / 1000)
                last = now
                val state = Repo.state.value
                if (!state.enabled || !state.evenOutApps || !ready()) {
                    if (metering) runCatching { stop() }
                    metering = false
                    if (_changes.value.isNotEmpty()) _changes.value = emptyMap()
                    continue
                }
                if (!audio.isMusicActive) continue
                val line = levels() ?: continue
                metering = true
                val own = context.packageName
                // Apps set by hand keep their setting, and apps left out play as they are.
                val byHand = state.appVolumes.keys + state.evenOutLeftOut + state.leaveAlone
                synchronized(this@LoudnessWatcher) {
                for (pair in line.split(',')) {
                    val pkg = pair.substringBefore('=', "").trim()
                    val db = pair.substringAfter('=', "").toDoubleOrNull() ?: continue
                    if (pkg.isEmpty() || pkg == own || pkg in byHand) continue
                    LoudnessMatch.learn(learned[pkg], db, _changes.value[pkg] ?: 0.0, seconds)?.let { learned[pkg] = it }
                }
                shown()
                val wanted = LoudnessMatch.changesDb(learned, byHand)
                _changes.value = (wanted.keys + _changes.value.keys).associateWith { pkg ->
                    // In tenths of a dB, so it's sent on only as it moves.
                    round(LoudnessMatch.ease(_changes.value[pkg] ?: 0.0, wanted[pkg] ?: 0.0, seconds) * 10) / 10
                }.filterValues { abs(it) >= 0.1 }
                if (now - saved >= SAVE_MS) {
                    saved = now
                    val texts = learned.mapValues { it.value.text() }
                    Repo.update { it.copy(appLoudness = texts) }
                }
                }
            }
        }
    }

    /**
     * Forgets what's been learned of [pkg], so it's learned afresh, or, with [leaveOut], also leaves it out of evening
     * out. Returns what was known, for Undo.
     */
    @Synchronized
    fun forget(pkg: String, leaveOut: Boolean): LoudnessMatch.Learned? {
        val before = learned.remove(pkg)
        shown()
        _changes.value = _changes.value - pkg
        val texts = learned.mapValues { it.value.text() }
        Repo.update { s -> s.copy(appLoudness = texts, evenOutLeftOut = if (leaveOut) s.evenOutLeftOut + pkg else s.evenOutLeftOut) }
        return before
    }

    /** Puts back what [forget] cleared for [pkg], and brings it back into evening out. */
    @Synchronized
    fun restore(pkg: String, known: LoudnessMatch.Learned?) {
        if (known != null) learned[pkg] = known
        shown()
        val texts = learned.mapValues { it.value.text() }
        Repo.update { s -> s.copy(appLoudness = texts, evenOutLeftOut = s.evenOutLeftOut - pkg) }
    }

}
