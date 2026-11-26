package org.fossify.messages.helpers

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.messages.R
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.classifier.TabDef
import org.fossify.messages.classifier.TabsEdit
import org.fossify.messages.classifier.TabsModel
import org.fossify.messages.databinding.DialogTabReorderBinding
import org.fossify.messages.databinding.ItemTabReorderBinding
import org.fossify.messages.extensions.config

/**
 * The list of tabs for rearranging: drag the handle (or hold a row) to move a tab, tap the cross to delete a tab the
 * user made. Every change is saved at once; [onClosed] runs when the list is closed so the tabs can be rebuilt.
 */
class TabReorderDialog(private val activity: SimpleActivity, private val onClosed: () -> Unit) {
    private val config = activity.config
    private val tabs = TabsStore.get(config).tabs.toMutableList()
    private lateinit var touchHelper: ItemTouchHelper
    private lateinit var adapter: RowAdapter

    fun show() {
        val binding = DialogTabReorderBinding.inflate(activity.layoutInflater)
        adapter = RowAdapter()
        binding.reorderList.layoutManager = LinearLayoutManager(activity)
        binding.reorderList.adapter = adapter
        touchHelper = ItemTouchHelper(DragCallback())
        touchHelper.attachToRecyclerView(binding.reorderList)
        activity.getAlertDialogBuilder()
            .setPositiveButton(org.fossify.commons.R.string.ok, null)
            .apply {
                activity.setupDialogStuff(binding.root, this, R.string.tab_reorder) { dialog ->
                    dialog.setOnDismissListener { onClosed() }
                }
            }
    }

    private fun save() {
        TabsStore.update(config) { TabsEdit.reorder(it, tabs.map { tab -> tab.id }) }
    }

    private fun askDelete(position: Int) {
        val tab = tabs.getOrNull(position) ?: return
        val name = TabTitles.of(activity, tab)
        ConfirmationDialog(activity, activity.getString(R.string.tab_delete_confirm, name)) {
            TabsStore.update(config) { TabsEdit.delete(it, tab.id) }
            val index = tabs.indexOfFirst { it.id == tab.id }
            if (index >= 0) {
                tabs.removeAt(index)
                adapter.notifyItemRemoved(index)
            }
        }
    }

    private inner class DragCallback : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
        override fun onMove(list: RecyclerView, from: RecyclerView.ViewHolder, to: RecyclerView.ViewHolder): Boolean {
            val a = from.bindingAdapterPosition
            val b = to.bindingAdapterPosition
            tabs.add(b, tabs.removeAt(a))
            adapter.notifyItemMoved(a, b)
            return true
        }

        override fun onSwiped(holder: RecyclerView.ViewHolder, direction: Int) = Unit

        override fun clearView(list: RecyclerView, holder: RecyclerView.ViewHolder) {
            super.clearView(list, holder)
            save()
        }
    }

    private inner class RowAdapter : RecyclerView.Adapter<RowHolder>() {
        override fun getItemCount() = tabs.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowHolder {
            return RowHolder(ItemTabReorderBinding.inflate(activity.layoutInflater, parent, false))
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onBindViewHolder(holder: RowHolder, position: Int) {
            val tab = tabs[position]
            val color = activity.getProperTextColor()
            holder.views.reorderTitle.text = TabTitles.of(activity, tab)
            holder.views.reorderTitle.setTextColor(color)
            holder.views.reorderHandle.setColorFilter(color.adjustAlpha(HANDLE_ALPHA))
            holder.views.reorderHandle.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) touchHelper.startDrag(holder)
                false
            }
            val deletable = TabsModel.canDelete(tab.id)
            holder.views.reorderClose.setColorFilter(color)
            holder.views.reorderClose.alpha = if (deletable) 1f else 0f
            holder.views.reorderClose.isEnabled = deletable
            holder.views.reorderClose.setOnClickListener { askDelete(holder.bindingAdapterPosition) }
        }
    }

    private class RowHolder(val views: ItemTabReorderBinding) : RecyclerView.ViewHolder(views.root)

    private companion object {
        const val HANDLE_ALPHA = 0.6f
    }
}
