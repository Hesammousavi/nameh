package org.fossify.messages.helpers

import android.annotation.SuppressLint
import android.content.Context
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.updateLayoutParams
import org.fossify.messages.R
import org.fossify.messages.extensions.subscriptionManagerCompat
import org.fossify.messages.models.Message

/**
 * The quiet line under a message: the time it was sent or received, and the SIM card when the phone has two.
 * Shown once under the last message of a cluster (same direction, same SIM, within a few minutes), not under each.
 */
object MessageMeta {
    private const val CLUSTER_SECONDS = 300
    private const val MUTED_ALPHA = 0.55f
    private const val MS_PER_SECOND = 1000L
    private const val ALPHA_MAX = 255

    private var simLabels: Map<Int, String>? = null

    /** True when [next] continues the same run of messages as [message], so the time is shown further down. */
    fun continuesCluster(message: Message, next: Any?): Boolean {
        return next is Message &&
            next.isReceivedMessage() == message.isReceivedMessage() &&
            next.subscriptionId == message.subscriptionId &&
            next.date - message.date <= CLUSTER_SECONDS
    }

    fun bind(
        view: TextView,
        message: Message,
        show: Boolean,
        showSim: Boolean,
        textColor: Int,
        sizePx: Float,
        photoId: Int,
    ) {
        if (!show) {
            view.visibility = android.view.View.GONE
            return
        }
        val time = TimeDisplay.format(view.context, message.date * MS_PER_SECOND)
        val sim = if (showSim) simLabel(view.context, message.subscriptionId) else null
        view.text = if (sim == null) time else "$time  •  ${view.context.getString(R.string.sim_label, sim)}"
        view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sizePx)
        view.setTextColor(ColorUtils.setAlphaComponent(textColor, (ALPHA_MAX * MUTED_ALPHA).toInt()))
        view.visibility = android.view.View.VISIBLE
        view.updateLayoutParams<RelativeLayout.LayoutParams> {
            if (message.isReceivedMessage()) {
                removeRule(RelativeLayout.ALIGN_PARENT_END)
                addRule(RelativeLayout.END_OF, photoId)
            } else {
                removeRule(RelativeLayout.END_OF)
                addRule(RelativeLayout.ALIGN_PARENT_END)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun simLabel(context: Context, subscriptionId: Int): String? {
        if (subscriptionId == -1) return null
        val labels = simLabels ?: runCatching {
            val map = HashMap<Int, String>()
            context.subscriptionManagerCompat().activeSubscriptionInfoList?.forEachIndexed { index, info ->
                map[info.subscriptionId] = "${index + 1}"
            }
            map
        }.getOrDefault(emptyMap()).also { simLabels = it }
        return labels[subscriptionId]
    }

}
