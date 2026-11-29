package org.fossify.messages.helpers

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.R
import org.fossify.messages.activities.MainActivity
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.extensions.config
import java.text.NumberFormat

/**
 * The number on the app icon. Launchers count notifications, and promotions are one grouped notification, so the
 * icon would say "1" next to hundreds of unread messages. Samsung's own badge provider is closed to other apps
 * (its WRITE permission is signature-only), so the count is carried by one silent notification whose number is the
 * unread messages of the "All" tab, the same number that tab shows (see [ConversationCategorizer.allTabTotal]).
 */
object LauncherBadge {
    private const val CHANNEL_ID = "nameh_unread_count"
    private const val NOTIFICATION_ID = 7002

    /** Recounts from the database and updates the icon. Safe to call from any thread. */
    fun refresh(context: Context) {
        val appContext = context.applicationContext
        ensureBackgroundThread {
            val counts = ConversationCategorizer.unreadMessagesByCategory(appContext)
            // exactly what the All tab shows, so promotions left out of All are left out of the icon too
            update(appContext, ConversationCategorizer.allTabTotal(counts, appContext.config.hidePromoInAll))
            // The promotions notification is only replaced when a new promotion arrives. Once they are read it would
            // stay in the shade, and launchers count it, so the icon kept saying "1" with nothing unread.
            if ((counts[SmsCategory.PROMO] ?: 0) == 0) {
                appContext.getSystemService(NotificationManager::class.java)?.cancel(PROMOTIONS_NOTIFICATION_ID)
            }
        }
    }

    @SuppressLint("MissingPermission", "NewApi")
    fun update(context: Context, count: Int) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (count <= 0 || !context.config.showIconBadge) {
            manager.cancel(NOTIFICATION_ID)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, context.getString(R.string.channel_unread_count), NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(true)
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }

        val openPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = context.getString(R.string.unread_messages_count, NumberFormat.getInstance().format(count))
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_messenger)
            .setColor(context.getProperPrimaryColor())
            .setContentTitle(title)
            .setContentText(context.getString(R.string.unread_messages_scope))
            .setNumber(count)
            .setContentIntent(openPendingIntent)
            .setCategory(Notification.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }
}
