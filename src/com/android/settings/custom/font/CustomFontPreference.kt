/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settings.custom.font

import android.content.Context
import android.util.AttributeSet
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.preference.Preference
import com.android.settings.R

/** Let Settings navigate to the page through the XML fragment destination. */
class CustomFontPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = androidx.preference.R.attr.preferenceStyle,
) : Preference(context, attrs, defStyleAttr), DefaultLifecycleObserver {
    override fun onAttached() {
        super.onAttached()
        (context as? LifecycleOwner)?.lifecycle?.addObserver(this)
        refreshSummary()
    }

    override fun onDetached() {
        (context as? LifecycleOwner)?.lifecycle?.removeObserver(this)
        super.onDetached()
    }

    override fun onResume(owner: LifecycleOwner) = refreshSummary()

    private fun refreshSummary() {
        val name = ExternalFontInstaller(context).installedFontName
        summary = name?.let { context.getString(R.string.custom_font_applied_summary, it) }
            ?: context.getString(R.string.custom_font_summary)
    }
}
