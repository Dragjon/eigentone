package io.github.dragjon.eigentone.adb

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import io.github.dragjon.eigentone.shell.ShellMain
import java.io.BufferedReader
import java.io.BufferedWriter
import java.net.InetAddress
import java.net.Socket
import java.security.SecureRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Eigentone's own shell access, built in rather than through the Shizuku app. Wireless debugging is paired once,
 * then used to start [ShellMain], which runs as the shell until the phone restarts. Eigentone then talks to it on
 * the loopback address with a token only the two of them know.
 *
 * Pairing also lets Eigentone switch wireless debugging on by itself, so after a restart the helper can be started
 * again without the user, on a Wi-Fi network the phone already trusts for wireless debugging.
 */
object ShellHelper {
    /** Counts helpers started, so what was sent to an earlier one, such as routes, is sent again. */
    @Volatile var generation = 0
        private set

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    enum class State {
        /** Never paired, or the pairing was forgotten. */
        NOT_PAIRED,

        /** Paired, and the helper isn't running, as after a restart. */
        STOPPED,

        STARTING,
        RUNNING,
    }

    data class Status(val state: State = State.NOT_PAIRED, val error: String? = null)

    private const val TAG = "EigentoneShell"
    private const val PREFS = "shell"
    private const val KEY_PAIRED = "paired"
    /** Whether Eigentone switched wireless debugging on itself, so it switches it back off. */
    private const val KEY_SWITCHED_ON = "switched_on"
    private const val KEY_PORT = "port"
    private const val KEY_TOKEN = "token"
    private const val MAIN_CLASS = "io.github.dragjon.eigentone.shell.ShellMain"
    private const val ADB_WIFI = "adb_wifi_enabled"
    private const val FIND_PORT_MS = 3_000L
    private const val FIND_PORT_AFTER_SWITCH_MS = 15_000L

