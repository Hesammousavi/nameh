package org.fossify.messages.helpers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.addBlockedNumber
import org.fossify.commons.extensions.notificationManager
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.R
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.extensions.updateConversationArchivedStatus

/** Actions of the conversation details page that change something outside the page itself. */
object ConversationActions {

    fun archive(activity: SimpleActivity, threadId: Long, onDone: () -> Unit) {
        ensureBackgroundThread {
            activity.updateConversationArchivedStatus(threadId, true)
            activity.notificationManager.cancel(threadId.hashCode())
            activity.runOnUiThread {
                refreshConversations()
                activity.toast(R.string.conversation_archived)
                onDone()
            }
        }
    }

    fun confirmBlock(activity: SimpleActivity, number: String, onDone: () -> Unit) {
        val question = activity.getString(org.fossify.commons.R.string.block_confirmation, number)
        ConfirmationDialog(activity, question) {
            ensureBackgroundThread {
                activity.addBlockedNumber(number)
                activity.runOnUiThread {
                    refreshConversations()
                    onDone()
                }
            }
        }
    }

    /** A notification channel of its own, so the user can pick a different sound or silence one conversation. */
    fun createNotificationChannel(activity: SimpleActivity, threadId: Long, title: String?) {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setLegacyStreamType(AudioManager.STREAM_NOTIFICATION)
            .build()

        NotificationChannel(threadId.toString(), title, NotificationManager.IMPORTANCE_HIGH).apply {
            setBypassDnd(false)
            setShowBadge(false)
            enableLights(true)
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), audioAttributes)
            enableVibration(true)
            activity.notificationManager.createNotificationChannel(this)
        }
    }
}
