package org.fossify.messages.helpers

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.messages.R
import org.fossify.messages.classifier.MoneyUnit
import org.fossify.messages.classifier.Transaction
import org.fossify.messages.classifier.TransactionDirection
import org.fossify.messages.classifier.TransactionParser
import org.fossify.messages.databinding.ViewTransactionCardBinding
import java.text.NumberFormat
import java.util.Locale

/**
 * Shows a parsed bank message as a card (direction, amount, balance, card) in place of the raw text. The original
 * text stays one tap away, because a wrong parse must never hide what the bank actually wrote.
 */
object TransactionCard {
    private const val CORNER_RADIUS_DP = 18
    private const val CHIP_RADIUS_DP = 10
    private const val CHIP_ALPHA = 0.14f
    private const val SECONDARY_ALPHA = 0.7f

    /**
     * Fills [holder] with the card for [body] and hides [bodyView] until "Original text" is tapped. Returns false
     * (holder emptied and hidden, [bodyView] untouched) when [body] is not a confident bank transaction.
     */
    fun bind(
        context: Context,
        holder: ViewGroup,
        bodyView: View,
        body: String,
        textColor: Int,
        bubbleColor: Int,
    ): Boolean {
        holder.removeAllViews()
        val transaction = TransactionParser.parse(body)
        if (transaction == null) {
            holder.visibility = View.GONE
            return false
        }

        val card = ViewTransactionCardBinding.inflate(LayoutInflater.from(context), holder, true)
        val density = context.resources.displayMetrics.density
        holder.background = GradientDrawable().apply {
            cornerRadius = CORNER_RADIUS_DP * density
            setColor(bubbleColor)
        }

        val accent = context.getColor(
            if (transaction.direction == TransactionDirection.CREDIT) R.color.nameh_credit else R.color.nameh_debit
        )
        val secondary = textColor.adjustAlpha(SECONDARY_ALPHA)
        card.transactionChip.apply {
            setText(
                if (transaction.direction == TransactionDirection.CREDIT) {
                    R.string.transaction_deposit
                } else {
                    R.string.transaction_withdrawal
                }
            )
            setTextColor(accent)
            background = GradientDrawable().apply {
                cornerRadius = CHIP_RADIUS_DP * density
                setColor(accent.adjustAlpha(CHIP_ALPHA))
            }
        }
        card.transactionAmount.apply {
            text = money(context, transaction.amount, transaction.unit)
            setTextColor(textColor)
        }
        fill(card, context, transaction, secondary)

        bodyView.visibility = View.GONE
        card.transactionToggle.apply {
            setTextColor(accent)
            setText(R.string.transaction_show_original)
            setOnClickListener {
                val showing = bodyView.visibility != View.VISIBLE
                bodyView.visibility = if (showing) View.VISIBLE else View.GONE
                setText(if (showing) R.string.transaction_hide_original else R.string.transaction_show_original)
            }
        }
        holder.visibility = View.VISIBLE
        return true
    }

    private fun fill(card: ViewTransactionCardBinding, context: Context, transaction: Transaction, secondary: Int) {
        card.transactionBalance.apply {
            val balance = transaction.balance
            visibility = if (balance == null) View.GONE else View.VISIBLE
            if (balance != null) {
                val label = context.getString(R.string.transaction_balance)
                text = "$label: ${money(context, balance, transaction.unit)}"
            }
            setTextColor(secondary)
        }
        card.transactionCardDigits.apply {
            visibility = if (transaction.card == null) View.GONE else View.VISIBLE
            text = context.getString(R.string.transaction_card) + ": ****" + localizedDigits(transaction.card.orEmpty())
            setTextColor(secondary)
        }
    }

    private fun money(context: Context, value: Long, unit: MoneyUnit): String {
        val unitName = context.getString(if (unit == MoneyUnit.TOMAN) R.string.unit_toman else R.string.unit_rial)
        return NumberFormat.getIntegerInstance(displayLocale()).format(value) + " " + unitName
    }

    private fun localizedDigits(digits: String): String {
        val format = NumberFormat.getIntegerInstance(displayLocale()).apply { isGroupingUsed = false }
        return digits.map { if (it.isDigit()) format.format(it.digitToInt()) else it.toString() }.joinToString("")
    }

    private fun displayLocale(): Locale {
        val current = Locale.getDefault()
        return if (current.language == "fa") Locale.forLanguageTag("fa") else current
    }
}
