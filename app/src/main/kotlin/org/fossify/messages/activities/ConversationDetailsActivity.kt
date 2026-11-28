package org.fossify.messages.activities

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.launchActivityIntent
import org.fossify.commons.extensions.notificationManager
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.KEY_PHONE
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.helpers.SimpleContactsHelper
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.SimpleContact
import org.fossify.messages.helpers.DefaultAvatar
import org.fossify.messages.R
import org.fossify.messages.adapters.ContactsAdapter
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.databinding.ActivityConversationDetailsBinding
import org.fossify.messages.databinding.ItemDetailsActionBinding
import org.fossify.messages.databinding.ItemDetailsRowBinding
import org.fossify.messages.dialogs.RenameConversationDialog
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.conversationsDB
import org.fossify.messages.extensions.dialNumber
import org.fossify.messages.extensions.getContactFromAddress
import org.fossify.messages.extensions.getThreadParticipants
import org.fossify.messages.extensions.messagesDB
import org.fossify.messages.extensions.renameConversation
import org.fossify.messages.extensions.startContactDetailsIntent
import org.fossify.messages.helpers.ConversationActions
import org.fossify.messages.helpers.AdvertiserSenders
import org.fossify.messages.helpers.ConversationCategorizer
import org.fossify.messages.helpers.PhoneText
import org.fossify.messages.helpers.THREAD_ID
import org.fossify.messages.helpers.getSenderOverride
import org.fossify.messages.helpers.refreshConversations
import org.fossify.messages.helpers.setSenderOverride
import org.fossify.messages.models.Conversation

/**
 * The page behind the conversation title: who it is, quick actions (call, add to contacts, archive, block) and the
 * settings that belong to this one conversation, grouped in cards.
 */
class ConversationDetailsActivity : SimpleActivity() {

    private var threadId: Long = 0L
    private var conversation: Conversation? = null
    private var participants: ArrayList<SimpleContact> = arrayListOf()

