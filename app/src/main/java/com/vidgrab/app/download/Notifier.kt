package com.vidgrab.app.download

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.vidgrab.app.MainActivity
import com.vidgrab.app.R
import com.vidgrab.app.player.PlayerActivity
import com.vidgrab.app.util.formatEta

object Notifier {
    const val CHANNEL_PROGRESS = "download_progress"
    const val CHANNEL_STATUS = "download_status"
    private const val BRAND = 0xFF7C5CFF.toInt()

    fun idFor(id: String): Int = (id.hashCode() and 0x0FFFFFFF) + 1000

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(listOf(
            NotificationChannel(CHANNEL_PROGRESS, "Download progress", NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false); description = "Live progress of active downloads" },
            NotificationChannel(CHANNEL_STATUS, "Download complete", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "When a download finishes or fails" },
        ))
    }

    fun progress(
        ctx: Context, id: String, title: String, pct: Int, indeterminate: Boolean, etaSec: Long,
    ): Notification = NotificationCompat.Builder(ctx, CHANNEL_PROGRESS)
        .setSmallIcon(R.drawable.ic_stat_download)
        .setColor(BRAND)
        .setContentTitle(title)
        .setContentText(if (indeterminate) "Preparing…" else "$pct%  •  ${formatEta(etaSec)} left")
        .setSubText(if (indeterminate) null else "$pct%")
        .setProgress(100, pct, indeterminate)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setContentIntent(openApp(ctx))
        .addAction(R.drawable.ic_pause, "Pause", action(ctx, id, DownloadActionReceiver.ACTION_PAUSE))
        .addAction(R.drawable.ic_close, "Cancel", action(ctx, id, DownloadActionReceiver.ACTION_CANCEL))
        .build()

    fun completed(ctx: Context, id: String, title: String) {
        val tap = PendingIntent.getActivity(
            ctx, idFor(id), PlayerActivity.intent(ctx, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        post(ctx, idFor(id) + 1, NotificationCompat.Builder(ctx, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setColor(BRAND)
            .setContentTitle("Download complete")
            .setContentText(title)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build())
    }

    fun failed(ctx: Context, id: String, title: String, error: String) {
        post(ctx, idFor(id) + 1, NotificationCompat.Builder(ctx, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setColor(BRAND)
            .setContentTitle("Download failed")
            .setContentText(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$title\n$error"))
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .build())
    }

    private fun post(ctx: Context, nid: Int, n: Notification) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(ctx).notify(nid, n)
    }

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_DOWNLOADS)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(ctx: Context, id: String, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, idFor(id) + action.hashCode(),
            Intent(ctx, DownloadActionReceiver::class.java)
                .setAction(action)
                .putExtra(DownloadActionReceiver.EXTRA_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
