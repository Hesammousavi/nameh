package org.fossify.messages.activities

import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.provider.Telephony
import android.text.TextUtils
import androidx.appcompat.content.res.AppCompatResources
import org.fossify.commons.dialogs.PermissionRequiredDialog
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.appLaunched
import org.fossify.commons.extensions.appLockManager
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beGoneIf
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.isVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.checkWhatsNew
import org.fossify.commons.extensions.copyToClipboard
import org.fossify.commons.extensions.convertToBitmap
import org.fossify.commons.extensions.fadeIn
import org.fossify.commons.extensions.getMyContactsCursor
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.openNotificationSettings
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.underlineText
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.LOWER_ALPHA
import org.fossify.commons.helpers.MyContactsContentProvider
import org.fossify.commons.helpers.PERMISSION_READ_CONTACTS
import org.fossify.commons.helpers.PERMISSION_READ_SMS
import org.fossify.commons.helpers.PERMISSION_SEND_SMS
import org.fossify.commons.helpers.SHORT_ANIMATION_DURATION
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.isQPlus
import org.fossify.commons.models.Release
import org.fossify.messages.BuildConfig
import org.fossify.messages.R
import org.fossify.messages.adapters.ConversationsAdapter
import org.fossify.messages.adapters.SearchResultsAdapter
import org.fossify.messages.databinding.ActivityMainBinding
import org.fossify.messages.extensions.checkAndDeleteOldRecycleBinMessages
import org.fossify.messages.extensions.clearAllMessagesIfNeeded
import org.fossify.messages.extensions.clearExpiredScheduledMessages
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.conversationsDB
import org.fossify.messages.extensions.getConversations
import org.fossify.messages.extensions.getMessages
import org.fossify.messages.extensions.insertOrUpdateConversation
import org.fossify.messages.extensions.messagesDB
import org.fossify.messages.classifier.TabsModel
import org.fossify.messages.helpers.MainTabs
import org.fossify.messages.helpers.ConversationCategorizer
import org.fossify.messages.helpers.TabSwipe
import org.fossify.messages.helpers.TabTransition
import org.fossify.messages.helpers.AdvertiserSenders
import org.fossify.messages.helpers.LauncherBadge
import org.fossify.messages.helpers.MainTopBar
import org.fossify.messages.helpers.OPEN_PROMOTIONS_TAB
import org.fossify.messages.helpers.OtpBanner
import org.fossify.messages.helpers.PromoNotice
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.helpers.SEARCHED_MESSAGE_ID
import org.fossify.messages.helpers.SearchMatcher
import org.fossify.messages.helpers.TabSortFilter
import org.fossify.messages.helpers.THREAD_ID
import org.fossify.messages.helpers.THREAD_TITLE
import org.fossify.messages.helpers.formatDateOrTimeLocalized
import org.fossify.messages.models.Conversation
import org.fossify.messages.models.Events
import org.fossify.messages.models.Message
import org.fossify.messages.models.SearchResult
import org.fossify.messages.helpers.MessagesPreloader
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode


private const val MS_PER_SECOND = 1000L
private const val SEARCH_DEBOUNCE_MS = 250L
private const val LIST_SHARE = 40

class MainActivity : SimpleActivity() {
    override var isSearchBarEnabled = false

    private val MAKE_DEFAULT_APP_REQUEST = 1

    private var storedTextColor = 0
    private var storedFontSize = 0
    private var lastSearchedText = ""
    private var bus: EventBus? = null

    /** Every conversation with its category set, before the tab filter is applied. */
    private var categorizedConversations: List<Conversation> = emptyList()

    private val binding by viewBinding(ActivityMainBinding::inflate)

    private lateinit var topBar: MainTopBar

    private val otpBanner by lazy {
        OtpBanner(
            root = binding.otpBanner,
            onOpen = { threadId ->
                categorizedConversations.firstOrNull { it.threadId == threadId }?.let { handleConversationClick(it) }
            },
            onCopy = { code -> copyToClipboard(code) }
        )
    }

    private val promoNotice by lazy {
        PromoNotice(
            root = binding.promoNotice,
            config = { config },
            onChanged = {
                mainTabs.refreshCounts()
                renderConversations()
            }
        )
    }

