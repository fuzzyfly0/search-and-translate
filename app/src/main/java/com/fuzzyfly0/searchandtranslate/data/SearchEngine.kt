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

package com.fuzzyfly0.searchandtranslate.data

import android.content.Context
import androidx.annotation.StringRes
import com.fuzzyfly0.searchandtranslate.R

sealed class SearchEngine(@StringRes val displayNameRes: Int) {
    object Google : SearchEngine(R.string.engine_google)
    object Bing : SearchEngine(R.string.engine_bing)
    object TinEye : SearchEngine(R.string.engine_tineye)

    companion object {
        fun values(): List<SearchEngine> = listOf(Google, Bing, TinEye)
    }

    fun getDisplayName(context: Context): String = context.getString(displayNameRes)

    val name: String get() = when (this) {
        is Google -> "Google"
        is Bing -> "Bing"
        is TinEye -> "TinEye"
    }
}

val SearchEngine.isDirectUpload: Boolean
    get() = false

/** Results page for a text [query]. TinEye searches images only: its tab says so. */
fun SearchEngine.textSearchUrl(query: String): String {
    val q = java.net.URLEncoder.encode(query, "UTF-8")
    return when (this) {
        is SearchEngine.Google -> "https://www.google.com/search?q=$q"
        is SearchEngine.Bing -> "https://www.bing.com/search?q=$q"
        is SearchEngine.TinEye -> TINEYE_NO_TEXT_PAGE
    }
}

private val TINEYE_NO_TEXT_PAGE =
    "data:text/html;charset=utf-8," + java.net.URLEncoder.encode(
        "<html><head><meta name='viewport' content='width=device-width'>" +
            "<style>body{font-family:sans-serif;display:flex;align-items:center;justify-content:center;" +
            "height:60vh;margin:0;color:#888;text-align:center;padding:24px}" +
            "@media(prefers-color-scheme:dark){body{background:#1a1a1a}}</style></head>" +
            "<body>TinEye searches images only, not text.</body></html>",
        "UTF-8",
    ).replace("+", "%20")
