package io.github.dragjon.eigentone.shell

import android.app.Instrumentation
import android.app.UiAutomation
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import io.github.dragjon.eigentone.engine.MonoSwitch

/**
 * Lets Eigentone's own process run the stage, so Studio, width, crossfeed and reverb keep working when the shell
 * helper stops. Android stops the helper along with wireless debugging, which it turns off whenever Wi-Fi drops or
 * changes network, and the stage needs the shell's permission to reroute other apps' sound.
 *
 * The helper starts this the way Android's own test tools start theirs, attached to Eigentone's running process
 * without restarting it. It borrows three permissions from the shell, for audio routing and the Bluetooth codec (see [BORROWED]), and
 * nothing else. That
 * lasts until Eigentone's process ends, as after an update or a restart, and then the helper lends it again the
 * next time it runs. Tested on a Galaxy A54 with Android 16: the stage kept recording for 4 minutes off Wi-Fi.
 */
class StageHost : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        runCatching {
            getUiAutomation(UiAutomation.FLAG_DONT_USE_ACCESSIBILITY).adoptShellPermissionIdentity(*BORROWED)
        }.onFailure { Log.w(TAG, "The shell's audio routing wasn't lent", it) }
        Log.i(TAG, "Stage host ready: ${held(targetContext)}")
        MonoSwitch.refresh()
        // Returns without finishing, which would hand the permission back.
    }

    companion object {
        private const val TAG = "EigentoneShell"
        const val PERMISSION = "android.permission.MODIFY_AUDIO_ROUTING"
        private const val BLUETOOTH_PRIVILEGED = "android.permission.BLUETOOTH_PRIVILEGED"

        /**
         * All it borrows. Audio routing runs the stage and sees whose each player is, for app volumes and the level
         * meters. Bluetooth's two read and set the codec. Nothing else, such as reading other apps' data or settings.
         */
        private val BORROWED = arrayOf(PERMISSION, "android.permission.BLUETOOTH_CONNECT", BLUETOOTH_PRIVILEGED)

        /** Whether this process holds the permission, so the stage can run here. */
        fun held(context: Context): Boolean = context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

        /** Whether this process can also read and set the Bluetooth codec. */
        fun heldBluetooth(context: Context): Boolean = context.checkSelfPermission(BLUETOOTH_PRIVILEGED) == PackageManager.PERMISSION_GRANTED
    }
}
