package org.fossify.messages.helpers

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.format.DateFormat
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.messages.R
import org.fossify.messages.classifier.MoneyUnit
import org.fossify.messages.classifier.Transaction
import org.fossify.messages.classifier.TransactionDirection
import org.fossify.messages.classifier.TransactionParser
import org.fossify.messages.databinding.ViewTransactionCardBinding
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

/**
 * Shows a parsed bank message as a receipt: a header with the direction, the amount large, then balance and card as
 * plain rows. The original text stays one tap away, because a wrong parse must never hide what the bank wrote.
 */
object TransactionCard {
    private const val CORNER_RADIUS_DP = 20
    private const val STROKE_DP = 1
    private const val ICON_ALPHA = 1f
    private const val MUTED_ALPHA = 0.6f
    private const val LINE_ALPHA = 0.12f
    private const val UNIT_SIZE = 0.5f
    private const val DARK_SURFACE_LIFT = 0.08f
    private const val LIGHT_SCREEN_LUMINANCE = 0.5
    private const val MS_PER_SECOND = 1000L

    /**
     * Fills [holder] with the card for [body] and hides [bodyView] until "Original text" is tapped. Returns false
     * (holder emptied and hidden, [bodyView] untouched) when [body] is not a confident bank transaction.
     */
    fun bind(
        context: Context,
        holder: ViewGroup,
        bodyView: View,
        body: String,
        dateSeconds: Int,
        textColor: Int,
        screenColor: Int,
    ): Boolean {
        holder.removeAllViews()
        val transaction = TransactionParser.parse(body)
        if (transaction == null) {
            holder.visibility = View.GONE
            return false
        }

        // the bubble row is fixed left-to-right; the card inside follows the language
        holder.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
        val card = ViewTransactionCardBinding.inflate(LayoutInflater.from(context), holder, true)
        val muted = textColor.adjustAlpha(MUTED_ALPHA)
        val line = textColor.adjustAlpha(LINE_ALPHA)
        holder.background = surface(context, screenColor, line)

        val isCredit = transaction.direction == TransactionDirection.CREDIT
        val accent = context.getColor(if (isCredit) R.color.nameh_credit else R.color.nameh_debit)

        card.transactionIcon.apply {
            setImageResource(if (isCredit) R.drawable.ic_tx_credit else R.drawable.ic_tx_debit)
            setColorFilter(Color.WHITE)
            background?.mutate()?.setTint(accent.adjustAlpha(ICON_ALPHA))
        }
        card.transactionTitle.apply {
            setText(if (isCredit) R.string.transaction_deposit else R.string.transaction_withdrawal)
            setTextColor(textColor)
        }
        card.transactionTime.apply {
            text = DateFormat.getTimeFormat(context).format(Date(dateSeconds * MS_PER_SECOND))
            setTextColor(muted)
        }
        card.transactionAmount.text = amountText(context, transaction, if (isCredit) accent else textColor, muted)
        card.transactionDivider.setBackgroundColor(line)
        fillDetails(card, context, transaction, textColor, muted)
        setupToggle(card, context, bodyView)

        holder.visibility = View.VISIBLE
        return true
    }

    private fun surface(context: Context, screenColor: Int, line: Int): GradientDrawable {
        val light = ColorUtils.calculateLuminance(screenColor) > LIGHT_SCREEN_LUMINANCE
        val fill = if (light) Color.WHITE else ColorUtils.blendARGB(screenColor, Color.WHITE, DARK_SURFACE_LIFT)
        val density = context.resources.displayMetrics.density
        return GradientDrawable().apply {
            cornerRadius = CORNER_RADIUS_DP * density
            setColor(fill)
            setStroke((STROKE_DP * density).toInt().coerceAtLeast(1), line)
        }
    }

    /** The number large, its unit small and muted beside it. */
    private fun amountText(context: Context, transaction: Transaction, color: Int, muted: Int): CharSequence {
        val number = NumberFormat.getIntegerInstance(displayLocale()).format(transaction.amount)
        val unit = unitName(context, transaction.unit)
        return SpannableStringBuilder().apply {
            append(number)
            setSpan(ForegroundColorSpan(color), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            val unitStart = length + 1
            append(" ").append(unit)
            setSpan(RelativeSizeSpan(UNIT_SIZE), unitStart, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(muted), unitStart, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun fillDetails(
        card: ViewTransactionCardBinding,
        context: Context,
        transaction: Transaction,
        textColor: Int,
        muted: Int,
    ) {
        val balance = transaction.balance
        val cardDigits = transaction.card
        card.transactionDivider.visibility = if (balance == null && cardDigits == null) View.GONE else View.VISIBLE

        card.transactionBalanceRow.visibility = if (balance == null) View.GONE else View.VISIBLE
        card.transactionBalanceLabel.setTextColor(muted)
        card.transactionBalanceValue.apply {
            setTextColor(textColor)
            if (balance != null) {
                val number = NumberFormat.getIntegerInstance(displayLocale()).format(balance)
                text = "$number ${unitName(context, transaction.unit)}"
            }
        }

        card.transactionCardRow.visibility = if (cardDigits == null) View.GONE else View.VISIBLE
        card.transactionCardLabel.setTextColor(muted)
        card.transactionCardValue.apply {
            setTextColor(textColor)
            if (cardDigits != null) text = "•••• ${localizedDigits(cardDigits)}"
        }
    }

    private fun setupToggle(card: ViewTransactionCardBinding, context: Context, bodyView: View) {
        val primary = context.getProperPrimaryColor()
        bodyView.visibility = View.GONE
        card.transactionToggle.apply {
            setTextColor(primary)
            compoundDrawableTintList = ColorStateList.valueOf(primary)
            fun render(showing: Boolean) {
                setText(if (showing) R.string.transaction_hide_original else R.string.transaction_show_original)
                setCompoundDrawablesRelativeWithIntrinsicBounds(
                    0, 0, if (showing) R.drawable.ic_collapse_up else R.drawable.ic_expand_down, 0
                )
            }
            render(showing = false)
            setOnClickListener {
                val showing = bodyView.visibility != View.VISIBLE
                bodyView.visibility = if (showing) View.VISIBLE else View.GONE
                render(showing)
            }
        }
    }

    private fun unitName(context: Context, unit: MoneyUnit) =
        context.getString(if (unit == MoneyUnit.TOMAN) R.string.unit_toman else R.string.unit_rial)

    private fun localizedDigits(digits: String): String {
        val format = NumberFormat.getIntegerInstance(displayLocale()).apply { isGroupingUsed = false }
        return digits.map { if (it.isDigit()) format.format(it.digitToInt()) else it.toString() }.joinToString("")
    }

    private fun displayLocale(): Locale {
        val current = Locale.getDefault()
        return if (current.language == "fa") Locale.forLanguageTag("fa") else current
    }
}
