package org.fossify.messages.helpers

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ListPopupWindow
import android.widget.PopupMenu
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.showKeyboard
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.databinding.ActivityMainBinding

/**
 * The bar at the top of the main screen: the app mark and name on one side, search and the overflow menu on the
 * other (sides follow the language). Search opens in place of the title and closes with the back arrow.
 */
class MainTopBar(
    private val activity: SimpleActivity,
    private val views: ActivityMainBinding,
    private val menuRes: Int,
    private val onSearchText: (String) -> Unit,
    private val onSearchClosed: () -> Unit,
    private val onMenuItem: (Int) -> Boolean,
    private val prepareMenu: (Menu) -> Unit,
) {
    var isSearchOpen = false
        private set

    private var textColor = Color.BLACK
    private var backgroundColor = Color.WHITE

    fun setup() {
        ViewCompat.setOnApplyWindowInsetsListener(views.mainAppBar) { bar, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            bar.setPadding(bar.paddingLeft, top, bar.paddingRight, bar.paddingBottom)
            insets
        }
        views.mainSearchButton.setOnClickListener { openSearch() }
        views.mainMoreButton.setOnClickListener { showMenu() }
        views.mainSearchBack.setOnClickListener { closeSearch() }
        views.mainSearchClear.setOnClickListener { views.mainSearchInput.setText("") }
        views.mainSearchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun afterTextChanged(s: Editable?) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                views.mainSearchClear.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
                if (isSearchOpen) onSearchText(s?.toString().orEmpty())
            }
        })
    }

    fun closeSearch() {
        if (!isSearchOpen) return
        isSearchOpen = false
        views.mainSearchInput.setText("")
        activity.hideKeyboard()
        views.mainSearchBar.visibility = View.GONE
        views.mainHeader.visibility = View.VISIBLE
        onSearchClosed()
    }

    fun updateColors(primary: Int, text: Int, background: Int) {
        textColor = text
        backgroundColor = background
        views.mainAppBar.setBackgroundColor(background)
        views.mainTitle.setTextColor(text)
        views.mainSearchInput.setTextColor(text)
        views.mainSearchInput.setHintTextColor(text and RGB_MASK or HINT_ALPHA)
        listOf(views.mainSearchButton, views.mainMoreButton, views.mainSearchBack, views.mainSearchClear)
            .forEach { it.applyColorFilter(text) }
        views.mainSearchInput.highlightColor = primary and RGB_MASK or HIGHLIGHT_ALPHA
    }

    private fun openSearch() {
        isSearchOpen = true
        views.mainHeader.visibility = View.GONE
        views.mainSearchBar.visibility = View.VISIBLE
        views.mainSearchInput.requestFocus()
        activity.showKeyboard(views.mainSearchInput)
    }

    /** Drawn by hand so the rows follow the app's own colors, light or dark, instead of the system popup style. */
    private fun showMenu() {
        val source = PopupMenu(activity, views.mainMoreButton)
        source.menuInflater.inflate(menuRes, source.menu)
        prepareMenu(source.menu)
        val items = (0 until source.menu.size()).map { source.menu.getItem(it) }.filter { it.isVisible }
        val density = activity.resources.displayMetrics.density
        val popup = ListPopupWindow(activity)
        popup.anchorView = views.mainMoreButton
        popup.width = (MENU_WIDTH_DP * density).toInt()
        popup.isModal = true
        popup.setBackgroundDrawable(
            GradientDrawable().apply {
                setColor(backgroundColor)
                cornerRadius = MENU_RADIUS_DP * density
            }
        )
        popup.setAdapter(object : ArrayAdapter<MenuItem>(activity, 0, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = (convertView as? TextView) ?: TextView(activity).apply {
                    val pad = (ROW_PADDING_DP * density).toInt()
                    setPadding(pad, pad, pad, pad)
                    textSize = ROW_TEXT_SP
                }
                val item = getItem(position)
                MenuRows.bind(row, item?.title, item?.icon, textColor)
                return row
            }
        })
        popup.setOnItemClickListener { _, _, position, _ ->
            popup.dismiss()
            onMenuItem(items[position].itemId)
        }
        popup.show()
    }

    private companion object {
        const val MENU_WIDTH_DP = 280
        const val MENU_RADIUS_DP = 12f
        const val ROW_PADDING_DP = 16
        const val ROW_TEXT_SP = 16f
        const val RGB_MASK = 0x00FFFFFF
        const val HINT_ALPHA = 0x99000000.toInt()
        const val HIGHLIGHT_ALPHA = 0x55000000
    }
}
