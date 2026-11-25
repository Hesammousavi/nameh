package org.fossify.messages.helpers

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.getContrastColor
import org.fossify.messages.R
import org.fossify.messages.classifier.FreshOtp
import org.fossify.messages.classifier.OtpCandidate

/**
 * A card above the conversation list that shows the newest unread one-time code, large, with a copy button.
 * It goes away by itself when the code is copied, dismissed, read, or too old to be useful.
 */
class OtpBanner(
    private val root: View,
    private val onOpen: (threadId: Long) -> Unit,
    private val onCopy: (code: String) -> Unit,
) {
    private var candidates: List<OtpCandidate> = emptyList()
    private var dismissedKey: String? = null
    private var primary = Color.BLACK
    private var text = Color.BLACK
    private val expire = Runnable { render() }

    fun update(candidates: List<OtpCandidate>, primaryColor: Int, textColor: Int) {
        this.candidates = candidates
        primary = primaryColor
        text = textColor
        render()
    }

    private fun render() {
        root.removeCallbacks(expire)
        val now = System.currentTimeMillis()
        val otp = FreshOtp.pick(candidates, now)
        if (otp == null || otp.key == dismissedKey) {
            root.visibility = View.GONE
            return
        }

        root.background = GradientDrawable().apply {
            cornerRadius = CORNER_RADIUS_DP * root.resources.displayMetrics.density
            setColor(primary.adjustAlpha(BACKGROUND_ALPHA))
        }
        root.findViewById<TextView>(R.id.otp_title).apply {
            this.text = otp.title
            setTextColor(this@OtpBanner.text.adjustAlpha(SECONDARY_ALPHA))
        }
        root.findViewById<TextView>(R.id.otp_code).apply {
            this.text = otp.code
            setTextColor(primary)
        }
        root.findViewById<TextView>(R.id.otp_copy).apply {
            setTextColor(primary.getContrastColor())
            background = GradientDrawable().apply {
                cornerRadius = COPY_RADIUS_DP * root.resources.displayMetrics.density
                setColor(primary)
            }
            setOnClickListener {
                onCopy(otp.code)
                dismiss(otp)
            }
        }
        root.findViewById<ImageView>(R.id.otp_close).apply {
            setColorFilter(this@OtpBanner.text.adjustAlpha(SECONDARY_ALPHA))
            setOnClickListener { dismiss(otp) }
        }
        root.setOnClickListener { onOpen(otp.threadId) }
        root.visibility = View.VISIBLE

        val remaining = otp.dateSeconds * MS_PER_SECOND + FreshOtp.FRESH_WINDOW_MS - now
        root.postDelayed(expire, remaining.coerceAtLeast(0L) + EXPIRY_MARGIN_MS)
    }

    private fun dismiss(otp: FreshOtp) {
        dismissedKey = otp.key
        render()
    }

    private companion object {
        const val CORNER_RADIUS_DP = 16
        const val COPY_RADIUS_DP = 14
        const val BACKGROUND_ALPHA = 0.12f
        const val SECONDARY_ALPHA = 0.7f
        const val MS_PER_SECOND = 1000L
        const val EXPIRY_MARGIN_MS = 500L
    }
}
