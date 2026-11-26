package org.fossify.messages.helpers

import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.View
import android.widget.PopupMenu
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

    fun updateColors(primary: Int, text: Int) {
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

    private fun showMenu() {
        PopupMenu(activity, views.mainMoreButton).apply {
            menuInflater.inflate(menuRes, menu)
            prepareMenu(menu)
            setOnMenuItemClickListener { onMenuItem(it.itemId) }
            show()
        }
    }

    private companion object {
        const val RGB_MASK = 0x00FFFFFF
        const val HINT_ALPHA = 0x99000000.toInt()
        const val HIGHLIGHT_ALPHA = 0x55000000
    }
}
