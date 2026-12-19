package io.github.dragjon.eigentone.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.os.Build
import android.util.Log
import io.github.dragjon.eigentone.data.BtCodec

/**
 * Writes where the sound goes and in what format into the debug log, as an output change and its settling are
 * handled. Some phones reset the effect when the format changes, for one pair of headphones and not another, so a log
 * from such a phone shows what each output used (GitHub issue #5).
 */
object OutputFormat {
    private const val TAG = "EigentoneOutput"

    fun log(context: Context, reason: String) {
        runCatching {
            val audio = context.getSystemService(AudioManager::class.java)
            val routed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching {
                    audio.getAudioDevicesForAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
                }.getOrNull().orEmpty()
            } else {
                emptyList()
            }
            // While the stage runs, Android routes music to its loopback rather than an output, so the real output is
            // the one Eigentone works out, as for choosing presets.
            val staged = routed.any { it.type == AudioDeviceInfo.TYPE_REMOTE_SUBMIX }
            val real = routed.filter { it.type != AudioDeviceInfo.TYPE_REMOTE_SUBMIX }.ifEmpty {
                val type = OutputDetector.current(context).deviceType
                audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.type == type }.take(1)
            }
            val where = real.joinToString("; ") { describe(it) } + if (staged) " (through Eigentone's stage)" else ""
            val codec = MonoSwitch.codec.value?.let { s ->
                // As last read, which needs shell access, so it can trail a change by a moment.
                " Bluetooth codec last read: ${BtCodec.typeName(s.type)}, ${BtCodec.rateHz(s.rate) ?: "?"} Hz, ${BtCodec.bits(s.bits) ?: "?"}-bit" +
                    (s.ldacMode?.let { ", LDAC $it" } ?: "")
            } ?: ""
            val mode = when (audio.mode) {
                AudioManager.MODE_NORMAL -> "normal"
                AudioManager.MODE_IN_CALL -> "in call"
                AudioManager.MODE_IN_COMMUNICATION -> "in a voice or video call"
                AudioManager.MODE_RINGTONE -> "ringing"
                else -> "mode ${audio.mode}"
            }
            val mixer = audio.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
            Log.i(TAG, "Output on $reason: music goes to $where. Phone $mode, mixer at $mixer Hz.$codec")
        }.onFailure { Log.w(TAG, "Output not readable: ${it.message}") }
    }

    private fun describe(d: AudioDeviceInfo): String {
        val rates = d.sampleRates.takeIf { it.isNotEmpty() }?.joinToString("/") ?: "any"
        val encodings = d.encodings.takeIf { it.isNotEmpty() }?.joinToString("/") { encoding(it) } ?: "any"
        val name = d.productName?.toString().orEmpty().ifBlank { "unnamed" }
        return "${type(d.type)} \"$name\" at $rates Hz, $encodings"
    }

    private fun type(t: Int): String = when (t) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "earpiece"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth (A2DP)"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth call (SCO)"
        AudioDeviceInfo.TYPE_BLE_HEADSET -> "Bluetooth LE Audio headset"
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth LE Audio speaker"
        AudioDeviceInfo.TYPE_BLE_BROADCAST -> "Bluetooth LE Audio broadcast"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "wired headphones"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "wired headset"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB headset"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB device"
        else -> "type $t"
    }

    private fun encoding(e: Int): String = when (e) {
        AudioFormat.ENCODING_PCM_16BIT -> "16-bit"
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24-bit"
        AudioFormat.ENCODING_PCM_32BIT -> "32-bit"
        AudioFormat.ENCODING_PCM_FLOAT -> "float"
        AudioFormat.ENCODING_PCM_8BIT -> "8-bit"
        else -> "encoding $e"
    }
}
