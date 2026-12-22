package io.github.dragjon.eigentone.shell

import android.os.Looper
import android.util.Log
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import kotlin.system.exitProcess

/**
 * Eigentone's shell helper. Started over wireless debugging with app_process, it runs as the shell until the phone
 * restarts or Eigentone asks it to quit, and does only what [ShellEngine] offers.
 *
 * It listens on this phone's loopback address only, and answers only a client that first sends the token it was
 * started with, which Eigentone passes in its environment, where other apps can't read it. One command a line:
 * ping, mono 0|1, blend 0..1, host <package>, quit.
 */
object ShellMain {
    private const val TAG = "EigentoneShell"

    /**
     * Bumped when the commands change, so Eigentone can tell an older helper from before an update, which outlives it.
     * Left the same as "stopstage" was added, the old helper ignored it, two stages ran, and there was no sound.
     */
    const val PROTOCOL = 48

    @JvmStatic
    fun main(args: Array<String>) {
        val token = System.getenv("EIGENTONE_TOKEN").orEmpty()
        val port = System.getenv("EIGENTONE_PORT")?.toIntOrNull() ?: 0
        if (token.length < 32 || port <= 0) {
            System.err.println("missing token or port")
            exitProcess(2)
        }
        val server = try {
            ServerSocket(port, 4, InetAddress.getByName("127.0.0.1"))
        } catch (e: Exception) {
            System.err.println("port $port unavailable: ${e.message}")
            exitProcess(3)
        }
        // The main thread runs the looper Android's audio classes need, so it's made before anything else.
        if (Looper.getMainLooper() == null) Looper.prepareMainLooper()
        println("ready $port")
        System.out.flush()
        Log.i(TAG, "Shell helper listening")
        Thread({
            while (true) {
                val client = runCatching { server.accept() }.getOrNull() ?: continue
                Thread({ serve(client, token) }, "client").start()
            }
        }, "server").start()
        Looper.loop()
    }

    private fun serve(socket: Socket, token: String) = socket.use {
        socket.soTimeout = 0
        val reader = socket.getInputStream().bufferedReader()
        val writer = socket.getOutputStream().bufferedWriter()
        fun reply(text: String) {
            writer.write(text)
            writer.newLine()
            writer.flush()
        }
        val offered = reader.readLine() ?: return
        if (!MessageDigest.isEqual(offered.toByteArray(), token.toByteArray())) {
            reply("denied")
            return
        }
        reply("ok $PROTOCOL")
        while (true) {
            val line = reader.readLine() ?: return
            val parts = line.trim().split(' ')
            when (parts[0]) {
                "skip" -> {
                    // "skip <uids> <games>": the uids comma-separated, "-" for none, and 1 when game sound skips too.
                    val list = parts.getOrNull(1).orEmpty().takeIf { it != "-" }.orEmpty()
                    val error = ShellEngine.setSkipped(list, parts.getOrNull(2) == "1")
                    reply(if (error == null) "ok" else "error $error")
                }
                "latency" -> reply(ShellEngine.latency())
                "ping" -> reply("ok $PROTOCOL blend=${ShellEngine.blendAmount()}")
                "mono" -> {
                    val code = ShellEngine.setMono(parts.getOrNull(1) == "1")
                    reply(if (code == 0) "ok" else "error settings exited with $code")
                }
                "players" -> reply(runCatching { "ok " + ShellEngine.players() }.getOrElse { "error ${it.message}" })
                "setup" -> {
                    val failed = ShellEngine.setUp()
                    reply(if (failed == null) "ok" else "error $failed")
                }
                "balance" -> {
                    val value = parts.getOrNull(1)?.toFloatOrNull()
                    if (value == null) {
                        reply("error no balance")
                    } else {
                        val code = ShellEngine.setBalance(value)
                        reply(if (code == 0) "ok" else "error settings exited with $code")
                    }
                }
                "reverb" -> {
                    val (session, error) = ShellEngine.setReverb(parts.getOrNull(1) == "1")
                    reply(if (error == null) "ok $session" else "error $error")
                }
                "codec" -> reply(
                    runCatching {
                        if (parts.getOrNull(1) == "set") {
                            ShellEngine.setCodec(parts[2].toInt(), parts.getOrNull(3)?.toLongOrNull() ?: 0L)
                        } else {
                            ShellEngine.codec(full = parts.getOrNull(1) != "quick")
                        }
                    }.getOrElse { "error " + (it.cause?.message ?: it.message ?: it.javaClass.simpleName) },
                )
                "levels" -> reply(
                    runCatching { "ok " + ShellEngine.levels(parts.getOrNull(1) == "stop") }
                        .getOrElse { "error " + (it.cause?.message ?: it.message ?: it.javaClass.simpleName) },
                )
                "appvolume" -> reply(
                    runCatching { "ok " + ShellEngine.setAppVolumes(parts.getOrNull(1).orEmpty()) }
                        .getOrElse { "error " + (it.cause?.message ?: it.message ?: it.javaClass.simpleName) },
                )
                "studio" -> {
                    // "studio <mix> <path>", the path last, as it's the rest of the line.
                    val mix = parts.getOrNull(1)?.toFloatOrNull()
                    if (mix == null) {
                        reply("error no mix")
                    } else {
                        val path = line.trim().split(" ", limit = 3).getOrNull(2).orEmpty()
                        val error = ShellEngine.setStudio(path, mix)
                        reply(if (error == null) "ok" else "error $error")
                    }
                }
                "volume" -> reply(ShellEngine.volume()?.let { "ok $it" } ?: "error unreadable")
                "stopstage" -> {
                    ShellEngine.stopNow()
                    reply("ok")
                }
                "hold" -> {
                    val error = ShellEngine.setHold(parts.getOrNull(1) == "1")
                    reply(if (error == null) "ok" else "error $error")
                }
                "crossfeed" -> {
                    val amount = parts.getOrNull(1)?.toFloatOrNull()
                    if (amount == null) {
                        reply("error no amount")
                    } else {
                        val error = ShellEngine.setCrossfeed(amount)
                        reply(if (error == null) "ok" else "error $error")
                    }
                }
                "width" -> {
                    val amount = parts.getOrNull(1)?.toFloatOrNull()
                    if (amount == null) {
                        reply("error no amount")
                    } else {
                        val error = ShellEngine.setWidth(amount)
                        reply(if (error == null) "ok" else "error $error")
                    }
                }
                "blend" -> {
                    val amount = parts.getOrNull(1)?.toFloatOrNull()
                    if (amount == null) {
                        reply("error no amount")
                    } else {
                        val error = ShellEngine.setBlend(amount)
                        reply(if (error == null) "ok" else "error $error")
                    }
                }
                "host" -> {
                    // "host <package>": attaches StageHost to Eigentone's running process, without restarting it,
                    // so the stage can run there. am waits for it for as long as it lasts, so it isn't waited on here.
                    val pkg = parts.getOrNull(1).orEmpty()
                    if (!pkg.matches(Regex("[A-Za-z0-9_.]+"))) {
                        reply("error no package")
                    } else {
                        val started = runCatching {
                            ProcessBuilder("/system/bin/am", "instrument", "-w", "--no-restart", "$pkg/${StageHost::class.java.name}")
                                .redirectErrorStream(true)
                                .redirectOutput(java.io.File("/dev/null"))
                                .start()
                        }
                        reply(started.fold({ "ok" }, { "error ${it.message}" }))
                    }
                }
                "quit" -> {
                    ShellEngine.setBlend(0f)
                    reply("ok")
                    exitProcess(0)
                }
                else -> reply("error unknown")
            }
        }
    }
}
