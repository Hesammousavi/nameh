package org.fossify.messages.models

import androidx.room.ColumnInfo

/** How many unread received messages one thread holds. */
data class ThreadUnreadCount(
    @ColumnInfo(name = "thread_id") val threadId: Long,
    @ColumnInfo(name = "unread") val unread: Int,
)
