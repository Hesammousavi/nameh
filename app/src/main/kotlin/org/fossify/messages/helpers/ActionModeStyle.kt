package org.fossify.messages.helpers

import android.app.Activity
import android.graphics.Color
import android.view.ActionMode
import android.view.View
import android.widget.ImageView
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.messages.R

/**
 * Keeps the selection bar readable. It is drawn in the brand colour (see Nameh.ActionMode), so its buttons and the
 * status bar icons above it must be light while it is open, and go back to match the screen when it closes.
 */
object ActionModeStyle {
    private const val LIGHT_BACKGROUND_LUMINANCE = 0.5

    fun onCreated(activity: Activity, mode: ActionMode?) {
        activity.findViewById<View>(androidx.appcompat.R.id.action_mode_bar)
            ?.setBackgroundColor(activity.getColor(R.color.color_primary_dark))
        // the close button is created after this callback returns, so tint it on the next frame
        activity.window.decorView.post {
            activity.findViewById<ImageView>(androidx.appcompat.R.id.action_mode_close_button)
                ?.setColorFilter(Color.WHITE)
        }
        MenuIcons.show(mode?.menu)
        mode?.menu?.let { menu ->
            for (index in 0 until menu.size()) {
                menu.getItem(index).icon?.mutate()?.setTint(Color.WHITE)
            }
        }
        setLightStatusBarIcons(activity, light = false)
    }

    fun onDestroyed(activity: Activity) {
        val luminance = ColorUtils.calculateLuminance(activity.getProperBackgroundColor())
        setLightStatusBarIcons(activity, light = luminance > LIGHT_BACKGROUND_LUMINANCE)
    }

    private fun setLightStatusBarIcons(activity: Activity, light: Boolean) {
        val window = activity.window
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = light
    }
}
