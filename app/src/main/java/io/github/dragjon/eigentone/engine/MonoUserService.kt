package io.github.dragjon.eigentone.engine

import android.content.Context
import androidx.annotation.Keep
import io.github.dragjon.eigentone.shell.ShellEngine
import kotlin.system.exitProcess

/**
 * Started by Shizuku in its own process, as the shell, for people who use Shizuku rather than Eigentone's own
 * shell access. It offers only what [ShellEngine] does.
 */
class MonoUserService() : IMonoService.Stub() {
    /** Shizuku 13 and later try this one first. */
    @Keep
    @Suppress("UNUSED_PARAMETER")
    constructor(context: Context) : this()

    override fun destroy() {
        exitProcess(0)
    }

    override fun setMono(on: Boolean): Int = ShellEngine.setMono(on)

    override fun setBlend(amount: Float): String? = ShellEngine.setBlend(amount)

    override fun setWidth(amount: Float): String? = ShellEngine.setWidth(amount)

    override fun setCrossfeed(amount: Float): String? = ShellEngine.setCrossfeed(amount)
    override fun stopStage() = ShellEngine.stopNow()
    override fun setHold(on: Boolean): String? = ShellEngine.setHold(on)

    override fun setStudio(path: String, mix: Float): String? = ShellEngine.setStudio(path, mix)

    override fun setSkipped(uids: String, games: Boolean): String? = ShellEngine.setSkipped(uids, games)

    override fun volume(): String? = ShellEngine.volume()

    override fun codec(): String = ShellEngine.codec()

    override fun setCodec(type: Int, specific1: Long): String = ShellEngine.setCodec(type, specific1)

    override fun setReverb(on: Boolean): String = ShellEngine.setReverb(on).let { (session, error) -> if (error == null) "ok $session" else "error $error" }

    override fun setBalance(balance: Float): Int = ShellEngine.setBalance(balance)

    override fun setUp(): String? = ShellEngine.setUp()

    override fun players(): String = ShellEngine.players()

    override fun setAppVolumes(spec: String): Int = ShellEngine.setAppVolumes(spec)

    override fun levels(stop: Boolean): String = ShellEngine.levels(stop)
}
