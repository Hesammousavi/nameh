package org.fossify.messages

import android.database.ContentObserver
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import org.fossify.commons.FossifyApp
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.helpers.PERMISSION_READ_CONTACTS
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.rescheduleAllScheduledMessages
import org.fossify.messages.helpers.CommonsSideloadGuard
import org.fossify.messages.helpers.MessagingCache
import org.fossify.messages.helpers.SenderDirectory

class App : FossifyApp() {
    override val isAppLockFeatureAvailable = true

    override fun onCreate() {
        super.onCreate()
        CommonsSideloadGuard.install(this)
        applyNamehThemeOnce()
        SenderDirectory.init(this)
        if (hasPermission(PERMISSION_READ_CONTACTS)) {
            listOf(
                ContactsContract.Contacts.CONTENT_URI,
                ContactsContract.Data.CONTENT_URI,
                ContactsContract.DisplayPhoto.CONTENT_URI
            ).forEach {
                try {
                    contentResolver.registerContentObserver(it, true, contactsObserver)
                } catch (_: Exception) {
                }
            }
        }

        ensureBackgroundThread {
            rescheduleAllScheduledMessages()
            SenderDirectory.refreshStoredTitlesIfNeeded(this)
        }
    }

    /**
     * Sets Nameh's brand palette as the initial theme. Runs once, so a theme the user picks later in
     * Settings > Customize colors is never overwritten.
     */
    private fun applyNamehThemeOnce() {
        val config = config
        if (config.namehThemeApplied) return

        val primary = Color.parseColor("#0B8A85")
        val background = Color.parseColor("#FFFFFF")
        val text = Color.parseColor("#1B2A2A")

        config.isSystemThemeEnabled = false
        config.isGlobalThemeEnabled = false
        config.primaryColor = primary
        config.accentColor = primary
        config.appIconColor = primary
        config.backgroundColor = background
        config.textColor = text
        config.customPrimaryColor = primary
        config.customAppIconColor = primary
        config.customBackgroundColor = background
        config.customTextColor = text
        config.namehThemeApplied = true
    }

    private val contactsObserver =object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            MessagingCache.namePhoto.evictAll()
            MessagingCache.participantsCache.evictAll()
        }
    }
}