    private lateinit var app: Context
    private val mutex = Mutex()
    private var socket: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: BufferedWriter? = null

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        _status.value = Status(if (paired()) State.STOPPED else State.NOT_PAIRED)
    }

    private fun prefs() = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun paired(): Boolean = prefs().getBoolean(KEY_PAIRED, false)

    /** Whether Eigentone may switch wireless debugging on, which the first start grants. */
    private fun canSwitchWirelessDebugging(): Boolean =
        app.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Pairs with the code wireless debugging shows, then starts the helper. Throws with the reason on failure. */
    suspend fun pair(pairingPort: Int, code: String) = withContext(Dispatchers.IO) {
        AdbPairing.pair("127.0.0.1", pairingPort, code)
        prefs().edit().putBoolean(KEY_PAIRED, true).apply()
        _status.value = Status(State.STOPPED)
        start(allowSwitchingOn = false)
    }

    /**
     * Starts the helper over wireless debugging, if it isn't running already. With [allowSwitchingOn], wireless
     * debugging is switched on for the start, as after a restart. Switched back off at once if the start failed, and
     * otherwise, when started [automatically] rather than by the person tapping Start, once the helper has lent
     * Eigentone what it needs, through [switchOffIfOurs]. Returns whether it runs.
     */
    suspend fun start(allowSwitchingOn: Boolean = true, automatically: Boolean = false): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (pingLocked()) return@withContext true
            if (!paired()) {
                _status.value = Status(State.NOT_PAIRED)
                return@withContext false
            }
            _status.value = Status(State.STARTING)
            val switched = allowSwitchingOn && switchWirelessDebuggingOn()
            var started = false
            try {
                // Announced ports come first. Android stops announcing once wireless debugging has been on a while,
                // so after a short wait the phone's own ports are tried instead.
                val port = withTimeoutOrNull(if (switched) FIND_PORT_AFTER_SWITCH_MS else FIND_PORT_MS) {
                    AdbMdns.ports(app, AdbMdns.CONNECT).filterNotNull().first()
                } ?: AdbConnection.findPort()
                if (port == null) {
                    _status.value = Status(State.STOPPED, "wireless debugging is off")
                    return@withContext false
                }
                AdbConnection.open(port).use { adb ->
                    // Lets Eigentone switch wireless debugging on after a restart. Harmless if already granted.
                    adb.exec("pm grant ${app.packageName} android.permission.WRITE_SECURE_SETTINGS")
                    repeat(3) {
                        val helperPort = 20_000 + SecureRandom().nextInt(40_000)
                        val token = newToken()
                        val apk = app.applicationInfo.sourceDir
                        // adb ends what the command started once it returns, unless it has left by then, so this
                        // waits a moment for the helper to move to its own session.
                        adb.exec(
                            "EIGENTONE_TOKEN=$token EIGENTONE_PORT=$helperPort CLASSPATH=$apk " +
                                "setsid app_process /system/bin $MAIN_CLASS </dev/null >/dev/null 2>&1 & sleep 1",
                        )
                        prefs().edit().putInt(KEY_PORT, helperPort).putString(KEY_TOKEN, token).apply()
                        repeat(20) {
                            delay(150)
                            if (pingLocked()) {
                                generation++
                                started = true
                                _status.value = Status(State.RUNNING)
                                return@withContext true
                            }
                        }
                    }
                }
                _status.value = Status(State.STOPPED, "the helper didn't start")
                false
            } catch (e: Exception) {
                Log.w(TAG, "Shell helper not started", e)
                val reason = if (e is AdbConnection.AdbException && e.message?.startsWith("not accepted") == true) {
                    // The phone no longer knows the key, as after "Revoke authorisations".
                    prefs().edit().putBoolean(KEY_PAIRED, false).apply()
                    "pairing was removed on the phone"
                } else {
                    e.message ?: e.javaClass.simpleName
                }
                _status.value = Status(if (paired()) State.STOPPED else State.NOT_PAIRED, reason)
                false
            } finally {
                if (switched && !started) switchWirelessDebuggingOff()
                if (switched && started && automatically) prefs().edit().putBoolean(KEY_SWITCHED_ON, true).apply()
            }
        }
    }

    /** Sends one command and returns the helper's answer, or null if it isn't running. */
    suspend fun send(command: String): String? = mutex.withLock {
        withContext(Dispatchers.IO) { sendLocked(command) }
    }

    /** Whether the helper answers, and the state to match. */
    suspend fun refresh(): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            val running = pingLocked()
            val current = _status.value
            if (current.state != State.STARTING) {
                _status.value = when {
                    running -> Status(State.RUNNING)
                    paired() -> Status(State.STOPPED, current.error)
                    else -> Status(State.NOT_PAIRED)
                }
            }
            running
        }
    }

    /** Gives why the helper stopped, once it's known to have, unless it's being started meanwhile. */
    fun stoppedBecause(reason: String) {
        val current = _status.value
        if (current.state == State.STOPPED) _status.value = current.copy(error = reason)
    }

    /** Stops the helper and forgets the pairing. The phone's list of paired devices still shows it until removed. */
    suspend fun forget() = mutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching { sendLocked("quit") }
            disconnect()
            AdbKey.delete()
            prefs().edit().clear().apply()
            _status.value = Status(State.NOT_PAIRED)
        }
    }

    private fun pingLocked(): Boolean = sendLocked("ping")?.startsWith("ok") == true

    private fun sendLocked(command: String): String? {
        for (attempt in 0..1) {
            val connected = connectLocked() ?: return null
            try {
                connected.second.write(command)
                connected.second.newLine()
                connected.second.flush()
                val answer = connected.first.readLine()
                if (answer != null) return answer
            } catch (e: Exception) {
                Log.d(TAG, "Helper connection lost", e)
            }
            disconnect()
        }
        if (_status.value.state == State.RUNNING) _status.value = Status(State.STOPPED)
        return null
    }

    private fun connectLocked(): Pair<BufferedReader, BufferedWriter>? {
        val r = reader
        val w = writer
        if (socket?.isConnected == true && r != null && w != null) return r to w
        val port = prefs().getInt(KEY_PORT, 0)
        val token = prefs().getString(KEY_TOKEN, null)
        if (port <= 0 || token == null) return null
        return try {
            val s = Socket()
            s.connect(java.net.InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 1_000)
            // Starting blending can take a few seconds.
            s.soTimeout = 10_000
            val newReader = s.getInputStream().bufferedReader()
            val newWriter = s.getOutputStream().bufferedWriter()
            newWriter.write(token)
            newWriter.newLine()
            newWriter.flush()
            val greeting = newReader.readLine()
            if (greeting?.startsWith("ok") != true) {
                s.close()
                return null
            }
            if (greeting.removePrefix("ok ").trim().toIntOrNull() != ShellMain.PROTOCOL) {
                // Started by an earlier Eigentone, so it may lack commands this one sends. It's asked to quit,
                // which counts it as stopped, and starting it again runs this version's.
                Log.i(TAG, "Helper from another version, replacing it: $greeting")
                runCatching {
                    newWriter.write("quit")
                    newWriter.newLine()
                    newWriter.flush()
                    newReader.readLine()
                }
                s.close()
                // It was running, so it's wanted running: this version's starts in its place, as after a restart.
                scope.launch { start(allowSwitchingOn = true, automatically = true) }
                return null
            }
            socket = s
            reader = newReader
            writer = newWriter
            newReader to newWriter
        } catch (e: Exception) {
            null
        }
    }

    private fun disconnect() {
        runCatching { socket?.close() }
        socket = null
        reader = null
        writer = null
    }

    /** Switches wireless debugging on if it's off and Eigentone may. Returns whether this call switched it on. */
    private fun switchWirelessDebuggingOn(): Boolean {
        if (!canSwitchWirelessDebugging()) return false
        val on = Settings.Global.getInt(app.contentResolver, ADB_WIFI, 0) == 1
        if (on) return false
        return runCatching { Settings.Global.putInt(app.contentResolver, ADB_WIFI, 1) }.getOrDefault(false)
    }

    private fun switchWirelessDebuggingOff() {
        runCatching { Settings.Global.putInt(app.contentResolver, ADB_WIFI, 0) }
    }

    /**
     * Switches wireless debugging back off if Eigentone switched it on, which also ends the helper. Left on when the
     * person turned it on themselves (user decision). Kept across Eigentone restarting, so an update in between
     * doesn't leave it on. Returns whether it switched it off.
     */
    fun switchOffIfOurs(): Boolean {
        if (!prefs().getBoolean(KEY_SWITCHED_ON, false)) return false
        prefs().edit().putBoolean(KEY_SWITCHED_ON, false).apply()
        if (Settings.Global.getInt(app.contentResolver, ADB_WIFI, 0) != 1) return false
        Log.i(TAG, "Switching wireless debugging back off, as Eigentone switched it on")
        switchWirelessDebuggingOff()
        return true
    }

    private fun newToken(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
