package org.fossify.messages.receivers

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import org.fossify.commons.extensions.notificationManager
import org.fossify.messages.R
import org.fossify.messages.helpers.THREAD_ID

/** Handles the "Copy code" action of a one-time-code notification. */
class CopyCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = intent.getStringExtra(EXTRA_CODE) ?: return
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.copy_code), code))
        Toast.makeText(context, R.string.code_copied, Toast.LENGTH_SHORT).show()

        val threadId = intent.getLongExtra(THREAD_ID, 0L)
        if (threadId != 0L) {
            context.notificationManager.cancel(threadId.hashCode())
        }
    }

    companion object {
        const val EXTRA_CODE = "extra_code"
    }
}