    private val mainTabs by lazy {
        MainTabs(
            activity = this,
            layout = binding.categoryTabs,
            categorized = { categorizedConversations },
            render = { renderConversations() },
            onSlide = { towardsEnd -> TabTransition.slideIn(binding.conversationsList, towardsEnd) }
        )
    }

    private val tabSwipe by lazy {
        TabSwipe(this, mainTabs.view) {
            (binding.conversationsList.adapter as? ConversationsAdapter)?.isSelecting() == true
        }
    }

    @SuppressLint("InlinedApi")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        appLaunched(BuildConfig.APPLICATION_ID)
        setupOptionsMenu()
        refreshMenuItems()
        // a fresh start opens the pinned tab (Personal by default); later the open tab is kept
        val freshStart = savedInstanceState == null && !intent.getBooleanExtra(OPEN_PROMOTIONS_TAB, false)
        mainTabs.setup(freshStart)
        tabSwipe.attachToEmptyArea(binding.mainHolder)
        selectPromotionsTabIfRequested(intent)

        setupEdgeToEdge(padBottomImeAndSystem = listOf(binding.conversationsList))

        checkAndDeleteOldRecycleBinMessages()
        clearAllMessagesIfNeeded {
            loadMessages()
        }
        // Fossify's sideloading check ("fake version" dialog) is intentionally removed: it flags every fork.
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        selectPromotionsTabIfRequested(intent)
    }

    override fun onResume() {
        super.onResume()
        updateMenuColors()
        refreshMenuItems()
        updateCategoryTabs()
        LauncherBadge.refresh(this)
        ensureBackgroundThread {
            if (!config.advertiserBackfillDone) {
                AdvertiserSenders.backfill(this)
                runOnUiThread { updateCategoryTabs() }
            }
        }
        // promotions that arrive from now on are "new"; the quiet notification only counts those
        config.promotionsSeenUntil = (System.currentTimeMillis() / MS_PER_SECOND).toInt()

        getOrCreateConversationsAdapter().apply {
            if (storedTextColor != getProperTextColor()) {
                updateTextColor(getProperTextColor())
            }

            if (storedFontSize != config.fontSize) {
                updateFontSize()
            }

            updateDrafts()
        }

        updateTextColors(binding.mainCoordinator)
        binding.searchHolder.setBackgroundColor(getProperBackgroundColor())

        val properPrimaryColor = getProperPrimaryColor()
        binding.noConversationsPlaceholder2.setTextColor(properPrimaryColor)
        binding.noConversationsPlaceholder2.underlineText()
        binding.conversationsFastscroller.updateColors(properPrimaryColor)
        binding.conversationsProgressBar.setIndicatorColor(properPrimaryColor)
        binding.conversationsProgressBar.trackColor = properPrimaryColor.adjustAlpha(LOWER_ALPHA)
        checkShortcut()
    }

    override fun onPause() {
        super.onPause()
        storeStateVariables()
    }

    override fun onDestroy() {
        super.onDestroy()
        bus?.unregister(this)
    }

    override fun onBackPressedCompat(): Boolean {
        return if (topBar.isSearchOpen) {
            topBar.closeSearch()
            true
        } else {
            appLockManager.lock()
            false
        }
    }

    private fun setupOptionsMenu() {
        topBar = MainTopBar(
            activity = this,
            views = binding,
            menuRes = R.menu.menu_main,
            onSearchText = { text ->
                if (text.isNotEmpty()) {
                    if (binding.searchHolder.alpha < 1f) {
                        binding.searchHolder.fadeIn()
                    }
                } else {
                    fadeOutSearch()
                }
                searchTextChanged(text)
            },
            onSearchClosed = { fadeOutSearch() },
            onMenuItem = { id ->
                when (id) {
                    R.id.show_archived -> launchArchivedConversations()
                    R.id.settings -> launchSettings()
                    R.id.about -> launchAbout()
                    else -> return@MainTopBar false
                }
                true
            },
            prepareMenu = { menu -> menu.findItem(R.id.show_archived)?.isVisible = config.isArchiveAvailable },
        )
        topBar.setup()
    }

    private fun refreshMenuItems() = Unit

    override fun onActivityResult(requestCode: Int, resultCode: Int, resultData: Intent?) {
        super.onActivityResult(requestCode, resultCode, resultData)
        if (requestCode == MAKE_DEFAULT_APP_REQUEST) {
            if (resultCode == RESULT_OK) {
                askPermissions()
            } else {
                finish()
            }
        }
    }

    private fun storeStateVariables() {
        storedTextColor = getProperTextColor()
        storedFontSize = config.fontSize
    }

    private fun updateMenuColors() {
        topBar.updateColors(getProperPrimaryColor(), getProperTextColor(), getProperBackgroundColor())
    }

    private fun loadMessages() {
        if (isQPlus()) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager!!.isRoleAvailable(RoleManager.ROLE_SMS)) {
                if (roleManager.isRoleHeld(RoleManager.ROLE_SMS)) {
                    askPermissions()
                } else {
                    val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
                    startActivityForResult(intent, MAKE_DEFAULT_APP_REQUEST)
                }
            } else {
                toast(org.fossify.commons.R.string.unknown_error_occurred)
                finish()
            }
        } else {
            if (Telephony.Sms.getDefaultSmsPackage(this) == packageName) {
                askPermissions()
            } else {
                val intent = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
                intent.putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, packageName)
                startActivityForResult(intent, MAKE_DEFAULT_APP_REQUEST)
            }
        }
    }

    // while SEND_SMS and READ_SMS permissions are mandatory, READ_CONTACTS is optional.
    // If we don't have it, we just won't be able to show the contact name in some cases
    private fun askPermissions() {
        handlePermission(PERMISSION_READ_SMS) {
            if (it) {
                handlePermission(PERMISSION_SEND_SMS) {
                    if (it) {
                        handlePermission(PERMISSION_READ_CONTACTS) {
                            handleNotificationPermission { granted ->
                                if (!granted) {
                                    PermissionRequiredDialog(
                                        activity = this,
                                        textId = org.fossify.commons.R.string.allow_notifications_incoming_messages,
                                        positiveActionCallback = { openNotificationSettings() })
                                }
                            }

                            initMessenger()
                            bus = EventBus.getDefault()
                            try {
                                bus!!.register(this)
                            } catch (_: Exception) {
                            }
                        }
                    } else {
                        finish()
                    }
                }
            } else {
                finish()
            }
        }
    }

    private fun initMessenger() {
        checkWhatsNewDialog()
        storeStateVariables()
        getCachedConversations()
        binding.noConversationsPlaceholder2.setOnClickListener {
            launchNewConversation()
        }

        binding.conversationsFab.setOnClickListener {
            launchNewConversation()
        }
    }

    private fun getCachedConversations() {
        ensureBackgroundThread {
            val conversations = try {
                conversationsDB.getNonArchived().toMutableList() as ArrayList<Conversation>
            } catch (_: Exception) {
                ArrayList()
            }

            val archived = try {
                conversationsDB.getAllArchived()
            } catch (_: Exception) {
                listOf()
            }

            runOnUiThread {
                setupConversations(conversations, cached = true)
                getNewConversations(
                    (conversations + archived).toMutableList() as ArrayList<Conversation>
                )
            }
            conversations.forEach {
                clearExpiredScheduledMessages(it.threadId)
            }
        }
    }

    private fun getNewConversations(cachedConversations: ArrayList<Conversation>) {
        val privateCursor = getMyContactsCursor(favoritesOnly = false, withPhoneNumbersOnly = true)
        ensureBackgroundThread {
            val privateContacts = MyContactsContentProvider.getSimpleContacts(this, privateCursor)
            var lastListPercent = -1
            // the percentage only shows on the first load; later launches are quick and stay silent
            val showPercent = config.appRunCount == 1 || config.messagesPreloadPending
            val conversations = getConversations(privateContacts = privateContacts) { done, total ->
                // listing the threads is the first LIST_SHARE percent of the whole loading
                val percent = if (total > 0) done * LIST_SHARE / total else 0
                if (showPercent && percent != lastListPercent) {
                    lastListPercent = percent
                    runOnUiThread { showPreloadProgress(percent) }
                }
            }

            conversations.forEach { clonedConversation ->
                val threadIds = cachedConversations.map { it.threadId }
                if (!threadIds.contains(clonedConversation.threadId)) {
                    conversationsDB.insertOrUpdate(clonedConversation)
                    cachedConversations.add(clonedConversation)
                }
            }

            cachedConversations.forEach { cachedConversation ->
                val threadId = cachedConversation.threadId

                val isTemporaryThread = cachedConversation.isScheduled
                val isConversationDeleted = !conversations.map { it.threadId }.contains(threadId)
                if (isConversationDeleted && !isTemporaryThread) {
                    conversationsDB.deleteThreadId(threadId)
                }

                val newConversation =
                    conversations.find { it.phoneNumber == cachedConversation.phoneNumber }
                if (isTemporaryThread && newConversation != null) {
                    // delete the original temporary thread and move any scheduled messages
                    // to the new thread
                    conversationsDB.deleteThreadId(threadId)
                    messagesDB.getScheduledThreadMessages(threadId)
                        .forEach { message ->
                            messagesDB.insertOrUpdate(
                                message.copy(threadId = newConversation.threadId)
                            )
                        }
                    insertOrUpdateConversation(newConversation, cachedConversation)
                }
            }

            cachedConversations.forEach { cachedConv ->
                val conv = conversations.find {
                    it.threadId == cachedConv.threadId && !Conversation.areContentsTheSame(
                        old = cachedConv, new = it
                    )
                }
                if (conv != null) {
                    // FIXME: Scheduled message date is being reset here. Conversations with
                    //  scheduled messages will have their original date.
                    insertOrUpdateConversation(conv)
                }
            }

            val allConversations = conversationsDB.getNonArchived() as ArrayList<Conversation>
            runOnUiThread {
                setupConversations(allConversations)
            }

            if (config.appRunCount == 1) {
                config.messagesPreloadPending = true
            }
            if (config.messagesPreloadPending) {
                preloadMessages(conversations.map { it.threadId })
            }
        }
    }

    private fun preloadMessages(threadIds: List<Long>) {
        if (threadIds.isEmpty()) {
            config.messagesPreloadPending = false
            return
        }

        var lastPercent = -1
        val failed = MessagesPreloader.run(this, threadIds) { done, total ->
            val percent = LIST_SHARE + done * (100 - LIST_SHARE) / total
            val changed = synchronized(this) {
                (percent != lastPercent).also { lastPercent = percent }
            }
            if (changed) {
                runOnUiThread { showPreloadProgress(percent) }
            }
        }
        // threads that failed are loaded lazily when opened, so one bad thread never blocks the rest
        if (failed < threadIds.size) {
            config.messagesPreloadPending = false
        }
        runOnUiThread { showPreloadProgress(null) }
    }

    private fun showPreloadProgress(percent: Int?) {
        val banner = binding.preloadBanner
        if (percent == null) {
            banner.beGone()
            return
        }
        val primary = getProperPrimaryColor()
        binding.conversationsProgressBar.hide()
        binding.preloadProgressBar.setIndicatorColor(primary)
        binding.preloadProgressBar.trackColor = primary.adjustAlpha(LOWER_ALPHA)
        binding.preloadProgressBar.setProgressCompat(percent, true)
        binding.preloadProgressText.text = getString(R.string.loading_messages_percent, percent)
        banner.beVisible()
        // the list is still being built: hide the empty-state texts so only the progress shows
        binding.noConversationsPlaceholder.beGone()
        binding.noConversationsPlaceholder2.beGone()
    }

    private fun getOrCreateConversationsAdapter(): ConversationsAdapter {
        var currAdapter = binding.conversationsList.adapter
        if (currAdapter == null) {
            hideKeyboard()
            currAdapter = ConversationsAdapter(
                activity = this,
                recyclerView = binding.conversationsList,
                onRefresh = { recategorize() },
                itemClick = { handleConversationClick(it) }
            )

            currAdapter.tabHooks = mainTabs.hooks
            binding.conversationsList.adapter = currAdapter
            tabSwipe.attach(binding.conversationsList)
            if (areSystemAnimationsEnabled) {
                binding.conversationsList.scheduleLayoutAnimation()
            }
        }
        return currAdapter as ConversationsAdapter
    }


    private fun setupConversations(
        conversations: ArrayList<Conversation>,
        cached: Boolean = false,
    ) {
        categorizedConversations = ConversationCategorizer.categorize(this, conversations)
        updateCategoryTabs()
        renderConversations(cached)
    }

    /** Shows the conversations of the selected tab. Called after loading and when the tab changes. */
    private fun renderConversations(cached: Boolean = false) {
        mainTabs.syncFilterIcons()
        promoNotice.update(
            selectedTab = mainTabs.view.selected(),
            hasPromo = categorizedConversations.any { it.category == SmsCategory.PROMO },
            categoriesOn = config.categoriesEnabled,
            primary = getProperPrimaryColor(),
            text = getProperTextColor()
        )
        val sortedConversations = TabSortFilter.apply(this, mainTabs.listKey(), mainTabs.visibleConversations())

        if (cached && config.appRunCount == 1) {
            // there are no cached conversations on the first run so we show the
            // loading placeholder and progress until we are done loading from telephony
            showOrHideProgress(categorizedConversations.isEmpty())
        } else {
            showOrHideProgress(false)
            showOrHidePlaceholder(sortedConversations.isEmpty())
        }

        try {
            getOrCreateConversationsAdapter().apply {
                updateConversations(sortedConversations) {
                    if (!cached) {
                        showOrHidePlaceholder(currentList.isEmpty())
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun updateCategoryTabs() {
        mainTabs.view.isVisible = config.categoriesEnabled
        mainTabs.view.updateColors(getProperPrimaryColor(), getProperTextColor())
        mainTabs.refreshCounts()
        updateOtpBanner()
    }

    /** Offers the newest unread one-time code at the top, whichever tab is open. */
    private fun updateOtpBanner() {
        val candidates = if (config.categoriesEnabled) {
            ConversationCategorizer.otpCandidates(this, categorizedConversations, System.currentTimeMillis())
        } else {
            emptyList()
        }
        otpBanner.update(candidates, getProperPrimaryColor(), getProperTextColor())
    }

    private fun selectPromotionsTabIfRequested(intent: Intent?) {
        if (intent?.getBooleanExtra(OPEN_PROMOTIONS_TAB, false) == true) {
            mainTabs.view.select(TabsModel.PROMO)
            intent.removeExtra(OPEN_PROMOTIONS_TAB)
        }
    }

    private fun showOrHideProgress(show: Boolean) {
        if (show) {
            binding.conversationsProgressBar.isIndeterminate = true
            binding.conversationsProgressBar.show()
            binding.noConversationsPlaceholder.beVisible()
            binding.noConversationsPlaceholder.text = getString(R.string.loading_messages)
        } else {
            binding.conversationsProgressBar.hide()
            binding.noConversationsPlaceholder.beGone()
        }
    }

    private fun showOrHidePlaceholder(show: Boolean) {
        binding.conversationsFastscroller.beGoneIf(show)
        binding.noConversationsPlaceholder.beVisibleIf(show)
        binding.noConversationsPlaceholder.text = mainTabs.placeholderText(getString(R.string.no_conversations_found))
        binding.noConversationsPlaceholder2.beVisibleIf(show)
    }

    private fun fadeOutSearch() {
        binding.searchHolder.animate()
            .alpha(0f)
            .setDuration(SHORT_ANIMATION_DURATION)
            .withEndAction {
                binding.searchHolder.beGone()
                searchTextChanged("", true)
            }.start()
    }

    /** Sorts the conversations into tabs again, e.g. after the user moved a sender to another tab. */
    private fun recategorize() {
        categorizedConversations = ConversationCategorizer.categorize(this, categorizedConversations)
        updateCategoryTabs()
        renderConversations()
    }

    private fun handleConversationClick(any: Any) {
        Intent(this, ThreadActivity::class.java).apply {
            val conversation = any as Conversation
            putExtra(THREAD_ID, conversation.threadId)
            putExtra(THREAD_TITLE, conversation.title)
            startActivity(this)
        }
    }

    private fun launchNewConversation() {
        hideKeyboard()
        Intent(this, NewConversationActivity::class.java).apply {
            startActivity(this)
        }
    }

    @SuppressLint("NewApi")
    private fun checkShortcut() {
        val appIconColor = config.appIconColor
        if (config.lastHandledShortcutColor != appIconColor) {
            val newConversation = getCreateNewContactShortcut(appIconColor)

            val manager = getSystemService(ShortcutManager::class.java)
            try {
                manager.dynamicShortcuts = listOf(newConversation)
                config.lastHandledShortcutColor = appIconColor
            } catch (_: Exception) {
            }
        }
    }

    @SuppressLint("NewApi")
    private fun getCreateNewContactShortcut(appIconColor: Int): ShortcutInfo {
        val newEvent = getString(R.string.new_conversation)
        val drawable =
            AppCompatResources.getDrawable(this, org.fossify.commons.R.drawable.shortcut_plus)

        (drawable as LayerDrawable).findDrawableByLayerId(
            org.fossify.commons.R.id.shortcut_plus_background
        ).applyColorFilter(appIconColor)

        val bmp = drawable.convertToBitmap()

        val intent = Intent(this, NewConversationActivity::class.java)
        intent.action = Intent.ACTION_VIEW
        return ShortcutInfo.Builder(this, "new_conversation")
            .setShortLabel(newEvent)
            .setLongLabel(newEvent)
            .setIcon(Icon.createWithBitmap(bmp))
            .setIntent(intent)
            .setRank(0)
            .build()
    }

    private fun searchTextChanged(text: String, forceUpdate: Boolean = false) {
        if (!topBar.isSearchOpen && !forceUpdate) {
            return
        }

        lastSearchedText = text
        binding.searchPlaceholder2.beGoneIf(text.length >= 2)
        if (text.length >= 2) {
            ensureBackgroundThread {
                // Wait for a pause in typing so a fast typist does not trigger a full scan per key.
                Thread.sleep(SEARCH_DEBOUNCE_MS)
                if (text != lastSearchedText) return@ensureBackgroundThread
                val messages = SearchMatcher.messages(messagesDB, text)
                val conversations = SearchMatcher.conversations(conversationsDB, text)
                if (text == lastSearchedText) {
                    showSearchResults(messages, conversations, text)
                }
            }
        } else {
            binding.searchPlaceholder.beVisible()
            binding.searchResultsList.beGone()
        }
    }

    private fun showSearchResults(
        messages: List<Message>,
        conversations: List<Conversation>,
        searchedText: String,
    ) {
        val searchResults = ArrayList<SearchResult>()
        conversations.forEach { conversation ->
            val date = (conversation.date * 1000L).formatDateOrTimeLocalized(
                context = this,
                hideTimeOnOtherDays = true,
                showCurrentYear = true
            )

            val searchResult = SearchResult(
                messageId = -1,
                title = conversation.title,
                snippet = conversation.phoneNumber,
                date = date,
                threadId = conversation.threadId,
                photoUri = conversation.photoUri
            )
            searchResults.add(searchResult)
        }

        messages.sortedByDescending { it.id }.forEach { message ->
            var recipient = message.senderName
            if (recipient.isEmpty() && message.participants.isNotEmpty()) {
                val participantNames = message.participants.map { it.name }
                recipient = TextUtils.join(", ", participantNames)
            }

            val date = (message.date * 1000L).formatDateOrTimeLocalized(
                context = this,
                hideTimeOnOtherDays = true,
                showCurrentYear = true
            )

            val searchResult = SearchResult(
                messageId = message.id,
                title = recipient,
                snippet = message.body,
                date = date,
                threadId = message.threadId,
                photoUri = message.senderPhotoUri
            )
            searchResults.add(searchResult)
        }

        runOnUiThread {
            binding.searchResultsList.beVisibleIf(searchResults.isNotEmpty())
            binding.searchPlaceholder.beVisibleIf(searchResults.isEmpty())

            val currAdapter = binding.searchResultsList.adapter
            if (currAdapter == null) {
                SearchResultsAdapter(this, searchResults, binding.searchResultsList, searchedText) {
                    hideKeyboard()
                    Intent(this, ThreadActivity::class.java).apply {
                        putExtra(THREAD_ID, (it as SearchResult).threadId)
                        putExtra(THREAD_TITLE, it.title)
                        putExtra(SEARCHED_MESSAGE_ID, it.messageId)
                        startActivity(this)
                    }
                }.apply {
                    binding.searchResultsList.adapter = this
                }
            } else {
                (currAdapter as SearchResultsAdapter).updateItems(searchResults, searchedText)
            }
        }
    }

    private fun launchArchivedConversations() {
        hideKeyboard()
        startActivity(Intent(applicationContext, ArchivedConversationsActivity::class.java))
    }

    private fun launchSettings() {
        hideKeyboard()
        startActivity(Intent(applicationContext, SettingsActivity::class.java))
    }

    private fun launchAbout() {
        hideKeyboard()
        startActivity(Intent(applicationContext, AboutActivity::class.java))
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun refreshConversations(@Suppress("unused") event: Events.RefreshConversations) {
        initMessenger()
    }

    private fun checkWhatsNewDialog() {
        arrayListOf<Release>().apply {
            checkWhatsNew(this, BuildConfig.VERSION_CODE)
        }
    }
}
