package io.github.dragjon.eigentone.adb

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import io.github.dragjon.eigentone.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Runs while the user pairs in Settings. Wireless debugging's pairing screen closes if the user leaves it, so the
 * code is typed into this notification instead, as Shizuku does. It finds the pairing port itself, pairs, starts
 * the shell helper, and ends.
 */
class PairingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var pairingPort: Int? = null
    private var watch: Job? = null
    private var pairing: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.shell_pair_channel), NotificationManager.IMPORTANCE_HIGH)
                .apply { setSound(null, null) },
        )
        developerWasOff = !developerOn()
        val first = lookingNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, first)
        }
        watch = scope.launch {
            AdbMdns.ports(this@PairingService, AdbMdns.PAIRING).collectLatest { port ->
                pairingPort = port
                if (pairing?.isActive == true) return@collectLatest
                if (port == null) {
                    getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, lookingNotification())
                } else {
                    show(getString(R.string.shell_pair_found_title), getString(R.string.shell_pair_found_body), askForCode = true)
                }
            }
        }
        // Developer options turned on while this waits, so the notification moves on to opening wireless debugging,
        // rather than leaving the person to go back to Eigentone and start again (user decision).
        contentResolver.registerContentObserver(
            android.provider.Settings.Global.getUriFor(android.provider.Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
            false,
            developerWatch,
        )
        // Gives up after a while, so a forgotten attempt doesn't keep a notification up.
        scope.launch {
            delay(TIMEOUT_MS)
            if (pairing?.isActive != true) stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> stopSelf()
            ACTION_CODE -> {
                val code = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_CODE)?.toString()?.filter(Char::isDigit)
                val port = pairingPort
                if (!code.isNullOrEmpty() && port != null && pairing?.isActive != true) pair(port, code)
            }
        }
        return START_NOT_STICKY
    }

    private fun pair(port: Int, code: String) {
        show(getString(R.string.shell_pair_working_title), null, askForCode = false)
        pairing = scope.launch {
            val result = runCatching { ShellHelper.pair(port, code) }
            result.exceptionOrNull()?.let { android.util.Log.w("EigentoneShell", "Pairing failed", it) }
            val started = result.getOrNull() == true
            watch?.cancel()
            when {
                result.isFailure -> {
                    val wrongCode = result.exceptionOrNull() is AdbPairing.PairingException
                    show(
                        getString(R.string.shell_pair_failed_title),
                        getString(if (wrongCode) R.string.shell_pair_wrong_code else R.string.shell_pair_failed_body),
                        askForCode = pairingPort != null,
                    )
                    // Back to waiting for a code, or for a new pairing screen.
                    watch = scope.launch {
                        AdbMdns.ports(this@PairingService, AdbMdns.PAIRING).collectLatest { pairingPort = it }
                    }
                }
                else -> {
                    finish(
                        getString(R.string.shell_pair_done_title),
                        getString(if (started) R.string.shell_pair_done_body else R.string.shell_pair_done_not_started),
                    )
                }
            }
        }
    }

    /** Leaves a plain notification with the outcome and ends the service. */
    private fun finish(title: String, body: String) {
        stopForeground(STOP_FOREGROUND_REMOVE)
        getSystemService(NotificationManager::class.java).notify(
            DONE_ID,
            Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_eigentone)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(Notification.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(openApp())
                .build(),
        )
        stopSelf()
    }

    private val developerWatch = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            if (pairingPort == null && pairing?.isActive != true) {
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, lookingNotification())
            }
        }
    }

    private fun developerOn(): Boolean =
        android.provider.Settings.Global.getInt(contentResolver, android.provider.Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1

    /** Whether Developer options were off when pairing began, so their turning on can be told apart. */
    private var developerWasOff = false

    /**
     * Waiting for the pairing screen. With Developer options off, it says how to turn them on, as Android only shows
     * them after Build number is tapped 7 times and Eigentone can only open About phone (user report). Once on, a tap
     * opens wireless debugging.
     */
    private fun lookingNotification(): Notification {
        return when {
            !developerOn() -> build(
                getString(R.string.shell_pair_dev_off_title),
                getString(R.string.shell_pair_dev_off_body),
                askForCode = false,
                tap = settings(Intent(android.provider.Settings.ACTION_DEVICE_INFO_SETTINGS)),
            )
            developerWasOff -> build(
                getString(R.string.shell_pair_dev_on_title),
                getString(R.string.shell_pair_dev_on_body),
                askForCode = false,
                tap = wirelessDebugging(),
            )
            else -> build(getString(R.string.shell_pair_looking_title), getString(R.string.shell_pair_looking_body), askForCode = false, tap = wirelessDebugging())
        }
    }

    private fun wirelessDebugging(): PendingIntent = settings(
        Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            // Scrolls to and highlights wireless debugging, where the phone's Settings support it.
            .putExtra(":settings:fragment_args_key", "toggle_adb_wireless"),
    )

    private fun settings(intent: Intent): PendingIntent =
        PendingIntent.getActivity(this, 4, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun show(title: String, body: String?, askForCode: Boolean) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, build(title, body, askForCode))
    }

    private fun build(title: String, body: String?, askForCode: Boolean, tap: PendingIntent? = openApp()): Notification {
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_eigentone)
            .setContentTitle(title)
            .setOngoing(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(tap)
        if (body != null) builder.setContentText(body).setStyle(Notification.BigTextStyle().bigText(body))
        if (askForCode) {
            val input = RemoteInput.Builder(KEY_CODE).setLabel(getString(R.string.shell_pair_code_label)).build()
            val reply = PendingIntent.getService(
                this,
                1,
                Intent(this, PairingService::class.java).setAction(ACTION_CODE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            builder.addAction(
                Notification.Action.Builder(null, getString(R.string.shell_pair_enter_code), reply).addRemoteInput(input).build(),
            )
        }
        val cancel = PendingIntent.getService(
            this,
            2,
            Intent(this, PairingService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE,
        )
        builder.addAction(Notification.Action.Builder(null, getString(R.string.shell_pair_cancel), cancel).build())
        return builder.build()
    }

    private fun openApp(): PendingIntent? = packageManager.getLaunchIntentForPackage(packageName)?.let {
        PendingIntent.getActivity(this, 3, it, PendingIntent.FLAG_IMMUTABLE)
    }

    override fun onDestroy() {
        contentResolver.unregisterContentObserver(developerWatch)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "pairing"
        private const val NOTIFICATION_ID = 42
        private const val DONE_ID = 43
        private const val KEY_CODE = "code"
        private const val ACTION_CODE = "io.github.dragjon.eigentone.PAIR_CODE"
        private const val ACTION_CANCEL = "io.github.dragjon.eigentone.PAIR_CANCEL"
        private const val TIMEOUT_MS = 10 * 60 * 1000L

        fun start(context: Context) {
            context.startForegroundService(Intent(context, PairingService::class.java))
        }
    }
}
