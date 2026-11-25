package org.fossify.messages.models

import androidx.room.ColumnInfo

/** Just the id and text of a message: enough to search without loading attachments and participants. */
data class MessageBodyRow(
    @ColumnInfo(name = "id") val id: Long,
    @ColumnInfo(name = "body") val body: String,
)
