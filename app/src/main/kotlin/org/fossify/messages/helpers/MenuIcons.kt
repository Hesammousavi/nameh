package org.fossify.messages.helpers

import android.annotation.SuppressLint
import android.content.Context
import android.view.Menu
import androidx.appcompat.view.menu.MenuBuilder
import androidx.appcompat.view.menu.MenuItemImpl
import org.fossify.commons.extensions.getProperTextColor

/** Lets the icons of items in an overflow ("...") menu show, which Android hides unless asked. */
object MenuIcons {
    private const val WRAPPED_FIELD = "mWrappedObject"

    /**
     * Shows the icons of the overflow items. Pass [context] for a selection bar: its buttons sit on the colored bar
     * and stay white, while the overflow list is drawn on the light popup, so those icons get the text color.
     */
    @SuppressLint("RestrictedApi")
    fun show(menu: Menu?, context: Context? = null) {
        val real = realMenu(menu) ?: return
        real.setOptionalIconsVisible(true)
        if (context != null) tintOverflow(real, context)
    }

    @SuppressLint("RestrictedApi")
    private fun tintOverflow(menu: MenuBuilder, context: Context) {
        val color = context.getProperTextColor()
        for (index in 0 until menu.size()) {
            val item = menu.getItem(index) as? MenuItemImpl ?: continue
            if (!item.requiresActionButton()) item.icon?.mutate()?.setTint(color)
        }
    }

    /** The selection bar hands out a wrapper around the real menu; this finds what it wraps. */
    private fun realMenu(menu: Menu?): MenuBuilder? {
        if (menu is MenuBuilder) return menu
        if (menu == null) return null
        return runCatching {
            var type: Class<*>? = menu.javaClass
            while (type != null) {
                val field = type.declaredFields.firstOrNull { it.name == WRAPPED_FIELD }
                if (field != null) {
                    field.isAccessible = true
                    return@runCatching realMenu(field.get(menu) as? Menu)
                }
                type = type.superclass
            }
            null
        }.getOrNull()
    }
}
