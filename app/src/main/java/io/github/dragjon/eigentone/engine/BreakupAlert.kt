package io.github.dragjon.eigentone.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.BtCodec
import io.github.dragjon.eigentone.data.Repo

/**
 * A quiet notification, once a connection, when the LDAC quality chosen in Eigentone keeps breaking up, as that's
 * heard while listening, rarely with Eigentone open. Its button steps to a steadier quality.
 */
object BreakupAlert {
    private const val CHANNEL_ID = "bluetooth_breakups"
    private const val NOTIFICATION_ID = 45
    const val ACTION_STEP = "io.github.dragjon.eigentone.STEP_CODEC"
    const val EXTRA_OUTPUT = "output"
    const val EXTRA_QUALITY = "quality"

    fun show(context: Context, outputKey: String, breakups: Int, steadier: BtCodec.LdacQuality) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // Low importance, so it makes no sound and doesn't pop up, and has its own switch in Android's settings.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.breakup_channel), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.breakup_channel_description)
            },
        )
        val quality = context.getString(
            when (steadier) {
                BtCodec.LdacQuality.BEST -> R.string.ui_ldac_best
                BtCodec.LdacQuality.BALANCED -> R.string.ui_ldac_balanced
                BtCodec.LdacQuality.CONNECTION -> R.string.ui_ldac_stable
                BtCodec.LdacQuality.ADAPTIVE -> R.string.ui_ldac_adaptive
            },
        )
        val step = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID,
            Intent(context, BreakupReceiver::class.java).setAction(ACTION_STEP)
                .putExtra(EXTRA_OUTPUT, outputKey)
                .putExtra(EXTRA_QUALITY, steadier.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, NOTIFICATION_ID, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val body = context.getString(R.string.breakup_body, quality)
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_eigentone)
            .setContentTitle(context.getString(R.string.ui_codec_breaking_up, breakups))
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, context.getString(R.string.breakup_switch, quality), step).build())
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    fun clear(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }
}

/** The notification's button: keeps the steadier quality for those headphones, which Eigentone then asks for. */
class BreakupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BreakupAlert.ACTION_STEP) return
        val output = intent.getStringExtra(BreakupAlert.EXTRA_OUTPUT) ?: return
        val quality = intent.getStringExtra(BreakupAlert.EXTRA_QUALITY)
            ?.let { name -> BtCodec.LdacQuality.entries.firstOrNull { it.name == name } } ?: return
        Repo.update { it.copy(codecChoices = it.codecChoices + (output to BtCodec.Choice(BtCodec.LDAC, quality).text())) }
        BreakupAlert.clear(context)
    }
}
