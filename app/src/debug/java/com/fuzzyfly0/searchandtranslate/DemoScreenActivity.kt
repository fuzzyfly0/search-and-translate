package com.fuzzyfly0.searchandtranslate

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.webkit.WebView

/**
 * Debug builds only: shows a neutral demo page (assets/demo/index.html) to circle, search
 * and translate for the store screenshots, instead of personal screen content.
 * Start: adb shell am start -n com.fuzzyfly0.searchandtranslate/.DemoScreenActivity
 */
class DemoScreenActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The demo page is English: search results in English too.
        com.fuzzyfly0.searchandtranslate.utils.ImageSearchUploader.languageOverride = "en"
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.WHITE
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val web = WebView(this)
        web.setBackgroundColor(Color.WHITE)
        setContentView(web)
        web.loadUrl("file:///android_asset/demo/index.html")
    }
}
