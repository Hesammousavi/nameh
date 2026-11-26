package org.fossify.messages.helpers

import android.content.Context
import androidx.annotation.DrawableRes
import org.fossify.messages.R
import org.fossify.messages.classifier.TabDef
import org.fossify.messages.classifier.TabsModel

/** What a tab is called (the name the user gave it, or the built-in name) and which icon stands for it. */
object TabTitles {
    @DrawableRes
    fun iconOf(id: String): Int = when (id) {
        TabsModel.PERSONAL -> R.drawable.ic_nameh_person
        TabsModel.SERVICE -> R.drawable.ic_nameh_bell
        TabsModel.PROMO -> R.drawable.ic_nameh_tag
        else -> R.drawable.ic_nameh_folder
    }

    fun of(context: Context, def: TabDef): String {
        def.title?.let { return it }
        return context.getString(
            when (def.id) {
                TabsModel.SERVICE -> R.string.tab_service
                TabsModel.PROMO -> R.string.tab_promotions
                TabsModel.ALL -> R.string.tab_all
                else -> R.string.tab_personal
            }
        )
    }
}