    private val binding by viewBinding(ActivityConversationDetailsBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        setupEdgeToEdge(padBottomSystem = listOf(binding.conversationDetailsNestedScrollview))
        setupMaterialScrollListener(
            scrollingView = binding.conversationDetailsNestedScrollview,
            topAppBar = binding.conversationDetailsAppbar,
        )

        threadId = intent.getLongExtra(THREAD_ID, 0L)
        ensureBackgroundThread {
            conversation = conversationsDB.getConversationWithThreadId(threadId)
            participants = if (conversation?.isScheduled == true) {
                messagesDB.getThreadMessages(threadId).firstOrNull()?.participants ?: arrayListOf()
            } else {
                getThreadParticipants(threadId, null)
            }
            runOnUiThread { setupContent() }
        }
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.conversationDetailsAppbar, NavigationIcon.Arrow)
        updateTextColors(binding.conversationDetailsHolder)
        binding.membersHeading.setTextColor(getProperPrimaryColor())
    }

    private fun setupContent() {
        val current = conversation ?: return
        val isGroup = current.isGroupConversation

        SimpleContactsHelper(this).loadContactImage(
            path = current.photoUri,
            imageView = binding.detailsAvatar,
            placeholderName = current.title,
            placeholderImage = if (isGroup) null else DefaultAvatar.drawable(this, current.title),
        )
        PhoneText.setOn(binding.conversationName, current.title)
        binding.conversationName.setTextColor(getProperTextColor())
        binding.conversationName.setOnClickListener { rename() }

        val showNumber = !isGroup && current.title != current.phoneNumber
        binding.detailsSubtitle.beVisibleIf(showNumber)
        if (showNumber) {
            PhoneText.setOn(binding.detailsSubtitle, current.phoneNumber)
            binding.detailsSubtitle.setTextColor(getProperTextColor().adjustAlpha(MUTED_ALPHA))
        }

        setupActions(current.phoneNumber, isGroup)
        setupRows(current, isGroup)

        binding.membersHeading.beVisibleIf(isGroup)
        binding.participantsRecyclerview.beVisibleIf(isGroup)
        if (isGroup) {
            binding.participantsRecyclerview.adapter =
                ContactsAdapter(this, participants, binding.participantsRecyclerview) {
                    val address = (it as SimpleContact).phoneNumbers.first().normalizedNumber
                    getContactFromAddress(address) { contact -> contact?.let { c -> startContactDetailsIntent(c) } }
                }
        }
    }

    private fun setupActions(number: String, isGroup: Boolean) {
        val phoneIcon = org.fossify.commons.R.drawable.ic_phone_vector
        bindAction(binding.actionCall, phoneIcon, R.string.details_call, !isGroup) { dialNumber(number) }
        bindAction(binding.actionAddContact, R.drawable.ic_nameh_person_add, R.string.details_add_contact, !isGroup) {
            launchActivityIntent(
                Intent(Intent.ACTION_INSERT_OR_EDIT).apply {
                    type = "vnd.android.cursor.item/contact"
                    putExtra(KEY_PHONE, number)
                }
            )
        }
        if (!isGroup) {
            // a number that is already a contact opens that contact instead of offering to add it again
            getContactFromAddress(number) { contact ->
                if (contact != null) {
                    runOnUiThread {
                        val icon = org.fossify.commons.R.drawable.ic_person_vector
                        bindAction(binding.actionAddContact, icon, R.string.details_view_contact, true) {
                            startContactDetailsIntent(contact)
                        }
                    }
                }
            }
        }
        bindAction(binding.actionArchive, R.drawable.ic_archive_vector, R.string.archive, config.isArchiveAvailable) {
            ConversationActions.archive(this, threadId) { finish() }
        }
        bindAction(binding.actionBlock, R.drawable.ic_nameh_block, R.string.details_block, !isGroup) {
            ConversationActions.confirmBlock(this, number) { finish() }
        }
    }

    private fun bindAction(
        action: ItemDetailsActionBinding,
        @DrawableRes icon: Int,
        @StringRes label: Int,
        visible: Boolean,
        onClick: () -> Unit,
    ) {
        val primary = getProperPrimaryColor()
        action.root.visibility = if (visible) View.VISIBLE else View.GONE
        action.actionIcon.apply {
            setImageResource(icon)
            applyColorFilter(primary)
            background?.mutate()?.setTint(primary.adjustAlpha(ICON_BACKGROUND_ALPHA))
        }
        action.actionLabel.apply {
            setText(label)
            setTextColor(getProperTextColor())
        }
        action.root.setOnClickListener { onClick() }
    }

    private fun setupRows(current: Conversation, isGroup: Boolean) {
        val customize = org.fossify.commons.R.string.customize_notifications
        bindRow(binding.rowNotifications, R.drawable.ic_nameh_bell, R.string.enable_custom_notifications, true)
        bindRow(binding.rowCustomizeNotifications, R.drawable.ic_nameh_bell, customize)
        bindRow(binding.rowPromotion, R.drawable.ic_nameh_tag, R.string.details_is_promotion, true)
        bindRow(binding.rowRename, org.fossify.commons.R.drawable.ic_edit_vector, R.string.rename_conversation)

        setupCustomNotifications()
        binding.rowPromotion.root.beVisibleIf(!isGroup && config.categoriesEnabled)
        val category = ConversationCategorizer.categoryOf(
            current,
            config.getSenderOverride(current.phoneNumber),
            AdvertiserSenders.isKnown(this, current.phoneNumber)
        )
        binding.rowPromotion.rowSwitch.isChecked = category == SmsCategory.PROMO
        binding.rowPromotion.root.setOnClickListener { togglePromotion(current) }
        binding.rowRename.root.setOnClickListener { rename() }
    }

    private fun bindRow(
        row: ItemDetailsRowBinding,
        @DrawableRes icon: Int,
        @StringRes title: Int,
        withSwitch: Boolean = false,
    ) {
        row.rowIcon.setImageResource(icon)
        row.rowIcon.applyColorFilter(getProperPrimaryColor())
        row.rowTitle.setText(title)
        row.rowTitle.setTextColor(getProperTextColor())
        row.rowChevron.applyColorFilter(getProperTextColor().adjustAlpha(MUTED_ALPHA))
        row.rowChevron.beVisibleIf(!withSwitch)
        row.rowSwitch.beVisibleIf(withSwitch)
    }

    private fun togglePromotion(current: Conversation) {
        val switch = binding.rowPromotion.rowSwitch
        switch.toggle()
        val category = if (switch.isChecked) SmsCategory.PROMO else ConversationCategorizer.nonPromoCategory(current)
        config.setSenderOverride(current.phoneNumber, category)
        refreshConversations()
    }

    private fun setupCustomNotifications() {
        val row = binding.rowNotifications
        row.rowSwitch.isChecked = config.customNotifications.contains(threadId.toString())
        binding.rowCustomizeNotifications.root.beVisibleIf(row.rowSwitch.isChecked)

        row.root.setOnClickListener {
            row.rowSwitch.toggle()
            if (row.rowSwitch.isChecked) {
                binding.rowCustomizeNotifications.root.beVisible()
                config.addCustomNotificationsByThreadId(threadId)
                ConversationActions.createNotificationChannel(this, threadId, conversation?.title)
            } else {
                binding.rowCustomizeNotifications.root.beGone()
                config.removeCustomNotificationsByThreadId(threadId)
                notificationManager.deleteNotificationChannel(threadId.toString())
            }
        }
        binding.rowCustomizeNotifications.root.setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                    putExtra(Settings.EXTRA_CHANNEL_ID, threadId.toString())
                }
            )
        }
    }

    private fun rename() {
        val current = conversation ?: return
        RenameConversationDialog(this, current) { title ->
            PhoneText.setOn(binding.conversationName, title)
            ensureBackgroundThread { conversation = renameConversation(current, newTitle = title) }
        }
    }

    private companion object {
        const val MUTED_ALPHA = 0.65f
        const val ICON_BACKGROUND_ALPHA = 0.14f
    }
}
