package org.fossify.messages.helpers

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.messages.R
import org.fossify.messages.activities.SettingsActivity
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.databinding.ItemDetailsRowBinding

/**
 * Settings are grouped: the first screen lists the groups, and each group opens the same screen showing only the
 * settings that carry its tag (set in activity_settings.xml).
 */
object SettingsSections {
    const val EXTRA_SECTION = "settings_section"
    private const val MUTED_ALPHA = 0.65f

    enum class Section(val tag: String, @StringRes val title: Int, @DrawableRes val icon: Int) {
        APPEARANCE("appearance", R.string.settings_group_appearance, R.drawable.ic_image_vector),
        ORGANIZE("organize", R.string.settings_group_organize, R.drawable.ic_nameh_tag),
        NOTIFICATIONS("notifications", R.string.settings_group_notifications, R.drawable.ic_nameh_bell),
        SENDING("sending", R.string.settings_group_sending, R.drawable.ic_send_vector),
        STORAGE("storage", R.string.settings_group_storage, R.drawable.ic_archive_vector),
        SECURITY("security", R.string.settings_group_security, R.drawable.ic_nameh_block),
        BACKUP("backup", R.string.settings_group_backup, R.drawable.ic_document_vector),
    }

    fun find(tag: String?): Section? = Section.values().firstOrNull { it.tag == tag }

    /**
     * Shows the list of groups when [current] is null, otherwise only the settings of that group. Settings keep the
     * visibility their own setup code gave them; this only hides the ones that belong elsewhere.
     */
    fun apply(activity: SimpleActivity, holder: LinearLayout, home: LinearLayout, current: Section?) {
        if (current == null) buildHome(activity, home)
        for (index in 0 until holder.childCount) {
            val child = holder.getChildAt(index)
            when {
                child === home -> home.visibility = if (current == null) View.VISIBLE else View.GONE
                current == null || child.tag != current.tag -> child.beGone()
            }
        }
    }

    private fun buildHome(activity: SimpleActivity, home: LinearLayout) {
        home.removeAllViews()
        val primary = activity.getProperPrimaryColor()
        val text = activity.getProperTextColor()
        Section.values().forEach { section ->
            val row = ItemDetailsRowBinding.inflate(LayoutInflater.from(activity), home, true)
            row.rowIcon.setImageResource(section.icon)
            row.rowIcon.applyColorFilter(primary)
            row.rowTitle.setText(section.title)
            row.rowTitle.setTextColor(text)
            row.rowChevron.applyColorFilter(text.adjustAlpha(MUTED_ALPHA))
            row.root.setOnClickListener {
                activity.startActivity(
                    Intent(activity, SettingsActivity::class.java).putExtra(EXTRA_SECTION, section.tag)
                )
            }
        }
    }
}
