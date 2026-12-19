package io.github.dragjon.eigentone.data

import kotlin.math.log10
import kotlin.math.pow

/**
 * Evens out apps' loudness: learns how loud each app plays, from its own level while it plays, and sets each app's
 * volume so they meet at the middle of them. Learned slowly, over minutes of listening, so a quiet passage or a loud
 * scene doesn't move it, and only apps heard long enough are changed.
 */
object LoudnessMatch {
    /** Below this, an app is taken as silent, between tracks or paused, and isn't learned from. */
    const val SILENCE_DB = -50.0

    /** Listening this long settles what's learned; until then each reading counts as much as the ones before. */
    const val SETTLE_S = 600.0

    /** An app is only changed once it's been heard this long. */
    const val MIN_HEARD_S = 120.0

    /** As far as an app is turned down, and up, to meet the others. Up is as far as a boost goes. */
    const val MAX_CUT_DB = 15.0
    val MAX_BOOST_DB = 20 * log10(AppVolumes.MAX)

    /** How fast a change is made, so it's eased in rather than heard as a jump. */
    const val DB_PER_S = 0.1

    /** What's known of an app: its typical level, in dB below full scale, and how long it's been heard. */
    data class Learned(val db: Double, val heardS: Double) {
        fun text(): String = "%.2f:%.0f".format(java.util.Locale.ROOT, db, heardS)

        companion object {
            fun parse(text: String): Learned? {
                val db = text.substringBefore(':').toDoubleOrNull() ?: return null
                val heard = text.substringAfter(':', "").toDoubleOrNull() ?: return null
                if (!db.isFinite() || !heard.isFinite() || heard < 0) return null
                return Learned(db, heard)
            }
        }
    }

    /**
     * Takes in a reading of [levelDb], the app's own level with Eigentone's change for it, [appliedDb], taken back
     * out, heard for [seconds]. Silent readings are skipped.
     */
    fun learn(before: Learned?, levelDb: Double, appliedDb: Double, seconds: Double): Learned? {
        if (!levelDb.isFinite() || levelDb < SILENCE_DB || seconds <= 0) return before
        val own = levelDb - appliedDb
        if (before == null) return Learned(own, seconds)
        val weight = seconds / (before.heardS.coerceAtMost(SETTLE_S) + seconds)
        return Learned(before.db + (own - before.db) * weight, before.heardS + seconds)
    }

    /**
     * The change for each app heard long enough, in dB, so they meet at the middle of them. Apps set by hand in
     * [skip] are left to their setting. Nothing changes until two apps are known, as there's nothing to match.
     */
    fun changesDb(learned: Map<String, Learned>, skip: Set<String>): Map<String, Double> {
        val known = learned.filter { (pkg, l) -> pkg !in skip && l.heardS >= MIN_HEARD_S }
        if (known.size < 2) return emptyMap()
        val levels = known.values.map { it.db }.sorted()
        val middle = if (levels.size % 2 == 1) levels[levels.size / 2] else (levels[levels.size / 2 - 1] + levels[levels.size / 2]) / 2
        return known.mapValues { (_, l) -> (middle - l.db).coerceIn(-MAX_CUT_DB, MAX_BOOST_DB) }
    }

    /** Moves [current] towards [wanted], no further than [DB_PER_S] allows in [seconds]. */
    fun ease(current: Double, wanted: Double, seconds: Double): Double {
        val most = DB_PER_S * seconds
        return current + (wanted - current).coerceIn(-most, most)
    }

    fun gainOf(db: Double): Double = 10.0.pow(db / 20)

    fun parseAll(texts: Map<String, String>): Map<String, Learned> = texts.mapNotNull { (k, v) -> Learned.parse(v)?.let { k to it } }.toMap()
}
