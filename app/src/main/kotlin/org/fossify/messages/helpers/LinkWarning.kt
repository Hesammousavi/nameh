package org.fossify.messages.helpers

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.style.URLSpan
import android.text.util.Linkify
import android.view.View
import android.widget.TextView
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.messages.R
import org.fossify.messages.classifier.LinkFinding
import org.fossify.messages.classifier.LinkRisk
import org.fossify.messages.classifier.LinkSafety
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.classifier.SmsClassifier
import org.fossify.messages.extensions.config
import org.fossify.messages.models.Message

/**
 * Makes links in a received message tappable and, for links that look like a scam, shows a warning under the
 * message and asks before opening. Links of any other shape open directly, as before.
 */
object LinkWarning {
    private const val CORNER_RADIUS_DP = 12
    private const val BACKGROUND_ALPHA = 0.12f

    /**
     * Warnings are for messages from strangers that are not advertising: ads carry shortened links as a matter of
     * course, and a friend sharing a link is not a scam. The switch in settings turns it all off.
     */
    fun shouldWarn(context: Context, message: Message): Boolean {
        if (!context.config.linkWarningsEnabled || !message.isReceivedMessage()) return false
        val address = message.senderPhoneNumber
        val isKnownContact = message.senderName != address && message.senderName.any { it.isLetter() } &&
            !SenderDirectory.contains(address)
        return SmsClassifier.classify(
            address = address,
            body = message.body,
            isKnownContact = isKnownContact,
            senderOverride = context.config.getSenderOverride(address)
        ).category.let { it != SmsCategory.PROMO && !isKnownContact }
    }

    /** The text to show: [body] with its links made tappable. Risky links ask for confirmation first. */
    fun linkify(activity: Activity, body: String, warn: Boolean): CharSequence {
        val text = SpannableString(body)
        Linkify.addLinks(text, Linkify.WEB_URLS or Linkify.EMAIL_ADDRESSES)
        if (!warn) return text

        for (span in text.getSpans(0, text.length, URLSpan::class.java)) {
            val finding = LinkSafety.assessUrl(span.url) ?: continue
            val start = text.getSpanStart(span)
            val end = text.getSpanEnd(span)
            text.removeSpan(span)
            text.setSpan(GuardedSpan(span.url, finding, activity), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return text
    }

    /** Fills [view] with the warning for [body], or hides it when no link looks risky. */
    fun bindBanner(view: TextView, body: String, warn: Boolean, accent: Int) {
        val findings = if (warn) LinkSafety.assess(body) else emptyList()
        if (findings.isEmpty()) {
            view.visibility = View.GONE
            return
        }
        val context = view.context
        val reason = context.getString(reasonOf(findings.first().risks.first()))
        view.text = "${context.getString(R.string.link_warning_title)}: $reason"
        view.setTextColor(accent)
        view.background = GradientDrawable().apply {
            cornerRadius = CORNER_RADIUS_DP * context.resources.displayMetrics.density
            setColor(accent.adjustAlpha(BACKGROUND_ALPHA))
        }
        view.visibility = View.VISIBLE
    }

    private fun reasonOf(risk: LinkRisk) = when (risk) {
        LinkRisk.SHORTENER -> R.string.link_risk_shortener
        LinkRisk.IP_ADDRESS -> R.string.link_risk_ip
        LinkRisk.LOOKALIKE_CHARACTERS -> R.string.link_risk_lookalike_characters
        LinkRisk.HIDDEN_HOST -> R.string.link_risk_hidden_host
        LinkRisk.LONG_ADDRESS -> R.string.link_risk_long_address
        LinkRisk.ODD_EXTENSION -> R.string.link_risk_odd_extension
        LinkRisk.BRAND_LOOKALIKE -> R.string.link_risk_brand_lookalike
    }

    private class GuardedSpan(
        url: String,
        private val finding: LinkFinding,
        private val activity: Activity,
    ) : URLSpan(url) {
        override fun onClick(widget: View) {
            val reason = activity.getString(reasonOf(finding.risks.first()))
            ConfirmationDialog(
                activity = activity,
                message = activity.getString(R.string.link_warning_confirm, finding.host, reason),
                positive = org.fossify.commons.R.string.yes,
                negative = org.fossify.commons.R.string.no
            ) {
                runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            }
        }
    }
}
