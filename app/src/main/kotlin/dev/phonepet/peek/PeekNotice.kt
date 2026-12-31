package dev.phonepet.peek

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dev.phonepet.MainActivity
import dev.phonepet.R

private const val CHANNEL = "peek"

/** The quiet notification that Android wants while [PeekService] is running. */
internal fun peekNotice(context: Context): Notification {
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(
        NotificationChannel(
            CHANNEL, context.getString(R.string.peek_channel), NotificationManager.IMPORTANCE_MIN,
        ),
    )
    val openApp = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )
    return NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.note_icon)
        .setContentTitle(context.getString(R.string.peek_notice))
        .setContentText(context.getString(R.string.peek_notice_more))
        .setContentIntent(openApp)
        .setOngoing(true)
        .setSilent(true)
        .build()
}
