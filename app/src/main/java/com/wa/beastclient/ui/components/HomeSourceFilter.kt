package com.wa.beastclient.ui.components

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The home list source filter, shared so another screen can change it (for
 * example "View in list" after an Odoo sync) and have the home list follow.
 * The value is persisted under the same key HomeScreen already used.
 */
object HomeSourceFilter {
    private const val PREFS = "glassx_home_source"
    private const val KEY = "filter"

    private var state by mutableStateOf<SourceFilter?>(null)

    /** Latest selection made in this process, or null before anyone touched it. */
    fun current(): SourceFilter? = state

    /** The stored selection, falling back to ALL when nothing was saved yet. */
    fun read(context: Context): SourceFilter {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return runCatching { SourceFilter.valueOf(raw ?: "ALL") }.getOrDefault(SourceFilter.ALL)
    }

    /** Stores the selection and publishes it to anything observing [current]. */
    fun set(context: Context, filter: SourceFilter) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, filter.name).apply()
        state = filter
    }
}
