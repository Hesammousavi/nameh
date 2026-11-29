package org.fossify.messages.helpers

import android.content.Context
import org.fossify.commons.helpers.BaseConfig
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.classifier.TabsModel
import org.fossify.messages.extensions.getDefaultKeyboardHeight
import org.fossify.messages.models.Conversation

class Config(context: Context) : BaseConfig(context) {
    companion object {
        fun newInstance(context: Context) = Config(context)
    }

    /** True once Nameh's brand colours were written as the initial theme (done once, first launch). */
    /** True from the first launch until every thread's latest messages were cached locally. */
    var messagesPreloadPending: Boolean
        get() = prefs.getBoolean("nameh_messages_preload_pending", false)
        set(value) = prefs.edit().putBoolean("nameh_messages_preload_pending", value).apply()

    var namehThemeApplied: Boolean
        get() = prefs.getBoolean("nameh_theme_applied", false)
        set(value) = prefs.edit().putBoolean("nameh_theme_applied", value).apply()

    /** Tabs (as [SmsCategory] ids; UNKNOWN is the list when tabs are off) that show only unread conversations. */
    var unreadOnlyTabs: Set<String>
        get() = prefs.getStringSet("nameh_unread_only", emptySet())!!
        set(value) = prefs.edit().putStringSet("nameh_unread_only", value).apply()

    /** Keep promotions out of the All tab (they stay in the Promotions tab). Off until the user chooses. */
    var hidePromoInAll: Boolean
        get() = prefs.getBoolean("nameh_hide_promo_in_all", false)
        set(value) = prefs.edit().putBoolean("nameh_hide_promo_in_all", value).apply()

    /** True once the user answered the one-time card that offers [hidePromoInAll]. */
    var promoPromptAnswered: Boolean
        get() = prefs.getBoolean("nameh_promo_prompt_answered", false)
        set(value) = prefs.edit().putBoolean("nameh_promo_prompt_answered", value).apply()

    /** Which calendar dates use; one of the [CalendarType] constants. */
    var calendarType: Int
        get() = prefs.getInt("nameh_calendar_type", CalendarType.AUTO)
        set(value) = prefs.edit().putInt("nameh_calendar_type", value).apply()

    /** How times are shown; one of the [TimeDisplay] constants. */
    var timeDisplay: Int
        get() = prefs.getInt("nameh_time_display", TimeDisplay.AUTO)
        set(value) = prefs.edit().putInt("nameh_time_display", value).apply()

    /** Show the unread count on the app icon (carried by one silent notification). */
    var showIconBadge: Boolean
        get() = prefs.getBoolean("nameh_show_icon_badge", true)
        set(value) = prefs.edit().putBoolean("nameh_show_icon_badge", value).apply()

    /** True once the first-run screens were shown (or skipped). */
    var onboardingDone: Boolean
        get() = prefs.getBoolean("nameh_onboarding_done", false)
        set(value) = prefs.edit().putBoolean("nameh_onboarding_done", value).apply()

    /** Warn about links with the shape of a scam (shortened, raw IP, imitated bank name, ...). */
    var linkWarningsEnabled: Boolean
        get() = prefs.getBoolean("nameh_link_warnings", true)
        set(value) = prefs.edit().putBoolean("nameh_link_warnings", value).apply()

    /** Version of senders.json the stored conversation titles were last refreshed against. */
    var senderDirectoryVersion: Int
        get() = prefs.getInt("nameh_sender_directory_version", 0)
        set(value) = prefs.edit().putInt("nameh_sender_directory_version", value).apply()

    fun saveUseSIMIdAtNumber(number: String, SIMId: Int) {
        prefs.edit().putInt(USE_SIM_ID_PREFIX + number, SIMId).apply()
    }

    fun getUseSIMIdAtNumber(number: String) = prefs.getInt(USE_SIM_ID_PREFIX + number, 0)

    var showCharacterCounter: Boolean
        get() = prefs.getBoolean(SHOW_CHARACTER_COUNTER, false)
        set(showCharacterCounter) = prefs.edit()
            .putBoolean(SHOW_CHARACTER_COUNTER, showCharacterCounter).apply()

    var useSimpleCharacters: Boolean
        get() = prefs.getBoolean(USE_SIMPLE_CHARACTERS, false)
        set(useSimpleCharacters) = prefs.edit()
            .putBoolean(USE_SIMPLE_CHARACTERS, useSimpleCharacters).apply()

