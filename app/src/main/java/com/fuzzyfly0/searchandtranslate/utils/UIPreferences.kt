/*
 *
 *  * Copyright (C) 2025 AKS-Labs (original author)
 *  *
 *  * This program is free software: you can redistribute it and/or modify
 *  * it under the terms of the GNU General Public License as published by
 *  * the Free Software Foundation, either version 3 of the License, or
 *  * (at your option) any later version.
 *  *
 *  * This program is distributed in the hope that it will be useful,
 *  * but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  * GNU General Public License for more details.
 *  *
 *  * You should have received a copy of the GNU General Public License
 *  * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 */

package com.fuzzyfly0.searchandtranslate.utils

import android.content.Context
import android.content.SharedPreferences

class UIPreferences(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)
    
    companion object {
        private const val KEY_SEARCH_ENGINE_ORDER = "search_engine_order"
        private const val KEY_DISABLED_SEARCH_ENGINES = "disabled_search_engines"
        private const val KEY_LASSO_TRANSLATE = "lasso_translate"
        private const val KEY_CIRCLE_ACTION = "circle_action"
        private const val KEY_DIM_PERCENT = "dim_percent"

        /** How dark the frozen screen gets around the selection, in percent; 0 = no dimming. */
        const val DIM_PERCENT_DEFAULT = 55
        const val DIM_PERCENT_MAX = 90

        /** What happens after an area is circled. */
        const val CIRCLE_ACTION_ASK = "ask"
        const val CIRCLE_ACTION_TRANSLATE = "translate"
        const val CIRCLE_ACTION_SEARCH = "search"
    }

    fun getSearchEngineOrder(): String? {
        return prefs.getString(KEY_SEARCH_ENGINE_ORDER, null)
    }

    fun setSearchEngineOrder(order: String) {
        prefs.edit().putString(KEY_SEARCH_ENGINE_ORDER, order).apply()
    }

    /** Names of the search engines switched off in Settings › Search (no results tab). */
    fun getDisabledSearchEngines(): Set<String> =
        prefs.getString(KEY_DISABLED_SEARCH_ENGINES, null)
            ?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    fun setDisabledSearchEngines(names: Set<String>) {
        prefs.edit().putString(KEY_DISABLED_SEARCH_ENGINES, names.joinToString(",")).apply()
    }

    /**
     * Action after circling an area: [CIRCLE_ACTION_ASK] (show a Search | Translate
     * chooser, default), [CIRCLE_ACTION_TRANSLATE] or [CIRCLE_ACTION_SEARCH].
     * Falls back to the older on/off "translate lasso selection" setting if it was
     * explicitly changed before this option existed.
     */
    fun getCircleAction(): String {
        prefs.getString(KEY_CIRCLE_ACTION, null)?.let { return it }
        if (prefs.contains(KEY_LASSO_TRANSLATE)) {
            return if (prefs.getBoolean(KEY_LASSO_TRANSLATE, true)) CIRCLE_ACTION_TRANSLATE else CIRCLE_ACTION_SEARCH
        }
        return CIRCLE_ACTION_ASK
    }

    fun setCircleAction(action: String) {
        prefs.edit().putString(KEY_CIRCLE_ACTION, action).apply()
    }

    fun getDimPercent(): Int =
        prefs.getInt(KEY_DIM_PERCENT, DIM_PERCENT_DEFAULT).coerceIn(0, DIM_PERCENT_MAX)

    fun setDimPercent(percent: Int) {
        prefs.edit().putInt(KEY_DIM_PERCENT, percent.coerceIn(0, DIM_PERCENT_MAX)).apply()
    }
}
