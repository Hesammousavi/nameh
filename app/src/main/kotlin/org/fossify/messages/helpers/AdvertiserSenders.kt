package org.fossify.messages.helpers

import android.content.Context
import org.fossify.messages.classifier.ClassifierRules
import org.fossify.messages.classifier.SmsClassifier
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.messagesDB

private const val COUNT_SEPARATOR = '|'
private const val MAX_TRACKED_SENDERS = 500
private const val OPT_OUT_LIKE = "%لغو%"
private const val OPT_OUT_REASON = "opt_out"

/**
 * Senders that advertise. Iranian advertisers must add an opt-out line («لغو 11») to every promotion, but the
 * subtle ones leave it off now and then and use no discount word either. A sender that has already sent
 * [ClassifierRules.ADVERTISER_OPT_OUTS] opt-out lines is remembered, and its other messages are filed as promotions
 * unless they are one-time codes, transactions or bills. Everything stays on the phone, in settings.
 */
object AdvertiserSenders {

    fun isKnown(context: Context, address: String): Boolean = senderKey(address) in knownKeys(context)

    /** Sender keys of every known advertiser, read once so a long list of conversations is checked cheaply. */
    fun knownKeys(context: Context): Set<String> {
        return counts(context).filterValues { it >= ClassifierRules.ADVERTISER_OPT_OUTS }.keys
    }

    fun isKnown(knownKeys: Set<String>, address: String) = senderKey(address) in knownKeys

    /** Called for each received message: counts it when it carries an opt-out line. */
    fun learn(context: Context, address: String, body: String) {
        if (!hasOptOut(body)) return
        val key = senderKey(address)
        val updated = counts(context).toMutableMap()
        updated[key] = (updated[key] ?: 0) + 1
        save(context, updated)
    }

    /** One pass over the stored messages so senders seen before this feature existed are known too. */
    fun backfill(context: Context) {
        val config = context.config
        if (config.advertiserBackfillDone) return
        val found = HashMap<String, Int>()
        context.messagesDB.getMessagesWithText(OPT_OUT_LIKE)
            .filter { it.isReceivedMessage() && hasOptOut(it.body) }
            .forEach { found.merge(senderKey(it.senderPhoneNumber), 1, Int::plus) }
        save(context, found)
        config.advertiserBackfillDone = true
    }

    private fun hasOptOut(body: String) = SmsClassifier.classify("", body).reasons.contains(OPT_OUT_REASON)

    private fun counts(context: Context): Map<String, Int> {
        return context.config.advertiserOptOutEntries.mapNotNull { entry ->
            val count = entry.substringAfterLast(COUNT_SEPARATOR).toIntOrNull() ?: return@mapNotNull null
            entry.substringBeforeLast(COUNT_SEPARATOR) to count
        }.toMap()
    }

    private fun save(context: Context, counts: Map<String, Int>) {
        context.config.advertiserOptOutEntries = counts.entries
            .sortedByDescending { it.value }
            .take(MAX_TRACKED_SENDERS)
            .map { "${it.key}$COUNT_SEPARATOR${it.value}" }
            .toSet()
    }
}
