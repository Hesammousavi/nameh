package org.fossify.messages.helpers

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.conversationsDB

/**
 * The number on the app icon. Launchers normally count notifications, and promotions are one grouped notification,
 * so the icon would say "1" next to hundreds of unread messages. Nameh sets the count itself to the unread
 * conversations that matter (everything except promotions).
 *
 * Only Samsung One UI is supported, through its badge provider; elsewhere this does nothing and the launcher keeps
 * its own dot or count.
 */
object LauncherBadge {
    private val SAMSUNG_URI = Uri.parse("content://com.sec.badge/apps?notify=true")
    private const val COLUMN_ID = "_id"
    private const val COLUMN_PACKAGE = "package"
    private const val COLUMN_CLASS = "class"
    private const val COLUMN_COUNT = "badgecount"

    /** Recounts from the database and updates the icon. Safe to call from any thread. */
    fun refresh(context: Context) {
        val appContext = context.applicationContext
        ensureBackgroundThread {
            val unread = appContext.conversationsDB.getUnreadConversations().filter { !it.isArchived }
            val important = if (appContext.config.categoriesEnabled) {
                ConversationCategorizer.categorize(appContext, unread).count { it.category != SmsCategory.PROMO }
            } else {
                unread.size
            }
            update(appContext, important)
        }
    }

    fun update(context: Context, count: Int) {
        val launcherClass = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.component?.className ?: return
        runCatching { updateSamsung(context, count, launcherClass) }
    }

    private fun updateSamsung(context: Context, count: Int, launcherClass: String) {
        val resolver = context.contentResolver
        if (context.packageManager.resolveContentProvider("com.sec.badge", 0) == null) return

        var updated = false
        resolver.query(
            SAMSUNG_URI, arrayOf(COLUMN_ID, COLUMN_CLASS), "$COLUMN_PACKAGE=?", arrayOf(context.packageName), null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val values = ContentValues().apply { put(COLUMN_COUNT, count) }
                resolver.update(SAMSUNG_URI, values, "$COLUMN_ID=?", arrayOf(cursor.getInt(0).toString()))
                if (cursor.getString(1) == launcherClass) updated = true
            }
        }
        if (!updated) {
            val values = ContentValues().apply {
                put(COLUMN_PACKAGE, context.packageName)
                put(COLUMN_CLASS, launcherClass)
                put(COLUMN_COUNT, count)
            }
            resolver.insert(SAMSUNG_URI, values)
        }
    }
}
