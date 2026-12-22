package io.github.dragjon.eigentone.dsp

import java.util.concurrent.Semaphore
import kotlin.math.sqrt
import java.util.concurrent.TimeUnit

/**
 * Studio on the stage's stream: interleaved stereo in any chunk size, convolved and mixed with the dry, the dry
 * delayed to match. The mix glides to a new value over about 100 ms rather than stepping, from dry at the start.
 *
 * Kept as early as the sound allows, as a delay here can't be seen by a video app and puts the sound behind the
 * picture. The response is cut in two. Its first `2 × block` frames, the head, are convolved in small [head]-frame
 * blocks right away, so the whole thing is only [head] frames late. The rest, the tail, is convolved in [block]-frame
 * blocks, cheaper for a long response, and a tail block's sound isn't needed until a whole block after it's
 * gathered, so it's worked out in that time on a thread of its own ([threaded]) or at once (in tests). Head plus tail
 * is exactly the whole response.
 */
class StudioStream(
    paths: Array<FloatArray?>,
    val block: Int = BLOCK,
    private val threaded: Boolean = true,
    val head: Int = HEAD,
    /** Whether it starts from the plain sound and fades the room in. Off in tests, to compare with the exact sum. */
    private val fadeIn: Boolean = true,
) {
    private val split = block * 2
    private val headConv = Convolver(Array(4) { p -> paths[p]?.let { it.copyOf(minOf(it.size, split)) } }, head)
    private val tailConv: Convolver? = paths.takeIf { ps -> ps.any { (it?.size ?: 0) > split } }?.let { ps ->
        Convolver(Array(4) { p -> ps[p]?.takeIf { it.size > split }?.copyOfRange(split, ps[p]!!.size) }, block)
    }

    // The head: what's gathering, and the last block's dry and convolved sound, played while the next gathers.
    private val hInL = FloatArray(head)
    private val hInR = FloatArray(head)
    private val hPlainL = FloatArray(head)
    private val hPlainR = FloatArray(head)
    private val hDryL = FloatArray(head)
    private val hDryR = FloatArray(head)
    private val hWetL = FloatArray(head)
    private val hWetR = FloatArray(head)
    private var hAt = 0
    /** How far the room's feed has come up, in frames. */
    private var fed = if (fadeIn) 0 else FEED_FRAMES

    // The tail: what's gathering, the block being convolved and its result, and the results due next and now.
    private val tInL = FloatArray(block)
    private val tInR = FloatArray(block)
    private var tInAt = 0
    private val jobL = FloatArray(block)
    private val jobR = FloatArray(block)
    private val outL = FloatArray(block)
    private val outR = FloatArray(block)
    private val nextL = FloatArray(block)
    private val nextR = FloatArray(block)
    private val nowL = FloatArray(block)
    private val nowR = FloatArray(block)
    // Where the sound being played sits in its tail block. It's [head] frames behind what's gathering.
    private var tOutAt = block - head
    private var hasJob = false

    private val start = Semaphore(0)
    private val done = Semaphore(1)
    @Volatile private var running = true
    // Started with the first sound rather than when it's made: one replaced before it ever played, as when browsing
    // rooms with the music paused, was never closed, and its thread ran on until the app ended.
    private val worker: Thread? = if (!threaded || tailConv == null) null else Thread({
        runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO) }
        // Ends when closed. Nothing may escape: in the helper, an uncaught exception on any thread ends the process.
        while (running) {
            val got = try { start.tryAcquire(200, TimeUnit.MILLISECONDS) } catch (_: InterruptedException) { false }
            if (!got || !running) continue
            tailConv.process(jobL, jobR, outL, outR)
            done.release()
        }
    }, "studio").apply { isDaemon = true }
    private var workerStarted = false

    /** How much is convolved, from 0, dry, to 1, all convolved. */
    @Volatile var mix = 1f
    private var mixNow = -1f

    /**
     * The room against the plain sound, as heard. A straight blend of the two lost up to 3.5 dB between the ends, as
     * the room's sound mostly doesn't line up with the plain sound (measured on every room), so the blend is lifted
     * by what it loses, leaving both ends as they are.
     */
    private val room = io.github.dragjon.eigentone.data.ImpulseResponse.loudness(paths)
    private var liftFor = -1f
    private var lift = 1f

    /** The blend's lift at [m], so its loudness runs evenly from the plain sound's to the room's. */
    private fun liftAt(m: Float): Float {
        val d = 1.0 - m
        val wanted = d + m * room.wet
        val got = d * d + m * m * room.wet + 2 * d * m * room.cross
        return if (got <= 1e-9) 1f else sqrt(wanted / got).coerceIn(MIN_LIFT, MAX_LIFT).toFloat()
    }

    /**
     * Starts it from [left] and [right], the [head] frames just before the next to come, oldest first, as the stage
     * has been delaying them by as much. Started from silence, the plain sound jumped back by [head] frames as Studio
     * came on, heard as a soft pop (user report).
     */
    fun prime(left: FloatArray, right: FloatArray) {
        System.arraycopy(left, 0, hDryL, 0, head)
        System.arraycopy(right, 0, hDryR, 0, head)
        hAt = 0
        primed = true
    }

    /** Whether [prime] has been called. */
    var primed = false
        private set

    /** Whether it has faded out and only delays the plain sound. A Studio wanted again needs a new one. */
    @Volatile var resting = false
        private set

    /** Frames from input to output. */
    val delayFrames: Int get() = head

    init {
        require(block % head == 0 && block >= head)
    }

    /** How far the room is in now, from 0 to 1. */
    val mixed: Float get() = mixNow.coerceAtLeast(0f)

    /** Processes [n] interleaved samples of [buffer] in place. */
    fun process(buffer: FloatArray, n: Int) {
        // From the plain sound, so turning Studio on or changing the room fades the room in rather than starting it at once.
        if (mixNow < 0f) mixNow = if (fadeIn) 0f else mix
        val target = mix
        // Faded all the way out: only the plain sound, still delayed as before so nothing jumps, without the
        // convolution, which is most of the work. Once resting it stays so, as its rooms' sound is no longer kept up.
        if (resting || (target == 0f && mixNow < REST_BELOW)) {
            resting = true
            mixNow = 0f
            var i = 0
            while (i + 1 < n) {
                val l = buffer[i]
                val r = buffer[i + 1]
                buffer[i] = hDryL[hAt]
                buffer[i + 1] = hDryR[hAt]
                hPlainL[hAt] = l
                hPlainR[hAt] = r
                if (++hAt == head) {
                    hAt = 0
                    System.arraycopy(hPlainL, 0, hDryL, 0, head)
                    System.arraycopy(hPlainR, 0, hDryR, 0, head)
                }
                i += 2
            }
            return
        }
        var i = 0
        while (i + 1 < n) {
            mixNow += (target - mixNow) * GLIDE
            if (mixNow != liftFor) {
                liftFor = mixNow
                lift = liftAt(mixNow)
            }
            val l = buffer[i]
            val r = buffer[i + 1]
            val dl = hDryL[hAt]
            val dr = hDryR[hAt]
            buffer[i] = (dl + (hWetL[hAt] + nowL[tOutAt] - dl) * mixNow) * lift
            buffer[i + 1] = (dr + (hWetR[hAt] + nowR[tOutAt] - dr) * mixNow) * lift
            // The room is fed from nothing up to the full sound. Its mix alone fading in wasn't enough: fed at full from
            // its first sample, mid-song, the room answered that sudden start with a click (user report, measured).
            val feed = if (fed < FEED_FRAMES) FEED[fed++] else 1f
            hInL[hAt] = l * feed
            hInR[hAt] = r * feed
            tInL[tInAt] = l * feed
            tInR[tInAt] = r * feed
            hPlainL[hAt] = l
            hPlainR[hAt] = r
            if (++hAt == head) {
                hAt = 0
                headConv.process(hInL, hInR, hWetL, hWetR)
                System.arraycopy(hPlainL, 0, hDryL, 0, head)
                System.arraycopy(hPlainR, 0, hDryR, 0, head)
            }
            if (++tOutAt == block) {
                tOutAt = 0
                System.arraycopy(nextL, 0, nowL, 0, block)
                System.arraycopy(nextR, 0, nowR, 0, block)
            }
            if (++tInAt == block) {
                tInAt = 0
                nextTail()
            }
            i += 2
        }
    }

    /**
     * A tail block is gathered. The last one's result is collected for the block about to play after this one: a
     * tail block's sound starts two blocks after it began, as the tail starts two blocks into the response.
     */
    private fun nextTail() {
        val conv = tailConv ?: return
        if (worker == null) {
            if (hasJob) {
                System.arraycopy(outL, 0, nextL, 0, block)
                System.arraycopy(outR, 0, nextR, 0, block)
            }
            conv.process(tInL, tInR, outL, outR)
            hasJob = true
            return
        }
        if (!workerStarted) {
            workerStarted = true
            worker.start()
        }
        // Handed over a block's time ago. Waiting is rare, and only as long as the work takes.
        done.acquireUninterruptibly()
        if (hasJob) {
            System.arraycopy(outL, 0, nextL, 0, block)
            System.arraycopy(outR, 0, nextR, 0, block)
        }
        System.arraycopy(tInL, 0, jobL, 0, block)
        System.arraycopy(tInR, 0, jobR, 0, block)
        hasJob = true
        start.release()
    }

    /** Stops the thread, within 200 ms. */
    fun close() {
        running = false
    }

    companion object {
        /** The tail's block, about 11 ms at 48 kHz: cheap for a long response, and worked out ahead of need. */
        const val BLOCK = 512
        /** The head's block, and so the whole delay: about 1.3 ms at 48 kHz. */
        const val HEAD = 64
        private const val GLIDE = 0.0002f
        /** How long the room's feed takes to come up, about 43 ms at 48 kHz, along half a cosine so it has no corners. */
        private const val FEED_FRAMES = 2048
        private val FEED = FloatArray(FEED_FRAMES) { (0.5 - 0.5 * kotlin.math.cos(Math.PI * (it + 0.5) / FEED_FRAMES)).toFloat() }
        /** Below this much of the room, it's faded out. */
        private const val REST_BELOW = 1e-4f
        private const val MIN_LIFT = 0.5
        private const val MAX_LIFT = 2.0
    }
}