    var sendOnEnter: Boolean
        get() = prefs.getBoolean(SEND_ON_ENTER, false)
        set(sendOnEnter) = prefs.edit().putBoolean(SEND_ON_ENTER, sendOnEnter).apply()

    var enableDeliveryReports: Boolean
        get() = prefs.getBoolean(ENABLE_DELIVERY_REPORTS, false)
        set(enableDeliveryReports) = prefs.edit()
            .putBoolean(ENABLE_DELIVERY_REPORTS, enableDeliveryReports).apply()

    var sendLongMessageMMS: Boolean
        get() = prefs.getBoolean(SEND_LONG_MESSAGE_MMS, false)
        set(sendLongMessageMMS) = prefs.edit().putBoolean(SEND_LONG_MESSAGE_MMS, sendLongMessageMMS)
            .apply()

    var sendGroupMessageMMS: Boolean
        get() = prefs.getBoolean(SEND_GROUP_MESSAGE_MMS, false)
        set(sendGroupMessageMMS) = prefs.edit()
            .putBoolean(SEND_GROUP_MESSAGE_MMS, sendGroupMessageMMS).apply()

    val isGroupMessageMmsPreferenceResolved: Boolean
        get() = prefs.contains(SEND_GROUP_MESSAGE_MMS)

    var lockScreenVisibilitySetting: Int
        get() = prefs.getInt(LOCK_SCREEN_VISIBILITY, LOCK_SCREEN_SENDER_MESSAGE)
        set(lockScreenVisibilitySetting) = prefs.edit()
            .putInt(LOCK_SCREEN_VISIBILITY, lockScreenVisibilitySetting).apply()

    var mmsFileSizeLimit: Long
        get() = prefs.getLong(MMS_FILE_SIZE_LIMIT, FILE_SIZE_200_KB)
        set(mmsFileSizeLimit) = prefs.edit().putLong(MMS_FILE_SIZE_LIMIT, mmsFileSizeLimit).apply()

    var pinnedConversations: Set<String>
        get() = prefs.getStringSet(PINNED_CONVERSATIONS, HashSet<String>())!!
        set(pinnedConversations) = prefs.edit()
            .putStringSet(PINNED_CONVERSATIONS, pinnedConversations).apply()

    fun addPinnedConversationByThreadId(threadId: Long) {
        pinnedConversations = pinnedConversations.plus(threadId.toString())
    }

    fun addPinnedConversations(conversations: List<Conversation>) {
        pinnedConversations = pinnedConversations.plus(conversations.map { it.threadId.toString() })
    }

    fun removePinnedConversationByThreadId(threadId: Long) {
        pinnedConversations = pinnedConversations.minus(threadId.toString())
    }

    fun removePinnedConversations(conversations: List<Conversation>) {
        pinnedConversations =
            pinnedConversations.minus(conversations.map { it.threadId.toString() })
    }

    var blockedKeywords: Set<String>
        get() = prefs.getStringSet(BLOCKED_KEYWORDS, HashSet<String>())!!
        set(blockedKeywords) = prefs.edit().putStringSet(BLOCKED_KEYWORDS, blockedKeywords).apply()

    fun addBlockedKeyword(keyword: String) {
        blockedKeywords = blockedKeywords.plus(keyword)
    }

    fun removeBlockedKeyword(keyword: String) {
        blockedKeywords = blockedKeywords.minus(keyword)
    }

    /** Sort conversations into the personal / services / promotions tabs. */
    var categoriesEnabled: Boolean
        get() = prefs.getBoolean("nameh_categories_enabled", true)
        set(value) = prefs.edit().putBoolean("nameh_categories_enabled", value).apply()

    /** Show one quiet, grouped notification for promotions instead of a normal one per message. */
    var quietPromotionNotifications: Boolean
        get() = prefs.getBoolean("nameh_quiet_promotion_notifications", true)
        set(value) = prefs.edit().putBoolean("nameh_quiet_promotion_notifications", value).apply()

    /** Promotions dated after this (epoch seconds) count as new in the quiet notification. Set when the app opens. */
    var promotionsSeenUntil: Int
        get() = prefs.getInt("nameh_promotions_seen_until", 0)
        set(value) = prefs.edit().putInt("nameh_promotions_seen_until", value).apply()

    /** The tabs the user arranged, as JSON. Read and write it through [TabsStore]. */
    var tabsJson: String?
        get() = prefs.getString("nameh_tabs", null)
        set(value) = prefs.edit().putString("nameh_tabs", value).apply()

