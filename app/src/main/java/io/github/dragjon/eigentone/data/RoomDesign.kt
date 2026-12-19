package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Convolver
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A room for Studio, made from a few settings rather than recorded: two speakers in front of a listener in a box of a
 * room. The first reflections come from mirroring the speakers in the walls, each heard at each ear from where it
 * arrives, so they place the sound; after them, a tail of noise dies away at the room's reverb time, the highs sooner
 * in a duller room. Pure, so it can be unit tested, and written into its id, so a preset keeps its room even if the
 * room it was saved from is deleted.
 */
data class RoomDesign(
    /** The room's longest side, in metres. The others follow in proportion. */
    val sizeM: Double = 6.0,
    /** How long the sound takes to die away by 60 dB, in seconds. */
    val decayS: Double = 0.6,
    /** From 0, soft surfaces that take the highs, to 1, hard ones that keep them. */
    val brightness: Double = 0.5,
    /** From the listener to the speakers, in metres. */
    val distanceM: Double = 2.0,
    /** The angle between the two speakers, in degrees. */
    val spreadDeg: Double = 60.0,
) {
    fun clamped() = RoomDesign(
        sizeM.coerceIn(MIN_SIZE, MAX_SIZE),
        decayS.coerceIn(MIN_DECAY, MAX_DECAY),
        brightness.coerceIn(0.0, 1.0),
        distanceM.coerceIn(MIN_DISTANCE, MAX_DISTANCE),
        spreadDeg.coerceIn(MIN_SPREAD, MAX_SPREAD),
    )

    /** As a Studio id. */
    fun id(): String = Studio.DESIGN + String.format(Locale.ROOT, "s=%.1f;d=%.2f;b=%.2f;r=%.1f;w=%.0f", sizeM, decayS, brightness, distanceM, spreadDeg)

    /** The four paths, at [ImpulseResponse.RATE], before levelling. */
    fun render(): Array<FloatArray?> {
        val d = clamped()
        val rate = ImpulseResponse.RATE
        // Box: wide as 80% of its length, and tall in proportion, though at least a ceiling's height.
        val depth = d.sizeM
        val width = d.sizeM * 0.8
        val height = (d.sizeM * 0.4).coerceIn(2.4, 30.0).coerceAtMost(d.sizeM)
        val volume = width * depth * height
        val surface = 2 * (width * depth + width * height + depth * height)
        // Sabine's absorption for the reverb time, the same on every wall.
        val absorption = (0.161 * volume / (surface * d.decayS)).coerceIn(0.02, 0.98)
        val reflect = sqrt(1 - absorption)

        // The listener a little behind the middle, facing the front wall (+y), ears 17.5 cm apart.
        val lx = width / 2
        val ly = depth * 0.42
        val lz = min(1.2, height * 0.45)
        val reach = min(d.distanceM, depth - ly - MARGIN)
        val half = d.spreadDeg / 2 * PI / 180
        val sources = listOf(-1.0, 1.0).map { side ->
            Triple(
                (lx + side * reach * sin(half)).coerceIn(MARGIN, width - MARGIN),
                (ly + reach * cos(half)).coerceIn(MARGIN, depth - MARGIN),
                lz,
            )
        }
        val ears = listOf(-1.0, 1.0)

        // Reflections up to the time they're dense enough to become a tail.
        val early = (2 * sqrt(volume) / 1000).coerceIn(0.02, 0.08)
        // With far speakers the direct sound could arrive after that window closed, which left nothing to gather and the
        // tail matched to silence: the Arena was silent. Then the window waits for it. Nearer speakers are as before.
        val direct = sources.maxOf { (sx, sy, sz) -> ears.maxOf { side -> sqrt((sx - lx - side * EAR_M).pow(2) + (sy - ly).pow(2) + (sz - lz).pow(2)) } }
        val wait = if (direct / SPEED >= early) direct / SPEED - early / 2 else 0.0
        val length = min(ImpulseResponse.MAX_S, wait + early + d.decayS * 1.1 + 0.02)
        val frames = (length * rate).toInt()

        // Each path's reflections, kept apart by how dull they arrive, as each is filtered once at the end.
        val buckets = Array(4) { Array(CUTOFFS.size) { FloatArray(frames) } }
        val far = SPEED * (wait + early)
        val wallCut = 18_000.0 * (0.12 + 0.88 * d.brightness)
        sources.forEachIndexed { s, (sx, sy, sz) ->
            ears.forEachIndexed { e, side ->
                val path = s * 2 + e // LL, LR, RL, RR
                val ex = lx + side * EAR_M
                val nx = (far / (2 * width)).toInt() + 1
                val ny = (far / (2 * depth)).toInt() + 1
                val nz = (far / (2 * height)).toInt() + 1
                for (mx in -nx..nx) for (px in 0..1) for (my in -ny..ny) for (py in 0..1) for (mz in -nz..nz) for (pz in 0..1) {
                    val ix = (1 - 2 * px) * sx + 2 * mx * width
                    val iy = (1 - 2 * py) * sy + 2 * my * depth
                    val iz = (1 - 2 * pz) * sz + 2 * mz * height
                    val dx = ix - ex; val dy = iy - ly; val dz = iz - lz
                    val r = sqrt(dx * dx + dy * dy + dz * dz)
                    if (r > far) continue
                    val bounces = abs(2 * mx - px) + abs(2 * my - py) + abs(2 * mz - pz)
                    val amp = reflect.pow(bounces) / max(r, 0.3)
                    // Facing this ear, all of it; from the far side, the head shades the highs.
                    val facing = (0.5 + 0.5 * (dx * side) / r)
                    val cut = if (bounces == 0) 20_000.0 else wallCut * (0.75).pow(bounces - 1)
                    val at = r / SPEED * rate
                    add(buckets[path][bucketOf(cut)], at, (amp * facing).toFloat())
                    add(buckets[path][bucketOf(min(cut, SHADOW_HZ))], at, (amp * (1 - facing) * 0.9).toFloat())
                }
            }
        }
        val paths = Array(4) { p ->
            val y = FloatArray(frames)
            buckets[p].forEachIndexed { b, x -> lowpass(x, CUTOFFS[b]); for (i in 0 until frames) y[i] += x[i] }
            y
        }

        // The tail: noise for each path, the highs dying sooner in a duller room, matched in level to the reflections
        // just before it and faded in under them.
        val random = java.util.Random(DESIGN_SEED)
        val start = ((wait + early * 0.5) * rate).toInt()
        val end = ((wait + early) * rate).toInt()
        val lowDecay = d.decayS
        val highDecay = d.decayS * (0.3 + 0.6 * d.brightness)
        for (p in 0 until 4) {
            val low = FloatArray(frames) { random.nextGaussian().toFloat() }
            val high = low.copyOf()
            lowpass(low, CROSSOVER_HZ)
            for (i in 0 until frames) high[i] -= low[i]
            lowpass(high, min(20_000.0, wallCut))
            val tail = FloatArray(frames)
            for (i in start until frames) {
                val t = (i - start).toDouble() / rate
                tail[i] = (low[i] * 10.0.pow(-3 * t / lowDecay) + high[i] * 10.0.pow(-3 * t / highDecay)).toFloat()
            }
            var early2 = 0.0
            var tail2 = 0.0
            for (i in start until min(end, frames)) {
                early2 += paths[p][i] * paths[p][i]
                tail2 += tail[i] * tail[i]
            }
            val gain = if (tail2 > 0 && early2 > 0) sqrt(early2 / tail2) else 0.0
            for (i in start until frames) {
                val fade = ((i - start).toDouble() / max(1, end - start)).coerceAtMost(1.0)
                paths[p][i] += (tail[i] * gain * fade).toFloat()
            }
            val out = (0.01 * rate).toInt()
            for (i in 0 until min(out, frames)) paths[p][frames - 1 - i] *= i.toFloat() / out
        }
        return arrayOf(paths[Convolver.LL], paths[1], paths[2], paths[Convolver.RR])
    }

    companion object {
        const val MIN_SIZE = 2.0
        const val MAX_SIZE = 80.0
        const val MIN_DECAY = 0.1
        const val MAX_DECAY = 3.0
        const val MIN_DISTANCE = 0.5
        const val MAX_DISTANCE = 30.0
        const val MIN_SPREAD = 20.0
        const val MAX_SPREAD = 120.0
        private const val SPEED = 343.0
        private const val MARGIN = 0.3
        private const val EAR_M = 0.0875
        private const val SHADOW_HZ = 1_800.0
        private const val CROSSOVER_HZ = 1_000.0
        private const val DESIGN_SEED = 20_261_218L

        /** Each bucket's low-pass, from none down to dull. */
        private val CUTOFFS = doubleArrayOf(20_000.0, 12_000.0, 8_000.0, 5_000.0, 3_200.0, 2_000.0, 1_300.0, 800.0, 500.0)

        private fun bucketOf(cutoff: Double): Int {
            var best = 0
            for (i in CUTOFFS.indices) if (CUTOFFS[i] >= cutoff * 0.9) best = i
            return best
        }

        private fun add(x: FloatArray, at: Double, amp: Float) {
            val i = floor(at).toInt()
            val f = (at - i).toFloat()
            if (i >= 0 && i < x.size) x[i] += amp * (1 - f)
            if (i + 1 >= 0 && i + 1 < x.size) x[i + 1] += amp * f
        }

        /** A one-pole low-pass in place; none at 20 kHz. */
        private fun lowpass(x: FloatArray, hz: Double) {
            if (hz >= 20_000.0) return
            val k = (1 - exp(-2 * PI * hz / ImpulseResponse.RATE)).toFloat()
            var s = 0f
            for (i in x.indices) {
                s += k * (x[i] - s)
                x[i] = s
            }
        }

        /** Reads a design from its id, or null. Out-of-range values are brought into range. */
        fun parse(id: String): RoomDesign? {
            if (!id.startsWith(Studio.DESIGN)) return null
            val values = id.removePrefix(Studio.DESIGN).split(';').mapNotNull { part ->
                val (k, v) = part.split('=', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
                v.toDoubleOrNull()?.takeIf { it.isFinite() }?.let { k to it }
            }.toMap()
            if (values.isEmpty()) return null
            val base = RoomDesign()
            return RoomDesign(
                values["s"] ?: base.sizeM,
                values["d"] ?: base.decayS,
                values["b"] ?: base.brightness,
                values["r"] ?: base.distanceM,
                values["w"] ?: base.spreadDeg,
            ).clamped()
        }
    }
}
