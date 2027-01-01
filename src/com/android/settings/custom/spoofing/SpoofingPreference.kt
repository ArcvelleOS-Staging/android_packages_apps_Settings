// SPDX-License-Identifier: Apache-2.0
package com.android.settings.custom.spoofing

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import kotlin.math.roundToInt

/** Keep the SettingsLib row, including its grouped outline, ripple and focus handling. */
class SpoofingPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : Preference(context, attrs) {
    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        (holder.findViewById(android.R.id.title) as? TextView)?.apply {
            setSingleLine(false)
            maxLines = Int.MAX_VALUE
        }
        (holder.findViewById(android.R.id.summary) as? TextView)?.maxLines = Int.MAX_VALUE
        val glyph = holder.findViewById(android.R.id.icon) as? ImageView ?: return
        if (icon == null) {
            glyph.background = null
            glyph.clearColorFilter()
            glyph.setPadding(0, 0, 0, 0)
            return
        }

        val resources = glyph.resources
        val density = resources.displayMetrics.density
        val dark = resources.configuration.isNightModeActive
        val destination = widgetLayoutResource != 0
        val backgroundColor = when {
            destination && dark -> android.R.color.system_primary_container_dark
            destination -> android.R.color.system_primary_container_light
            dark -> android.R.color.system_secondary_container_dark
            else -> android.R.color.system_secondary_container_light
        }
        val foregroundColor = when {
            destination && dark -> android.R.color.system_on_primary_container_dark
            destination -> android.R.color.system_on_primary_container_light
            dark -> android.R.color.system_on_secondary_container_dark
            else -> android.R.color.system_on_secondary_container_light
        }
        val size = ((if (destination) 40 else 36) * density).roundToInt()
        val inset = (size - (22 * density).roundToInt()) / 2
        glyph.layoutParams = glyph.layoutParams.apply {
            width = size
            height = size
        }
        glyph.background = GradientDrawable().apply {
            cornerRadius = (if (destination) 16f else 18f) * density
            setColor(glyph.context.getColor(backgroundColor))
        }
        glyph.setPadding(inset, inset, inset, inset)
        glyph.setColorFilter(glyph.context.getColor(foregroundColor))
        glyph.alpha = if (isEnabled || !isSelectable) 1f else 0.38f
    }
}
