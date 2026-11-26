package org.fossify.messages.helpers

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import androidx.core.content.ContextCompat
import org.fossify.messages.R

/**
 * The picture shown for a contact without a photo: a person silhouette on a colored circle, like Google Messages,
 * instead of the first letter of the name. The color is picked from the name so a contact keeps its color.
 */
object DefaultAvatar {
    private const val SILHOUETTE_INSET = 0.22f
    private val palette = intArrayOf(
        0xFF0B8A85.toInt(), 0xFF3F7FD1.toInt(), 0xFF8E6BC9.toInt(), 0xFFC2628B.toInt(),
        0xFFD97B3A.toInt(), 0xFF5E9B4A.toInt(), 0xFF4F8FA6.toInt(), 0xFF8A7A5C.toInt(),
    )

    fun drawable(context: Context, name: String): Drawable {
        val circle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(palette[Math.floorMod(name.hashCode(), palette.size)])
        }
        val person = ContextCompat.getDrawable(context, R.drawable.ic_nameh_person)!!.mutate()
        return LayerDrawable(arrayOf(circle, InsetDrawable(person, SILHOUETTE_INSET)))
    }
}
