package org.fossify.messages.helpers

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.appcompat.content.res.AppCompatResources
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.notificationManager
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.R
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.adapters.ConversationsAdapter
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.markThreadMessagesRead
import org.fossify.messages.extensions.markThreadMessagesUnread
import org.fossify.messages.extensions.updateConversationArchivedStatus
import org.fossify.messages.models.Conversation

/**
 * Swipe a conversation to the right to archive it, to the left to mark it read or unread. Neither deletes anything,
 * so a slip of the finger costs nothing; deleting stays behind long-press and a confirmation.
 */
class ConversationSwipe(
    private val activity: SimpleActivity,
    private val isSelecting: () -> Boolean,
    private val onArchive: (position: Int) -> Unit,
    private val onToggleRead: (position: Int) -> Unit,
) : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = activity.resources.displayMetrics.density

    override fun onMove(
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        target: RecyclerView.ViewHolder,
    ) = false

    override fun getSwipeDirs(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder): Int {
        return when {
            isSelecting() -> 0
            activity.config.isArchiveAvailable -> ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
            else -> ItemTouchHelper.LEFT
        }
    }

    override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
        val position = viewHolder.bindingAdapterPosition
        if (position == RecyclerView.NO_POSITION) return
        if (direction == ItemTouchHelper.RIGHT) onArchive(position) else onToggleRead(position)
    }

    override fun getSwipeThreshold(viewHolder: RecyclerView.ViewHolder) = SWIPE_THRESHOLD

    override fun onChildDraw(
        canvas: Canvas,
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        dX: Float,
        dY: Float,
        actionState: Int,
        isCurrentlyActive: Boolean,
    ) {
        val view = viewHolder.itemView
        if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX != 0f) {
            val toRight = dX > 0
            paint.color = if (toRight) activity.getProperPrimaryColor() else SLATE
            val top = view.top.toFloat()
            val bottom = view.bottom.toFloat()
            if (toRight) {
                canvas.drawRect(view.left.toFloat(), top, view.left + dX, bottom, paint)
            } else {
                canvas.drawRect(view.right + dX, top, view.right.toFloat(), bottom, paint)
            }
            drawIcon(canvas, viewHolder, toRight)

            // the row itself is transparent, so give it the screen colour while it slides
            paint.color = activity.getProperBackgroundColor()
            canvas.drawRect(view.left + dX, top, view.right + dX, bottom, paint)
        }
        super.onChildDraw(canvas, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
    }

    private fun drawIcon(canvas: Canvas, viewHolder: RecyclerView.ViewHolder, toRight: Boolean) {
        val view = viewHolder.itemView
        val icon = AppCompatResources.getDrawable(
            activity, if (toRight) R.drawable.ic_archive_vector else R.drawable.ic_check_double_vector
        )?.mutate() ?: return
        icon.setTint(Color.WHITE)
        val size = (ICON_SIZE_DP * density).toInt()
        val margin = (ICON_MARGIN_DP * density).toInt()
        val top = view.top + (view.height - size) / 2
        val left = if (toRight) view.left + margin else view.right - margin - size
        icon.setBounds(left, top, left + size, top + size)
        icon.draw(canvas)
    }

    companion object {
        /** Wires swipe-to-archive and swipe-to-toggle-read onto the main conversation list. */
        fun attach(activity: SimpleActivity, list: RecyclerView, adapter: ConversationsAdapter) {
            val swipe = ConversationSwipe(
                activity = activity,
                isSelecting = { adapter.isSelecting() },
                onArchive = { position -> adapter.conversationAt(position)?.let { archive(activity, it) } },
                onToggleRead = { position ->
                    adapter.conversationAt(position)?.let { toggleRead(activity, it) }
                    adapter.notifyItemChanged(position)
                }
            )
            ItemTouchHelper(swipe).attachToRecyclerView(list)
        }

        private fun archive(activity: SimpleActivity, conversation: Conversation) {
            ensureBackgroundThread {
                activity.updateConversationArchivedStatus(conversation.threadId, true)
                activity.notificationManager.cancel(conversation.threadId.hashCode())
                activity.runOnUiThread {
                    refreshConversations()
                    val root = activity.findViewById<android.view.View>(android.R.id.content)
                    Snackbar.make(root, R.string.conversation_archived, Snackbar.LENGTH_LONG)
                        .setAction(R.string.undo) {
                            ensureBackgroundThread {
                                activity.updateConversationArchivedStatus(conversation.threadId, false)
                                refreshConversations()
                            }
                        }
                        .show()
                }
            }
        }

        private fun toggleRead(activity: SimpleActivity, conversation: Conversation) {
            val wasRead = conversation.read
            setRead(activity, conversation.threadId, read = !wasRead)
            activity.runOnUiThread {
                val root = activity.findViewById<android.view.View>(android.R.id.content)
                val message = if (wasRead) R.string.marked_unread else R.string.marked_read
                Snackbar.make(root, message, Snackbar.LENGTH_LONG)
                    .setAction(R.string.undo) { setRead(activity, conversation.threadId, read = wasRead) }
                    .show()
            }
        }

        private fun setRead(activity: SimpleActivity, threadId: Long, read: Boolean) {
            ensureBackgroundThread {
                if (read) activity.markThreadMessagesRead(threadId) else activity.markThreadMessagesUnread(threadId)
                refreshConversations()
            }
        }

        private const val SWIPE_THRESHOLD = 0.4f
        private const val ICON_SIZE_DP = 24
        private const val ICON_MARGIN_DP = 24
        private val SLATE = Color.parseColor("#546E7A")
    }
}