    /** Id of the tab open on the main screen (see [TabsModel]). */
    var selectedTab: String
        get() = prefs.getString("nameh_selected_tab", TabsModel.PERSONAL) ?: TabsModel.PERSONAL
        set(value) = prefs.edit().putString("nameh_selected_tab", value).apply()

    /** User overrides as "senderKey|categoryId" entries. Use the helpers in SenderOverrides.kt. */
    var senderOverrideEntries: Set<String>
        get() = prefs.getStringSet("nameh_sender_overrides", emptySet())!!
        set(value) = prefs.edit().putStringSet("nameh_sender_overrides", value).apply()

    /** "senderKey|count": opt-out lines seen per sender, see [AdvertiserSenders]. */
    var advertiserOptOutEntries: Set<String>
        get() = prefs.getStringSet("nameh_advertiser_opt_outs", emptySet())!!
        set(value) = prefs.edit().putStringSet("nameh_advertiser_opt_outs", value).apply()

    var advertiserBackfillDone: Boolean
        get() = prefs.getBoolean("nameh_advertiser_backfill_done", false)
        set(value) = prefs.edit().putBoolean("nameh_advertiser_backfill_done", value).apply()

    var exportSms: Boolean
        get() = prefs.getBoolean(EXPORT_SMS, true)
        set(exportSms) = prefs.edit().putBoolean(EXPORT_SMS, exportSms).apply()

    var exportMms: Boolean
        get() = prefs.getBoolean(EXPORT_MMS, true)
        set(exportMms) = prefs.edit().putBoolean(EXPORT_MMS, exportMms).apply()

    var importSms: Boolean
        get() = prefs.getBoolean(IMPORT_SMS, true)
        set(importSms) = prefs.edit().putBoolean(IMPORT_SMS, importSms).apply()

    var importMms: Boolean
        get() = prefs.getBoolean(IMPORT_MMS, true)
        set(importMms) = prefs.edit().putBoolean(IMPORT_MMS, importMms).apply()

    var wasDbCleared: Boolean
        get() = prefs.getBoolean(WAS_DB_CLEARED, false)
        set(wasDbCleared) = prefs.edit().putBoolean(WAS_DB_CLEARED, wasDbCleared).apply()

    var keyboardHeight: Int
        get() = prefs.getInt(SOFT_KEYBOARD_HEIGHT, context.getDefaultKeyboardHeight())
        set(keyboardHeight) = prefs.edit().putInt(SOFT_KEYBOARD_HEIGHT, keyboardHeight).apply()

    /** The recycle bin was removed (it is deprecated upstream), so deleting is always final. */
    var useRecycleBin: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) = Unit

    var lastRecycleBinCheck: Long
        get() = prefs.getLong(LAST_RECYCLE_BIN_CHECK, 0L)
        set(lastRecycleBinCheck) = prefs.edit().putLong(LAST_RECYCLE_BIN_CHECK, lastRecycleBinCheck)
            .apply()

    var isArchiveAvailable: Boolean
        get() = prefs.getBoolean(IS_ARCHIVE_AVAILABLE, true)
        set(isArchiveAvailable) = prefs.edit().putBoolean(IS_ARCHIVE_AVAILABLE, isArchiveAvailable)
            .apply()

    var customNotifications: Set<String>
        get() = prefs.getStringSet(CUSTOM_NOTIFICATIONS, HashSet<String>())!!
        set(customNotifications) = prefs.edit()
            .putStringSet(CUSTOM_NOTIFICATIONS, customNotifications).apply()

    fun addCustomNotificationsByThreadId(threadId: Long) {
        customNotifications = customNotifications.plus(threadId.toString())
    }

    fun removeCustomNotificationsByThreadId(threadId: Long) {
        customNotifications = customNotifications.minus(threadId.toString())
    }

    var lastBlockedKeywordExportPath: String
        get() = prefs.getString(LAST_BLOCKED_KEYWORD_EXPORT_PATH, "")!!
        set(lastBlockedNumbersExportPath) = prefs.edit()
            .putString(LAST_BLOCKED_KEYWORD_EXPORT_PATH, lastBlockedNumbersExportPath).apply()

    var keepConversationsArchived: Boolean
        get() = prefs.getBoolean(KEEP_CONVERSATIONS_ARCHIVED, false)
        set(keepConversationsArchived) = prefs.edit()
            .putBoolean(KEEP_CONVERSATIONS_ARCHIVED, keepConversationsArchived).apply()
}
