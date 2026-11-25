package org.fossify.messages.helpers

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.conversationsDB
import org.fossify.messages.models.Conversation
import java.util.Locale

/**
 * Brand names for automated senders ("9830…" shows as "Bank X"), loaded from assets/senders.json.
 * The file is community-maintained: one entry per sender id, matched with the same key as sender overrides.
 */
object SenderDirectory {
    private const val ASSET_NAME = "senders.json"

    @Serializable
    data class Entry(val id: String, val name: String, val en: String? = null)

    @Serializable
    data class Data(val version: Int = 0, val senders: List<Entry> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var entries: Map<String, Entry> = emptyMap()

    @Volatile
    var version: Int = 0
        private set

    /** Loads the bundled file once. Safe to call again; a missing or broken file leaves the directory empty. */
    fun init(context: Context) {
        val data = runCatching {
            context.applicationContext.assets.open(ASSET_NAME).use { parse(it.readBytes().decodeToString()) }
        }.getOrDefault(Data())
        install(data)
    }

    fun parse(text: String): Data = json.decodeFromString(Data.serializer(), text)

    /** Replaces the loaded data. Public so tests can use it without Android. */
    fun install(data: Data) {
        entries = data.senders.associateBy { senderKey(it.id) }
        version = data.version
    }

    /**
     * Stored conversation titles are cached in the database, so a new senders.json would not show until each
     * conversation is rewritten. Runs once per directory version, on a background thread. Conversations the user
     * renamed and group threads are left alone.
     */
    fun refreshStoredTitlesIfNeeded(context: Context) {
        val config = context.config
        if (version == 0 || config.senderDirectoryVersion == version) return
        MessagingCache.namePhoto.evictAll()
        val db = context.conversationsDB
        (db.getNonArchived() + db.getAllArchived()).forEach { conversation ->
            val brand = brandTitleFor(conversation) ?: return@forEach
            db.insertOrUpdate(conversation.copy(title = brand))
        }
        config.senderDirectoryVersion = version
    }

    private fun brandTitleFor(conversation: Conversation): String? {
        if (conversation.usesCustomTitle || conversation.isGroupConversation) return null
        return nameFor(conversation.phoneNumber)?.takeIf { it != conversation.title }
    }

    /** True when [address] is a listed brand. Such a sender is automated, never "a contact". */
    fun contains(address: String): Boolean = entries.containsKey(senderKey(address))

    /** The brand name to show for [address], or null. [language] picks the Latin name outside Persian. */
    fun nameFor(address: String, language: String = Locale.getDefault().language): String? {
        val entry = entries[senderKey(address)] ?: return null
        return if (language == "fa") entry.name else entry.en?.takeIf { it.isNotBlank() } ?: entry.name
    }
}
