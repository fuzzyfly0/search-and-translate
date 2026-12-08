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

package com.fuzzyfly0.searchandtranslate.ui

import android.graphics.Bitmap
import android.graphics.Rect
import com.fuzzyfly0.searchandtranslate.AssistSessionService
import com.fuzzyfly0.searchandtranslate.SearchAndTranslateAccessibilityService
import android.util.Base64
import android.view.Display
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.automirrored.filled.FormatTextdirectionRToL
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import com.fuzzyfly0.searchandtranslate.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.webkit.WebSettingsCompat
import com.fuzzyfly0.searchandtranslate.data.SearchEngine
import com.fuzzyfly0.searchandtranslate.ui.theme.OverlayGradientColors
import com.fuzzyfly0.searchandtranslate.utils.ImageSearchUploader
import com.fuzzyfly0.searchandtranslate.utils.ImageUtils
import dev.davidv.translator.localizedName
import com.fuzzyfly0.searchandtranslate.utils.UIPreferences
import dev.davidv.translator.TranslatorApplication
import dev.davidv.translator.ui.components.DetectedRegions
import dev.davidv.translator.ui.components.ImageWordSelection
import dev.davidv.translator.ui.components.ScanAnimationOverlay
import dev.davidv.translator.ui.components.WordSelectionOverlay
import android.net.Uri
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import androidx.webkit.WebViewFeature
import androidx.webkit.UserAgentMetadata
import com.fuzzyfly0.searchandtranslate.data.isDirectUpload
import com.fuzzyfly0.searchandtranslate.data.textSearchUrl
import kotlin.math.max
import kotlin.math.min
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import android.os.Build
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Surface



/** Lets the SearchAndTranslate chrome hide before the translator overlay draws. */
private const val TRANSLATE_HIDE_DELAY_MS = 150L

/**
 * Runs the translator module's OCR over [bmp] and returns its recognized source words —
 * no translation, no overlay bitmap. [onRegions] fires as soon as detection boxes arrive
 * (for the scan animation). Returns null on failure: missing OCR models and no-text both
 * show a toast.
 */
private suspend fun runInstantScreenshotOcr(
    context: android.content.Context,
    bmp: Bitmap,
    onRegions: (DetectedRegions) -> Unit,
): ImageWordSelection? {
    val app = context.applicationContext as? TranslatorApplication ?: return null
    val coordinator = runCatching { app.translationCoordinator }.getOrNull() ?: return null
    // The accessibility service exposes the configured target language when it is
    // running, but the assistant launch path must also work with accessibility
    // disabled — resolve the same setting from the translator application directly.
    val target = SearchAndTranslateAccessibilityService.instance?.defaultTargetLanguage()
        ?: runCatching {
            app.languageCatalog?.languageByCode(
                app.settingsManager.settings.value.defaultTargetLanguageCode
            )
        }.getOrNull()
        ?: return null
    var ocrMissing = false
    var sourceDetectFailed = false
    val result = coordinator.ocrWordsOnly(
        bitmap = bmp,
        to = target,
        onDetectedRegions = { boxes, w, h -> onRegions(DetectedRegions(w, h, boxes)) },
        onOcrUnavailable = { ocrMissing = true },
        onAutoSourceFailed = { sourceDetectFailed = true },
    )
    if (result == null) {
        val messageId =
            when {
                ocrMissing -> dev.davidv.translator.R.string.ocr_models_missing
                sourceDetectFailed -> R.string.label_language_detect_failed
                else -> R.string.label_no_text_found
            }
        withContext(Dispatchers.Main) {
            android.widget.Toast.makeText(
                context,
                context.getString(messageId),
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
        return null
    }
    return ImageWordSelection(
        imageWidth = result.imageWidth,
        imageHeight = result.imageHeight,
        sourceWords = result.sourceWords,
        translatedWords = result.sourceWords,
    )
}

/**
 * Fit (contain) mapping for a bitmap centered in a view — the app-side mirror of the
 * module's internal fitTransform, which the word/scan overlays use. Unit-agnostic: pass
 * view/image sizes in px (crop path) or dp (chip path) consistently for both.
 */
private class FitMapping(val scale: Float, val offsetX: Float, val offsetY: Float) {
    fun unmapX(x: Float) = (x - offsetX) / scale
    fun unmapY(y: Float) = (y - offsetY) / scale
}

private fun fitMapping(viewW: Float, viewH: Float, imageW: Float, imageH: Float): FitMapping {
    val scale = min(viewW / imageW, viewH / imageH)
    return FitMapping(scale, (viewW - imageW * scale) / 2f, (viewH - imageH * scale) / 2f)
}

/**
 * Maps a screen-space rect into bitmap space for the ContentScale.Fit display, clamping to
 * the bitmap. For screen captures (bitmap size == view size) this is the identity.
 */
private fun fitCrop(
    rect: android.graphics.Rect,
    t: FitMapping,
    imageW: Int,
    imageH: Int,
): android.graphics.Rect =
    android.graphics.Rect(
        t.unmapX(rect.left.toFloat()).toInt().coerceIn(0, imageW),
        t.unmapY(rect.top.toFloat()).toInt().coerceIn(0, imageH),
        t.unmapX(rect.right.toFloat()).toInt().coerceIn(0, imageW),
        t.unmapY(rect.bottom.toFloat()).toInt().coerceIn(0, imageH),
    )

/**
 * The device's physical screen corner radii in px: upper-left, upper-right,
 * lower-right, lower-left. `Display.getRoundedCorner` (Android 12+) reports the
 * real bezel radius per corner and returns null where the screen is rectangular;
 * older OEM builds usually expose the physical radius as an `android` framework
 * dimen. Every unresolved path yields 0, so the overlay border follows the true
 * screen shape on any device.
 */
private fun deviceCornerRadiiPx(context: android.content.Context): FloatArray {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val display = runCatching { context.display }.getOrNull()
            ?: (context as? android.app.Activity)?.windowManager?.let {
                @Suppress("DEPRECATION")
                it.defaultDisplay
            }
        if (display != null) {
            fun radiusAt(position: Int): Float =
                display.getRoundedCorner(position)?.radius?.toFloat() ?: 0f
            return floatArrayOf(
                radiusAt(android.view.RoundedCorner.POSITION_TOP_LEFT),
                radiusAt(android.view.RoundedCorner.POSITION_TOP_RIGHT),
                radiusAt(android.view.RoundedCorner.POSITION_BOTTOM_RIGHT),
                radiusAt(android.view.RoundedCorner.POSITION_BOTTOM_LEFT),
            )
        }
    }
    val id = context.resources.getIdentifier("rounded_corner_radius", "dimen", "android")
    val r = if (id != 0) context.resources.getDimension(id) else 0f
    return floatArrayOf(r, r, r, r)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SearchAndTranslateScreen(
    capturedScreenshot: Bitmap?,
    onClose: () -> Unit,
    searchModeOverride: Boolean? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Overlay activity or the assistant session's window (see OverlayHost).
    val overlayHost = com.fuzzyfly0.searchandtranslate.LocalOverlayHost.current
        ?: remember(context) { com.fuzzyfly0.searchandtranslate.ActivityOverlayHost(context) }
    // Inside the assistant window the translation chrome is hosted in that window too:
    // it lies below the system back arrow (accessibility overlay windows lie above it).
    val topLayer = com.fuzzyfly0.searchandtranslate.LocalOverlayTopLayer.current
    fun a11yTranslator(): SearchAndTranslateAccessibilityService? =
        if (overlayHost.isAssistSession) null else SearchAndTranslateAccessibilityService.instance

    // Border shape follows the physical screen corners (rounded bezel vs.
    // rectangular) so the overlay outline matches the device on any screen ratio.
    val density = LocalDensity.current
    val deviceCornerShape = remember(density, context) {
        val radii = deviceCornerRadiiPx(context)
        with(density) {
            RoundedCornerShape(
                topStart = radii[0].toDp(),
                topEnd = radii[1].toDp(),
                bottomEnd = radii[2].toDp(),
                bottomStart = radii[3].toDp(),
            )
        }
    }
    // Exact physical screen outline (Android 14+), e.g. Pixel's squircle-like
    // corners; null on older versions, where the reported corner radii are used.
    val displayOutlinePath = remember(context) {
        if (Build.VERSION.SDK_INT >= 34) {
            runCatching { context.display?.shape?.path }.getOrNull()
        } else null
    }

    val screenshot = capturedScreenshot

    // Pixel size of the canvas layer — the image-fit mapping (crop-to-search, chips) needs it.
    var canvasSizePx by remember { mutableStateOf(IntSize.Zero) }

    // Initialize preferences
    val uiPreferences = remember { UIPreferences(context) }
    
    
    
    // New Sheet States

    // Material You logic for colors
    val isDark = isSystemInDarkTheme()
    val hostPillFillColor = pillFill()
    val hostPillTextColor = pillText()
    // Fixed app colours (no Material You), same as the theme.
    val colorScheme = MaterialTheme.colorScheme
    //Colors for dark theme
    val barBgColor = if (isDark) Color(0xFF0D0D0D) else colorScheme.surface
    val bubbleColor = if (isDark) Color(0xFF1F1F1F) else colorScheme.secondaryContainer.copy(alpha = 0.9f)
    val contentColor = if (isDark) Color.White else colorScheme.onSecondaryContainer

    // Publish the exact CTS bottom-bar colors so the translate toolbar matches them
    // pixel-for-pixel (the overlay can't read the Compose theme directly).
    val chooserPillColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val gearColor = MaterialTheme.colorScheme.secondaryContainer
    val gearTint = MaterialTheme.colorScheme.onSecondaryContainer
    // The area of the running translation (null = whole screen).
    var translatedRegion by remember { mutableStateOf<android.graphics.Rect?>(null) }
    // Set by the toolbar's settings logo: what to translate again when Back returns here.
    var settingsReturn by remember { mutableStateOf<Pair<Bitmap, android.graphics.Rect?>?>(null) }
    androidx.compose.runtime.SideEffect {
        // The translate toolbar takes the main pill's place: logo (settings) · languages · Close.
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostPillMode = true
        // No logo in the pill (Settings open from the app drawer).
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostLogoRes = 0
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostGearColor =
            gearColor.toArgb()
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostGearTint =
            gearTint.toArgb()
        // Same look as the main pill: the standard light / dark toolbar surface, no outline.
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostPillFill = hostPillFillColor.toArgb()
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostPillStroke = null
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostIconTint = hostPillTextColor.toArgb()
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostIconDp = OverlayIconDp
        // The toolbar closes the translation first; then the Translator settings page opens
        // directly (whole screen or circled area alike), as from Settings › Translator.
        // Back from there brings the same translation up again.
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostLogoClick = {
            settingsReturn = screenshot?.let { it to translatedRegion }
            val settingsIntent = android.content.Intent(context, dev.davidv.translator.MainActivity::class.java)
                .putExtra(dev.davidv.translator.MainActivity.EXTRA_OPEN_SETTINGS, true)
                .putExtra(dev.davidv.translator.MainActivity.EXTRA_SETTINGS_SECTION, "translator")
                // Header arrow: up to the app's settings home (system Back returns here).
                .putExtra(
                    dev.davidv.translator.MainActivity.EXTRA_PARENT_INTENT,
                    android.content.Intent(context, com.fuzzyfly0.searchandtranslate.MainActivity::class.java)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP),
                )
                .putExtra(
                    dev.davidv.translator.MainActivity.EXTRA_RETURN_INTENT,
                    overlayHost.settingsReturnIntent(),
                )
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            overlayHost.startExternal(settingsIntent, returnHere = true)
        }
        // The translate toolbar copies the circle chooser pill's fill.
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.appChooserPillColor =
            chooserPillColor.toArgb()
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.appBarContainerColor =
            colorScheme.surfaceContainerLow.toArgb()
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.appPillColor =
            colorScheme.surfaceContainerLowest.toArgb()
    }

    //Haptic feedback
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    //Slide-in animation
    var isUIVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isUIVisible = true // Déclenche l'animation à l'ouverture
    }
    // Closing: only the bottom pill animates out (standard Material exit: slide down +
    // fade, 200ms); the screenshot stays still and the window then closes without a
    // window animation (see OverlayActivity).
    var isClosing by remember { mutableStateOf(false) }
    // After the pill is gone the whole overlay (screenshot included) is hidden before the
    // window closes: the app underneath looks the same, and whatever close animation the
    // system still plays on the window then moves nothing visible.
    var hideOverlay by remember { mutableStateOf(false) }
    fun animatedClose() {
        if (isClosing) return
        isClosing = true
        isUIVisible = false
        scope.launch {
            kotlinx.coroutines.delay(200L)
            hideOverlay = true
            // Let the empty frame reach the screen before finishing.
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            onClose()
        }
    }

    // Search Engines Order Logic
    val preferredOrder = remember(uiPreferences.getSearchEngineOrder()) {
        val allEngines = SearchEngine.values()
        val orderString = uiPreferences.getSearchEngineOrder()
        if (orderString == null) allEngines
        else {
            val preferredNames = orderString.split(",")
            val ordered = mutableListOf<SearchEngine>()
            preferredNames.forEach { name ->
                allEngines.find { it.name == name }?.let { ordered.add(it) }
            }
            allEngines.forEach { if (!ordered.contains(it)) ordered.add(it) }
            ordered
        }
    }
    // Engines switched off in the settings get no results tab (at least one always stays).
    val searchEngines = remember(preferredOrder) {
        val disabled = uiPreferences.getDisabledSearchEngines()
        preferredOrder.filter { it.name !in disabled }.ifEmpty { preferredOrder.toList() }
    }
    
    // Resizing state
    var isResizing by remember { mutableStateOf(false) }
    var activeHandle by remember { mutableStateOf<String?>(null) } // "tl", "tr", "bl", "br"
    
    

    // Search State
    var selectedEngine by remember(searchEngines) { mutableStateOf<SearchEngine>(searchEngines.first()) }
    // Text search for selected words: the results sheet searches this text instead of the image.
    var textSearchQuery by remember { mutableStateOf<String?>(null) }
    // Same tabs as for an image search (an engine without text search says so in its tab).
    val activeEngines = searchEngines
    var searchUrl by remember { mutableStateOf<String?>(null) }
    // The circled image, encoded once and posted by every results tab to its engine.
    var encodedImage by remember { mutableStateOf<ImageSearchUploader.EncodedImage?>(null) }
    val startInDark = isSystemInDarkTheme()
    // Sheet strip colour: the system share sheet's own surface for the current mode (as the
    // language sheet). Fixed: following each loaded page's background made the strip and
    // the tabs blink light/dark while pages (e.g. a dark Lens upload page) loaded.
    val pageBackgroundColor = remember(context, startInDark) {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && startInDark ->
                androidx.compose.material3.dynamicDarkColorScheme(context).surfaceContainer
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                androidx.compose.material3.dynamicLightColorScheme(context).surfaceContainer
            startInDark -> Color(0xFF2B2B2B)
            else -> Color(0xFFF3F3F3)
        }
    }
    var refreshingEngine by remember { mutableStateOf<SearchEngine?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    
    // Result pages follow the system dark/light setting.
    val isDarkMode = androidx.compose.foundation.isSystemInDarkTheme()
    

    // Track initialized engines for Smart Loading
    val initializedEngines = remember { mutableStateListOf<SearchEngine>() }

    // Result pages always use the mobile layout.
    @Suppress("UNUSED_PARAMETER")
    fun isDesktop(engine: SearchEngine) = false

    // Cache for preloaded URLs to avoid re-uploading/re-generating
    val preloadedUrls = remember { mutableMapOf<SearchEngine, String>() }
    
    // WebView Cache
    val webViews = remember { mutableMapOf<SearchEngine, WebView>() }

    // Clears the pull-to-refresh spinner once the refreshed tab finishes loading.
    fun clearRefreshIfDone(view: WebView?) {
        val re = refreshingEngine
        if (view != null && re != null && view === webViews[re]) refreshingEngine = null
    }
    
    // Update WebViews when dark mode changes
    LaunchedEffect(isDarkMode) {
        webViews.values.forEach { wv ->
            try {
                // Update WebViewClient for dark mode
                if (isDarkMode) {
                    wv.webViewClient = object : android.webkit.WebViewClient() {
                        override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            clearRefreshIfDone(view)
                            val darkModeCSS = """
                                (function() {
                                    var style = document.createElement('style');
                                    style.innerHTML = `
                                        html { filter: invert(1) hue-rotate(180deg) !important; background: #000 !important; }
                                        img, video, [style*="background-image"] { filter: invert(1) hue-rotate(180deg) !important; }
                                    `;
                                    document.head.appendChild(style);
                                })()
                            """.trimIndent()
                            view?.evaluateJavascript(darkModeCSS, null)
                        }
                    }
                } else {
                    wv.webViewClient = object : android.webkit.WebViewClient() {
                        override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            clearRefreshIfDone(view)
                        }
                    }
                }
                wv.reload()
                android.util.Log.d("SearchAndTranslate", "Dark mode changed to: $isDarkMode - Reloaded WebViews")
            } catch (e: Exception) {
                android.util.Log.e("SearchAndTranslate", "Error updating dark mode", e)
            }
        }
    }
    
    // Bottom Sheet State
    val scaffoldState = androidx.compose.material3.rememberBottomSheetScaffoldState(
        bottomSheetState = androidx.compose.material3.rememberStandardBottomSheetState(
            initialValue = androidx.compose.material3.SheetValue.Hidden,
            skipHiddenState = false
        )
    )

    // Drawing State
    val currentPathPoints = remember { mutableStateListOf<Offset>() }
    
    // Selection State
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isSearching by remember { mutableStateOf(false) }
    var selectionRect by remember { mutableStateOf<Rect?>(null) }
    val selectionAnim = remember { androidx.compose.animation.core.Animatable(0f) }

    // Translator overlay mode: SearchAndTranslate chrome hidden, the frozen screenshot
    // stays visible as the backdrop under the module's scan/result overlays.
    var isTranslatorMode by remember { mutableStateOf(false) }
    // The translate toolbar sits exactly where the pill is: while it is shown the pill is
    // hidden at once (no slide), so only the buttons seem to change.
    var translateToolbarShown by remember { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        val listener: (Boolean) -> Unit = { translateToolbarShown = it }
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostToolbarShownListener = listener
        onDispose {
            if (dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostToolbarShownListener === listener) {
                dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostToolbarShownListener = null
            }
        }
    }
    // A translated circle's brackets on the layer above the translation (assistant
    // window); hidden while the language sheet is open, which they would cover.
    var translateMenuShown by remember { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        val listener: (Boolean) -> Unit = { translateMenuShown = it }
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostMenuShownListener = listener
        onDispose {
            if (dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostMenuShownListener === listener) {
                dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostMenuShownListener = null
            }
        }
    }
    if (topLayer != null) {
        androidx.compose.runtime.DisposableEffect(topLayer) {
            topLayer.value = {
                Canvas(Modifier.fillMaxSize()) {
                    val rect = selectionRect
                    if (isTranslatorMode && rect != null && !translateMenuShown) {
                        drawCircleBrackets(rect, selectionAnim.value, 0f)
                    }
                }
            }
            onDispose { topLayer.value = null }
        }
    }
    // Pill handed over to the translate toolbar: it comes back in place (no slide), even
    // when the translation ends in the same frame the toolbar reports it is gone.
    var pillHandover by remember { mutableStateOf(false) }
    LaunchedEffect(translateToolbarShown) { if (translateToolbarShown) pillHandover = true }
    LaunchedEffect(translateToolbarShown, isTranslatorMode) {
        if (!translateToolbarShown && !isTranslatorMode && pillHandover) {
            kotlinx.coroutines.delay(500L)
            pillHandover = false
        }
    }
    // The pill's own buttons fade out while translating (the toolbar's fade in).
    val pillButtonsAlpha by animateFloatAsState(
        // The translate toolbar repeats this pill under the language pill: no fade.
        targetValue = 1f,
        animationSpec = tween(150),
        label = "pillButtons",
    )

    // "Ask" circle action: the circled area (bitmap px) waiting for the user to pick
    // Search or Translate in the chooser shown next to the selection. Null = no chooser.
    var pendingChoiceRegion by remember { mutableStateOf<android.graphics.Rect?>(null) }

    // The circled area (screen rect + bitmap region) kept while Search, Translate or Lens
    // run on it, so closing them with back brings the circle and its chooser back.
    var savedCircle by remember { mutableStateOf<Pair<android.graphics.Rect, android.graphics.Rect>?>(null) }
    fun saveCircle(rect: android.graphics.Rect?, region: android.graphics.Rect?) {
        savedCircle = if (rect != null && region != null) {
            Pair(android.graphics.Rect(rect), android.graphics.Rect(region))
        } else {
            null
        }
    }
    fun restoreCircle() {
        val (rect, region) = savedCircle ?: return
        savedCircle = null
        selectionRect = rect
        pendingChoiceRegion = region
        selectedBitmap = null
        isSearching = false
        scope.launch { selectionAnim.snapTo(1f) }
    }

    // Instant OCR over the screenshot: scan animation boxes while recognizing, then the
    // recognized source words — tap a word to select and copy (original text, no translation).
    var instantWords by remember { mutableStateOf<ImageWordSelection?>(null) }
    var instantRegions by remember { mutableStateOf<DetectedRegions?>(null) }
    // OCR finished with no words (plan failed / nothing recognized): stop the scan
    // animation instead of breathing over the image forever.
    var instantOcrDone by remember { mutableStateOf(false) }
    // A word selection in the instant-OCR overlay hides the bottom bar; tapping outside the
    // text clears the selection and the bar comes back.
    var wordSelected by remember { mutableStateOf(false) }
    // Bumped to force the word overlay to drop its selection — text selection and a drawn
    // circle are mutually exclusive, so completing a circle clears any active selection.
    var wordSelectionClearSignal by remember { mutableStateOf(0) }
    // Text of the current word selection, for the pill's Share / Web search / Copy.
    var selectedWordsText by remember { mutableStateOf("") }
    // Selected words' bounds in screenshot pixels, for Translate on the selection.
    var selectedWordsBounds by remember { mutableStateOf<android.graphics.Rect?>(null) }
    // Word selection (indices) now, and the one to bring back after translating it.
    var wordSelectionRange by remember { mutableStateOf<IntRange?>(null) }
    var restoreWordSelection by remember { mutableStateOf<IntRange?>(null) }
    // The bottom pill's bounds (root coords): taps on its buttons don't reach the words.
    var pillBoundsInRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // The Copy / Select all bar over selected text: taps on it don't reach the words either.
    var textBarBoundsInRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var wordSelectAllSignal by remember { mutableStateOf(0) }
    // Circled area last saved as an image: Save stays off until the area changes.
    var lastSavedRegion by remember { mutableStateOf<android.graphics.Rect?>(null) }
    // What was copied last (a word range or a circled area): Copy stays off until it changes.
    var lastCopiedKey by remember { mutableStateOf<String?>(null) }

    // Circle-draw gesture handlers, shared by the drag-detector wrapper above the drawing
    // layer (see "Circle-draw gestures" below). Plain drags draw; handle grabs and taps are
    // claimed by the word overlay (child, seen first) so text selection keeps priority.
    // The system's Home / Back gesture zone at the bottom edge: a swipe that starts there
    // belongs to the system (it takes the touch over a moment later), so it must not
    // start a circle — otherwise its first few points stay behind as a dot.
    val systemGestureBottomPx = androidx.compose.foundation.layout.WindowInsets.mandatorySystemGestures
        .getBottom(density)
        .coerceAtLeast(with(density) { 32.dp.roundToPx() })
    var ignoreCircleDrag by remember { mutableStateOf(false) }

    fun beginCircleDrag(offset: Offset) {
        ignoreCircleDrag = canvasSizePx.height > 0 &&
            offset.y >= canvasSizePx.height - systemGestureBottomPx
        if (ignoreCircleDrag) return
        val rect = selectionRect
        if (rect != null && selectionAnim.value == 1f) {
            val handleSize = 64f // px for hit testing
            val tl = Offset(rect.left.toFloat(), rect.top.toFloat())
            val tr = Offset(rect.right.toFloat(), rect.top.toFloat())
            val bl = Offset(rect.left.toFloat(), rect.bottom.toFloat())
            val br = Offset(rect.right.toFloat(), rect.bottom.toFloat())

            when {
                (offset - tl).getDistance() < handleSize -> { isResizing = true; activeHandle = "tl" }
                (offset - tr).getDistance() < handleSize -> { isResizing = true; activeHandle = "tr" }
                (offset - bl).getDistance() < handleSize -> { isResizing = true; activeHandle = "bl" }
                (offset - br).getDistance() < handleSize -> { isResizing = true; activeHandle = "br" }
                else -> { isResizing = false; activeHandle = null }
            }

            if (isResizing) return
        }

        // Clear previous state if starting new draw
        currentPathPoints.clear()
        currentPathPoints.add(offset)
        selectionRect = null
        pendingChoiceRegion = null
        scope.launch { selectionAnim.snapTo(0f) }
        // Text selection and drawing are exclusive from the first moment of the gesture:
        // drop any active selection as soon as the user starts drawing, not when the
        // circle completes.
        if (wordSelected) wordSelectionClearSignal++
    }

    fun moveCircleDrag(change: PointerInputChange) {
        if (ignoreCircleDrag) return
        if (isResizing && activeHandle != null) {
            val rect = selectionRect ?: return
            val pos = change.position
            val newRect = android.graphics.Rect(rect)
            when (activeHandle) {
                "tl" -> { newRect.left = pos.x.toInt(); newRect.top = pos.y.toInt() }
                "tr" -> { newRect.right = pos.x.toInt(); newRect.top = pos.y.toInt() }
                "bl" -> { newRect.left = pos.x.toInt(); newRect.bottom = pos.y.toInt() }
                "br" -> { newRect.right = pos.x.toInt(); newRect.bottom = pos.y.toInt() }
            }
            // Basic validation (min size)
            if (newRect.width() > 20 && newRect.height() > 20) {
                selectionRect = newRect
            }
        } else {
            currentPathPoints.add(change.position)
        }
    }

    /** The selected area: the searched crop, or the circled area still waiting in the chooser. */
    fun selectionBitmapOrNull(): Bitmap? {
        selectedBitmap?.let { return it }
        val region = pendingChoiceRegion ?: return null
        val bmp = screenshot ?: return null
        return ImageUtils.cropBitmap(bmp, region)
    }

    /** Shares the selected area as a PNG (selection toolbar and results header). */
    fun shareSelection() {
        val bmp = selectionBitmapOrNull() ?: screenshot ?: return
        scope.launch {
            try {
                val fileName = "selection_${java.util.UUID.randomUUID()}.png"
                val path = ImageUtils.saveBitmap(context, bmp, fileName)
                val file = java.io.File(path)
                val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    clipData = android.content.ClipData.newRawUri("Selection", uri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                overlayHost.startChooser(android.content.Intent.createChooser(shareIntent, context.getString(R.string.share_chooser_title)).apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (e: Exception) {
                android.util.Log.e("SearchAndTranslate", "Failed to share selection", e)
            }
        }
    }

    /**
     * Translates only [region] (bitmap/screen px) of [bmp] with the translator overlay —
     * the result is drawn in place over the frozen capture. Close/back returns to
     * Circle to Search with a cleared selection. Returns false if no translator host
     * is available (caller then falls back to the normal search).
     */
    fun startLassoTranslate(bmp: Bitmap, region: android.graphics.Rect): Boolean {
        if (region.width() <= 10 || region.height() <= 10) return false
        translatedRegion = android.graphics.Rect(region)
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostCloseFramed = true
        saveCircle(selectionRect, region)
        pendingChoiceRegion = null
        // The circle's brackets stay on screen while its area is translated.
        selectedBitmap = null
        isSearching = false
        scope.launch { selectionAnim.snapTo(1f) }
        if (wordSelected) wordSelectionClearSignal++

        val onClosed: () -> Unit = {
            isTranslatorMode = false
            restoreCircle()
        }
        // The translated cutout stays clear of the corner brackets (12 px stroke on the
        // area's edge): a few px smaller, with corners concentric with the bracket arcs.
        val scale = bmp.width.toFloat() / (if (canvasSizePx.width > 0) canvasSizePx.width else bmp.width)
        val insetPx = (TRANSLATE_CUTOUT_INSET_PX * scale).toInt()
        val cutout = android.graphics.Rect(region).apply {
            if (width() > 4 * insetPx && height() > 4 * insetPx) inset(insetPx, insetPx)
        }
        val bracketRadius = minOf(48f, minOf(region.width(), region.height()) / scale / 2f)
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostCutoutCornerPx =
            (bracketRadius - TRANSLATE_CUTOUT_INSET_PX).toInt().coerceAtLeast(0)
        val translatorService = a11yTranslator()
        if (translatorService != null) {
            isTranslatorMode = true
            if (translatorService.translateCapturedScreen(
                    bmp, TRANSLATE_HIDE_DELAY_MS, onClosed = onClosed, region = cutout
                )
            ) return true
            isTranslatorMode = false
        }
        isTranslatorMode = true
        val started = com.fuzzyfly0.searchandtranslate.AssistantTranslateOverlay.start(
            bmp, TRANSLATE_HIDE_DELAY_MS, region = cutout, onClosed = onClosed
        )
        if (!started) {
            isTranslatorMode = false
            android.widget.Toast.makeText(context, context.getString(R.string.toast_translate_unavailable), android.widget.Toast.LENGTH_SHORT).show()
        }
        return started
    }

    fun openSettings() {
        val settingsIntent = android.content.Intent(context, com.fuzzyfly0.searchandtranslate.MainActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
        overlayHost.startExternal(settingsIntent, returnHere = false)
    }

    /** No capture to search or translate: Launch methods show what is missing (the warning mark). */
    fun showMissingCaptureSettings() {
        val settingsIntent = android.content.Intent(context, com.fuzzyfly0.searchandtranslate.MainActivity::class.java)
            .putExtra(
                com.fuzzyfly0.searchandtranslate.MainActivity.EXTRA_SETTINGS_PAGE,
                com.fuzzyfly0.searchandtranslate.MainActivity.PAGE_LAUNCH_METHODS,
            )
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
        overlayHost.startExternal(settingsIntent, returnHere = false)
        onClose()
    }

    /** Translates the whole [bmp] with the translator overlay; close/back returns here. */
    fun startFullTranslate(bmp: Bitmap) {
        translatedRegion = null
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostCutoutCornerPx = 0
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.hostCloseFramed = false
        if (pendingChoiceRegion != null) saveCircle(selectionRect, pendingChoiceRegion)
        pendingChoiceRegion = null
        selectionRect = null
        selectedBitmap = null
        isSearching = false
        currentPathPoints.clear()
        scope.launch { selectionAnim.snapTo(0f) }

        val translatorService = a11yTranslator()
        if (translatorService != null) {
            isTranslatorMode = true
            // OCR starts now; only the overlay chrome waits for the hide delay.
            val started = translatorService.translateCapturedScreen(bmp, TRANSLATE_HIDE_DELAY_MS, onClosed = {
                isTranslatorMode = false
                restoreCircle()
            })
            if (started) return
            isTranslatorMode = false
        }
        // No accessibility service (or its bridge failed):
        // show the module's translate overlay hosted in our
        // own activity — same OverlayUI chrome as the a11y path.
        isTranslatorMode = true
        val startedTranslate = com.fuzzyfly0.searchandtranslate.AssistantTranslateOverlay.start(bmp, TRANSLATE_HIDE_DELAY_MS) {
            isTranslatorMode = false
            restoreCircle()
        }
        if (!startedTranslate) {
            isTranslatorMode = false
            android.widget.Toast.makeText(context, context.getString(R.string.toast_translate_unavailable), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** Search: the circled area if one is on screen, otherwise the whole screen. */
    fun searchNow() {
        val shot = screenshot
        if (shot == null) {
            showMissingCaptureSettings()
            return
        }
        val circleRegion = pendingChoiceRegion
        if (circleRegion != null && selectionRect != null && selectedBitmap == null) {
            saveCircle(selectionRect, circleRegion)
            pendingChoiceRegion = null
            selectedBitmap = ImageUtils.cropBitmap(shot, circleRegion)
            isSearching = true
            return
        }
        if (pendingChoiceRegion != null) saveCircle(selectionRect, pendingChoiceRegion)
        // Full-image selection in screen space (view size, not bitmap size).
        val viewW = if (canvasSizePx.width > 0) canvasSizePx.width else shot.width
        val viewH = if (canvasSizePx.height > 0) canvasSizePx.height else shot.height
        // Mark the area as searched before it appears, so no circle bar flashes up.
        selectedBitmap = shot
        isSearching = true
        selectionRect = Rect(0, 0, viewW, viewH)
        pendingChoiceRegion = null
        currentPathPoints.clear()
        scope.launch {
            selectionAnim.snapTo(0f)
            selectionAnim.animateTo(1f, tween(600))
        }
    }

    // The translate pills' bottom pill (same as the main pill): Search ends the translation
    // and then searches the same circle or screen; Close closes the whole overlay.
    var searchAfterTranslate by remember { mutableStateOf(false) }
    LaunchedEffect(isTranslatorMode, searchAfterTranslate) {
        if (!isTranslatorMode && searchAfterTranslate) {
            searchAfterTranslate = false
            searchNow()
        }
    }
    // Static hooks: set once and cleared when this screen goes, so the closed overlay
    // (its activity and state) is not kept alive by them.
    androidx.compose.runtime.DisposableEffect(Unit) {
        val factory = dev.davidv.translator.overlayChrome.OverlayChromeFactory
        val onSearch: () -> Unit = { searchAfterTranslate = true }
        val onCloseAll: () -> Unit = { animatedClose() }
        factory.hostSearchLabel = context.getString(R.string.label_search)
        factory.hostTranslateLabel = context.getString(R.string.label_translate)
        factory.hostCloseLabel = context.getString(R.string.cd_close)
        factory.hostSearchClick = onSearch
        factory.hostCloseAllClick = onCloseAll
        onDispose {
            if (factory.hostSearchClick === onSearch) factory.hostSearchClick = null
            if (factory.hostCloseAllClick === onCloseAll) factory.hostCloseAllClick = null
        }
    }

    /** The system took the touch over (Home / Back gesture): drop the half-drawn stroke. */
    fun cancelCircleDrag() {
        if (ignoreCircleDrag) {
            ignoreCircleDrag = false
            return
        }
        isResizing = false
        activeHandle = null
        currentPathPoints.clear()
    }

    fun endCircleDrag() {
        if (ignoreCircleDrag) {
            ignoreCircleDrag = false
            return
        }
        val bmp = screenshot
        // View size in px — with no bitmap the old behavior (degenerate rect) is kept.
        val viewW = bmp?.let { if (canvasSizePx.width > 0) canvasSizePx.width else it.width } ?: 0
        val viewH = bmp?.let { if (canvasSizePx.height > 0) canvasSizePx.height else it.height } ?: 0
        if (isResizing) {
            isResizing = false
            activeHandle = null
            // Update cropped bitmap after resize. selectionRect is screen-space; map it into
            // image space first (the Fit display may letterbox/scale the bitmap).
            if (bmp != null && selectionRect != null) {
                val t = fitMapping(viewW.toFloat(), viewH.toFloat(), bmp.width.toFloat(), bmp.height.toFloat())
                val region = fitCrop(selectionRect!!, t, bmp.width, bmp.height)
                if (pendingChoiceRegion != null) {
                    // Chooser still open: just move the pending area, don't start a search.
                    pendingChoiceRegion = region
                } else {
                    selectedBitmap = ImageUtils.cropBitmap(bmp, region)
                }
            }
        } else if (currentPathPoints.isNotEmpty()) {
            savedCircle = null
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = Float.MIN_VALUE
            var maxY = Float.MIN_VALUE
            currentPathPoints.forEach { p ->
                minX = kotlin.math.min(minX, p.x)
                minY = kotlin.math.min(minY, p.y)
                maxX = kotlin.math.max(maxX, p.x)
                maxY = kotlin.math.max(maxY, p.y)
            }

            val border = 20
            val rect = android.graphics.Rect(
                (minX - border).toInt().coerceAtLeast(0),
                (minY - border).toInt().coerceAtLeast(0),
                (maxX + border).toInt().coerceAtMost(viewW),
                (maxY + border).toInt().coerceAtMost(viewH)
            )

            if (rect.width() > 10 && rect.height() > 10) {
                // Circle action: translate in place, ask (Search | Translate chooser),
                // or fall through to the normal search below.
                if (bmp != null) {
                    val t = fitMapping(viewW.toFloat(), viewH.toFloat(), bmp.width.toFloat(), bmp.height.toFloat())
                    val region = fitCrop(rect, t, bmp.width, bmp.height)
                    when (uiPreferences.getCircleAction()) {
                        UIPreferences.CIRCLE_ACTION_TRANSLATE -> {
                            selectionRect = rect
                            if (startLassoTranslate(bmp, region)) {
                                currentPathPoints.clear()
                                return
                            }
                        }
                        UIPreferences.CIRCLE_ACTION_ASK -> {
                            if (region.width() > 10 && region.height() > 10) {
                                selectionRect = rect
                                selectedBitmap = null
                                isSearching = false
                                currentPathPoints.clear()
                                pendingChoiceRegion = region
                                scope.launch { selectionAnim.animateTo(1f, tween(600)) }
                                return
                            }
                        }
                    }
                }
                selectionRect = rect
                currentPathPoints.clear() // Hide the drawn circle
                if (bmp != null) {
                    val t = fitMapping(viewW.toFloat(), viewH.toFloat(), bmp.width.toFloat(), bmp.height.toFloat())
                    val searchRegion = fitCrop(rect, t, bmp.width, bmp.height)
                    saveCircle(rect, searchRegion)
                    selectedBitmap = ImageUtils.cropBitmap(bmp, searchRegion)
                }
                scope.launch {
                    selectionAnim.animateTo(1f, tween(600))
                    isSearching = true
                }
            }
        }
    }

    // Lifecycle reset: When screenshot changes, reset selection and modes
    LaunchedEffect(screenshot) {
        if (screenshot != null) {
            savedCircle = null
            selectionRect = null
            selectedBitmap = null
            pendingChoiceRegion = null
            isSearching = false
            currentPathPoints.clear()
            selectionAnim.snapTo(0f)
            if (isTranslatorMode) {
                val a11y = a11yTranslator()
                if (a11y != null) a11y.closeTranslateOverlay()
                else com.fuzzyfly0.searchandtranslate.AssistantTranslateOverlay.close()
            }
        }
    }
    
    
    // searchEngines moved to top
    // val searchEngines = SearchEngine.values()

    // Gradient Animation
    val alphaAnim by animateFloatAsState(
        targetValue = if (screenshot != null) 1f else 0f,
        animationSpec = tween(1000), label = "alpha"
    )


    // Instant OCR: recognize the screenshot's words as soon as it arrives (module
    // pipeline, no translation) — shown as tappable words over the frozen capture.
    LaunchedEffect(screenshot) {
        instantWords = null
        restoreWordSelection = null
        lastSavedRegion = null
        lastCopiedKey = null
        instantRegions = null
        instantOcrDone = false
        wordSelected = false
        val bmp = screenshot ?: return@LaunchedEffect
        instantWords = runInstantScreenshotOcr(context, bmp) { instantRegions = it }
        instantOcrDone = true
    }

    // The word overlay unmounts in these modes (dropping its selection) - drop ours too so
    // the bottom bar doesn't stay hidden after leaving them.
    LaunchedEffect(isTranslatorMode) {
        if (isTranslatorMode) wordSelected = false
    }

    // Helper to create and configure WebView
    fun createWebView(ctx: android.content.Context, engine: SearchEngine): WebView {
        return WebView(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            
            // Caching & Performance - must be set on WebView directly
            setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
            
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                allowFileAccessFromFileURLs = true
                allowUniversalAccessFromFileURLs = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                
                // Performance & UI
                setRenderPriority(WebSettings.RenderPriority.HIGH)
                
                // Caching for Speed
                cacheMode = WebSettings.LOAD_DEFAULT // Was LOAD_CACHE_ELSE_NETWORK - caused refresh issues
                
                // Zoom support
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                
                useWideViewPort = true
                loadWithOverviewMode = true
                
                userAgentString = if (isDesktop(engine)) {
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                } else {
                    "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                }

                // Dark Mode - Use CSS injection for universal compatibility
                // Algorithmic darkening alone doesn't work on many websites
                android.util.Log.d("SearchAndTranslate", "Dark mode enabled: $isDarkMode")
            }

            // Dark mode: let pages without a dark theme be darkened as well.
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.ALGORITHMIC_DARKENING)) {
                androidx.webkit.WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true)
            }

            // UI Tweaks
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false

            // Enable Third-Party Cookies
            android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            // Instrument fetch/XHR so the Lens results RPC (and its status) is
            // visible even when it fails silently. Injected at page start AND
            // finish (start can race the document commit); per-document guard.
            fun installNetDiag(view: WebView) {
                val netJs = """
                    (function() {
                        if (window.__netDiag) return 'already';
                        window.__netDiag = 1;
                        try {
                            var of = window.fetch;
                            window.fetch = function(u, init) {
                                var m = (init && init.method) || 'GET';
                                var url = (typeof u === 'string') ? u : ((u && u.url) || '');
                                console.warn('NET fetch ' + m + ' ' + url.slice(0, 200));
                                return of.apply(this, arguments).then(function(r) {
                                    console.warn('NET fetchdone ' + r.status + ' ' + m + ' ' + url.slice(0, 200));
                                    if (/Validate|qfmetadata|sgasync|httpservice|batchexecute|folsrch|bgasy|\/search\?/.test(url)) {
                                        try {
                                            console.warn('NETBODY_CLONE ' + url.split('?')[0].slice(-70));
                                            r.clone().text().then(function(t) {
                                                var i = t.search(/not associated with your account|No image at the URL|Image not found|Something went wrong/);
                                                if (i >= 0) {
                                                    console.warn('NETBODY_HIT @' + i + '/' + t.length + ' >> ' + t.slice(Math.max(0, i - 150), i + 250));
                                                } else {
                                                    console.warn('NETBODY ' + url.split('?')[0].slice(-70) + ' len=' + t.length + ' head=' + t.slice(0, 200));
                                                }
                                            }).catch(function(e) { console.warn('NETBODY_ERR ' + e); });
                                        } catch (e) { console.warn('NETBODY_ERR ' + e); }
                                    }
                                    return r;
                                }, function(e) {
                                    console.warn('NET fetcherr ' + m + ' ' + url.slice(0, 200) + ' ' + e);
                                    throw e;
                                });
                            };
                            var ox = XMLHttpRequest.prototype.open;
                            var os = XMLHttpRequest.prototype.send;
                            XMLHttpRequest.prototype.open = function(m, u) { this.__dm = m; this.__du = u; return ox.apply(this, arguments); };
                            XMLHttpRequest.prototype.send = function() {
                                var s = this, m = this.__dm, u = this.__du;
                                console.warn('NET xhr ' + m + ' ' + String(u).slice(0, 200));
                                s.addEventListener('loadend', function() {
                                    console.warn('NET xhrdone ' + s.status + ' ' + m + ' ' + String(u).slice(0, 200));
                                    try {
                                        if (/Validate|qfmetadata|sgasync|httpservice|batchexecute|folsrch|bgasy/.test(String(u)) && s.responseText) {
                                            console.warn('NETBODY_XHR ' + String(u).split('?')[0].slice(-70) + ' >> ' + String(s.responseText).slice(0, 400));
                                        }
                                    } catch (e) {}
                                });
                                return os.apply(this, arguments);
                            };
                            return 'installed';
                        } catch (e) { return 'NETDIAG_ERR ' + e; }
                    })()
                """.trimIndent()
                view.evaluateJavascript(netJs) { r ->
                    if (r != null && r != "\"already\"") {
                        android.util.Log.d("LensDiag", "NETDIAG $r")
                    }
                }
            }
            
            webViewClient = object : WebViewClient() {
                
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    if (url != null && url.contains("google.") && view != null) {
                        android.util.Log.d("LensDiag", "NAV $url")
                        installNetDiag(view)
                    }
                }
                
                override fun onReceivedHttpError(
                    view: WebView?,
                    request: android.webkit.WebResourceRequest?,
                    response: android.webkit.WebResourceResponse?
                ) {
                    val host = request?.url?.host ?: ""
                    if (response != null && response.statusCode in 400..599 &&
                        host.contains("google")
                    ) {
                        android.util.Log.e("LensDiag", "HTTP ${response.statusCode} ${response.reasonPhrase} ${request?.url}")
                    }
                }
                
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    // Once the engine's results replaced the upload page, drop that page from
                    // history: going back to it would post the image again.
                    if (view != null && view.tag == DIRECT_UPLOAD_TAG && view.copyBackForwardList().size > 1) {
                        view.clearHistory()
                        view.tag = null
                    }
                    clearRefreshIfDone(view)
                    // Lens loads its result tabs via async RPCs after page finish.
                    // Snapshot the network + DOM state so silent failures are visible.
                    if (url != null && url.contains("google.") && view != null) {
                        val v = view
                        installNetDiag(v)
                        v.postDelayed({
                            try {
                                val resJs = """
                                    (function() {
                                        try {
                                            var noise = ['xjs', '/log', 'gen_204', 'client_204', 'folsrch', 'sprites', '.css', '.woff', '.ttf'];
                                            var r = performance.getEntriesByType('resource')
                                                .filter(function(e) {
                                                    var n = e.name;
                                                    var host = n.indexOf('google') >= 0 || n.indexOf('gstatic') >= 0;
                                                    var bad = noise.some(function(s) { return n.indexOf(s) >= 0; });
                                                    return host && !bad;
                                                })
                                                .slice(-40)
                                                .map(function(e) { return (e.responseStatus || '?') + ' ' + e.name.split('?')[0].slice(0, 110); })
                                                .join(String.fromCharCode(10));
                                            return r || 'NO_GOOGLE_RESOURCES';
                                        } catch (err) { return 'SNAP_ERR ' + err; }
                                    })()
                                """.trimIndent()
                                v.evaluateJavascript(resJs) { r ->
                                    android.util.Log.d("LensDiag", "GOOGLE_RES $r")
                                }
                                val envJs = """
                                    (function() {
                                        try {
                                            var d = {
                                                ua: (navigator.userAgent || '').slice(0, 110),
                                                brands: navigator.userAgentData ? navigator.userAgentData.brands : 'NO_UADATA',
                                                mobile: navigator.userAgentData ? navigator.userAgentData.mobile : '?',
                                                platform: navigator.userAgentData ? navigator.userAgentData.platform : '?',
                                                chrome: typeof window.chrome === 'undefined' ? 'UNDEFINED' : Object.keys(window.chrome).join(','),
                                                webdriver: navigator.webdriver,
                                                cookies: (document.cookie || '').slice(0, 300)
                                            };
                                            return JSON.stringify(d);
                                        } catch (err) { return 'ENV_ERR ' + err; }
                                    })()
                                """.trimIndent()
                                v.evaluateJavascript(envJs) { r ->
                                    android.util.Log.d("LensDiag", "GOOGLE_ENV $r")
                                }
                                val bodyJs = """
                                    (function() {
                                        try {
                                            var txt = (document.body.innerText || '').replace(/\s+/g, ' ').slice(0, 450);
                                            return location.href.slice(0, 250) + ' >> ' + document.title + ' >> ' + txt;
                                        } catch (err) { return 'SNAP_ERR ' + err; }
                                    })()
                                """.trimIndent()
                                v.postDelayed({
                                    try {
                                        v.evaluateJavascript(bodyJs) { r ->
                                            android.util.Log.d("LensDiag", "GOOGLE_BODY $r")
                                        }
                                        android.util.Log.d("LensDiag", "GOOGLE_COOKIES ${android.webkit.CookieManager.getInstance().getCookie("https://lens.google.com")}")
                                    } catch (e: Exception) { android.util.Log.e("LensDiag", "snap failed", e) }
                                }, 3000)
                            } catch (e: Exception) {
                                android.util.Log.e("LensDiag", "snapshot failed", e)
                            }
                        }, 4000)
                    }
                    // Inject dark mode CSS if enabled
                    if (isDarkMode) {
                        val darkModeCSS = """
                            (function() {
                                var style = document.createElement('style');
                                style.innerHTML = `
                                    html { filter: invert(1) hue-rotate(180deg) !important; background: #000 !important; }
                                    img, video, [style*="background-image"] { filter: invert(1) hue-rotate(180deg) !important; }
                                `;
                                document.head.appendChild(style);
                            })()
                        """.trimIndent()
                        view?.evaluateJavascript(darkModeCSS, null)
                        android.util.Log.d("SearchAndTranslate", "Dark mode CSS injected for: $url")
                    }
                }
            }
            webChromeClient = object : android.webkit.WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage?): Boolean {
                    val msg = consoleMessage?.message() ?: return super.onConsoleMessage(consoleMessage)
                    val isNet = msg.contains("NET ") || msg.contains("NETBODY")
                    val isGoogleSrc = consoleMessage.sourceId()?.contains("google") == true
                    when {
                        consoleMessage.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR ->
                            android.util.Log.e("LensDiag", "JS $msg @${consoleMessage.sourceId()}:${consoleMessage.lineNumber()}")
                        consoleMessage.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.WARNING && (isNet || isGoogleSrc) ->
                            android.util.Log.w("LensDiag", "JSW $msg")
                    }
                    return super.onConsoleMessage(consoleMessage)
                }
            }
            isNestedScrollingEnabled = true
            setOnTouchListener { v, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        v.parent.requestDisallowInterceptTouchEvent(true)
                    }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                        v.parent.requestDisallowInterceptTouchEvent(false)
                    }
                }
                false
            }
        }
    }

    // Closes the results completely and brings a circle from before the search back.
    fun closeResults() {
        // The sheet slides down first (like the share sheet on Back); then the selection
        // ends, so its toolbar doesn't linger over the bottom controls.
        scope.launch {
            scaffoldState.bottomSheetState.hide()
            selectionRect = null
            selectedBitmap = null
            textSearchQuery = null
            isSearching = false
            selectionAnim.snapTo(0f)
            restoreCircle()
        }
    }

    // Swiping the results down closes them like Close/Back; otherwise the finished search
    // stayed active and a new circle wasn't treated as one (Close unframed, closing all).
    LaunchedEffect(scaffoldState.bottomSheetState.currentValue) {
        if (scaffoldState.bottomSheetState.currentValue == androidx.compose.material3.SheetValue.Hidden &&
            selectedBitmap != null
        ) {
            closeResults()
        }
    }

    // Leaving the overlay (Home, recents, another app) closes an open language picker,
    // whose window would otherwise stay on screen.
    val pickerLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(pickerLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                a11yTranslator()?.dismissTranslatePicker()
                com.fuzzyfly0.searchandtranslate.AssistantTranslateOverlay.dismissPicker()
            }
        }
        pickerLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { pickerLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Back from the Translator settings: translate the same capture again, with the new
    // settings. A newer capture (the overlay was reopened meanwhile) drops the return.
    val overlayLifecycleState by pickerLifecycleOwner.lifecycle.currentStateFlow.collectAsState()
    LaunchedEffect(overlayLifecycleState) {
        if (overlayLifecycleState != androidx.lifecycle.Lifecycle.State.RESUMED) return@LaunchedEffect
        val (bmp, region) = settingsReturn ?: return@LaunchedEffect
        settingsReturn = null
        if (bmp !== screenshot) return@LaunchedEffect
        if (region != null) startLassoTranslate(bmp, region) else startFullTranslate(bmp)
    }

    // Back Handler Logic
    BackHandler(enabled = true) {
        if (isTranslatorMode) {
            // An open language picker closes first; the translation stays.
            if (a11yTranslator()?.dismissTranslatePicker() == true ||
                com.fuzzyfly0.searchandtranslate.AssistantTranslateOverlay.dismissPicker()
            ) return@BackHandler
            // Selecting text in the translation: Back only ends the selection.
            if (a11yTranslator()?.exitTranslateSelect() == true ||
                com.fuzzyfly0.searchandtranslate.AssistantTranslateOverlay.exitSelect()
            ) return@BackHandler
            // Only the translate pill animates out; the translation then goes at once.
            val service = a11yTranslator()
            if (service != null) {
                service.closeTranslateOverlayAnimated()
            } else {
                com.fuzzyfly0.searchandtranslate.AssistantTranslateOverlay.closeAnimated()
            }
            return@BackHandler
        }
        val currentWebView = webViews[selectedEngine]
        val resultsVisible = scaffoldState.bottomSheetState.currentValue != androidx.compose.material3.SheetValue.Hidden
        if (resultsVisible && currentWebView != null && currentWebView.canGoBack()) {
            currentWebView.goBack()
        } else if (resultsVisible) {
            // One Back closes the results completely (expanded or peeking).
            closeResults()
        } else if (selectionRect != null || pendingChoiceRegion != null || currentPathPoints.isNotEmpty()) {
            // A circled area (or the Search | Translate chooser) without results:
            // Back drops the selection instead of closing the whole overlay.
            selectionRect = null
            selectedBitmap = null
            pendingChoiceRegion = null
            isSearching = false
            currentPathPoints.clear()
            scope.launch { selectionAnim.snapTo(0f) }
        } else if (wordSelected) {
            restoreWordSelection = null
            wordSelectionClearSignal++
        } else {
            animatedClose()
        }
    }

    // Back gesture while translating: the system's edge arrow is drawn BELOW accessibility
    // overlays, so the translation windows are hidden (at once, no fade) while the gesture
    // runs and the arrow stays visible. The pill stays and slides out when the gesture
    // completes; a cancelled gesture brings everything back.
    // Assistant mode hosts the chrome in this activity (below the arrow): plain BackHandler.
    // In-window chrome (assistant window, no accessibility): below the arrow, so nothing
    // has to make way; only the language sheet follows the gesture.
    PredictiveBackHandler(enabled = isTranslatorMode) { progress ->
        val service = a11yTranslator()
        val inWindow = com.fuzzyfly0.searchandtranslate.AssistantTranslateOverlay
        val pickerOpen = if (service != null) service.isTranslatePickerShowing() else inWindow.isPickerShowing()
        // Selecting text: the gesture only ends the selection, the translation stays.
        val selecting = if (service != null) service.isTranslateSelecting() else inWindow.isSelecting()
        try {
            var hidden = false
            progress.collect {
                // The language sheet stays still during the gesture, like the share sheet,
                // and slides out on Back (only the sheet closes).
                if (!pickerOpen && !selecting && service != null && !hidden) {
                    hidden = true
                    service.setTranslatorGestureAlpha(0f)
                }
            }
            if (pickerOpen) {
                if (service != null) service.dismissTranslatePicker() else inWindow.dismissPicker()
                return@PredictiveBackHandler
            }
            if (selecting) {
                if (service != null) service.exitTranslateSelect() else inWindow.exitSelect()
                return@PredictiveBackHandler
            }
            if (service != null) service.closeTranslateOverlayAnimated() else inWindow.closeAnimated()
        } catch (e: java.util.concurrent.CancellationException) {
            if (!pickerOpen && !selecting) service?.setTranslatorGestureAlpha(1f)
            throw e
        }
    }

    Surface(
        modifier = Modifier.graphicsLayer { alpha = if (hideOverlay) 0f else 1f },
        color = Color.Transparent,
        tonalElevation = 0.dp
    ) {
        // Search sheet opens and closes at the language sheet's (share sheet's) pace.
        SheetMotionTheme {
        androidx.compose.material3.BottomSheetScaffold(
            scaffoldState = scaffoldState,
            // Opens as high as the share sheet (about 77 % of the screen).
            sheetPeekHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp * 0.77f),
            containerColor = Color.Transparent,
            sheetContainerColor = Color.Transparent,
            sheetContentColor = MaterialTheme.colorScheme.onSurface,
            sheetDragHandle = null,
            sheetSwipeEnabled = true,
            sheetContent = {
                // Bottom Sheet Content (Results)
                // Background tracks the loaded page's own background color so the
                // tab strip matches the webpage instead of Material surface colors.
                // Opens at the peek height (77 %, like the share sheet); pulled up it grows to
                // just below the status bar, like the share sheet.
                // Fixed height (window minus status bar): the sheet's own insets handling made
                // a fill-max-height sheet go up under the status bar.
                // Top inset as the window has it: status bar including a camera cutout (the
                // share sheet stops right below it).
                val sheetRootInsets = androidx.compose.ui.platform.LocalView.current.rootWindowInsets
                val sheetMaxHeight = with(density) {
                    val statusBarId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
                    val statusBarPx = maxOf(
                        sheetRootInsets?.getInsets(
                            android.view.WindowInsets.Type.statusBars() or android.view.WindowInsets.Type.displayCutout()
                        )?.top ?: 0,
                        androidx.compose.foundation.layout.WindowInsets.statusBars.getTop(density),
                        if (statusBarId != 0) context.resources.getDimensionPixelSize(statusBarId) else 0,
                    )
                    (androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height - statusBarPx).toDp()
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sheetMaxHeight)
                        .background(pageBackgroundColor, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                ) {
                // Drag handle, as on the system share sheet: shows the results can be pulled
                // down; light or dark to stay visible on the page's own background.
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 8.dp, bottom = 4.dp)
                        .size(width = 68.dp, height = 4.dp)
                        .background(
                            if (pageBackgroundColor.luminance() < 0.5f) Color.White.copy(alpha = 0.4f)
                            else Color.Black.copy(alpha = 0.3f),
                            RoundedCornerShape(2.dp),
                        )
                )

                // Header: engine tabs + Share / Save for the searched area, so they stay
                // reachable while the sheet covers the selection toolbar.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                // Engine tabs spread evenly over the full width (no Share / Close: the sheet
                // closes by dragging it down or with Back), as filled buttons like the share
                // sheet's Personal / Work switch: the selected one light (primary), the others
                // surfaceBright (measured on the share sheet: near white in light mode, dark grey
                // in dark mode); 36dp high, 12dp corners, 8dp apart.
                Row(
                    modifier = Modifier
                        .weight(1f)
                        // As around the share sheet's buttons: 16dp above (from the handle),
                        // 13dp below, 10dp at the sides, 8dp between.
                        .padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 13.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // System palette, like the share sheet and the language sheet (no app
                    // accent); light or dark after the page background.
                    val tabDark = pageBackgroundColor.luminance() < 0.5f
                    val tabScheme = remember(context, tabDark) {
                        when {
                            Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> null
                            tabDark -> androidx.compose.material3.dynamicDarkColorScheme(context)
                            else -> androidx.compose.material3.dynamicLightColorScheme(context)
                        }
                    } ?: MaterialTheme.colorScheme
                    activeEngines.forEach { engine ->
                        val selected = selectedEngine == engine
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) tabScheme.primary else tabScheme.surfaceBright)
                                .clickable { selectedEngine = engine },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                engine.getDisplayName(context),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    // Same font and weight as the share sheet's buttons.
                                    fontFamily = shareSheetMediumFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                ),
                                maxLines = 1,
                                color = if (selected) tabScheme.onPrimary else tabScheme.onSurface
                            )
                        }
                    }
                }
                }

                // Reset everything when bitmap changes (new area selected)
                LaunchedEffect(selectedBitmap, textSearchQuery) {
                    encodedImage = null
                    refreshingEngine = null
                    searchUrl = null
                    preloadedUrls.clear()
                    initializedEngines.clear() // Reset smart loading
                    // Do NOT destroy webviews here to keep them cached if possible? 
                    // PROBABLY safer to destroy to avoid stale state from previous searches.
                    webViews.values.forEach { 
                        it.stopLoading()
                        it.clearHistory()
                        it.clearCache(true)
                        it.loadUrl("about:blank")
                        it.destroy() 
                    }
                    webViews.clear()
                }

                LaunchedEffect(selectedBitmap, textSearchQuery) {
                    val bitmap = selectedBitmap
                    val query = textSearchQuery
                    if (bitmap != null) {
                        isLoading = true
                        
                        // Opens at the peek height (as high as the share sheet); drag up for more.
                        scope.launch { scaffoldState.bottomSheetState.partialExpand() }

                        if (query != null) {
                            // Text search: each tab opens the engine's results for the text.
                            activeEngines.forEach { engine ->
                                preloadedUrls[engine] = engine.textSearchUrl(query)
                            }
                        } else if (encodedImage == null) {
                            encodedImage = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                ImageSearchUploader.encode(bitmap)
                            }
                        }
                        if (query == null) activeEngines.forEach { engine ->
                            if (!preloadedUrls.containsKey(engine)) {
                                preloadedUrls[engine] = ImageSearchUploader.placeholderUrl(engine)
                            }
                        }

                        // 3. Set initial URL
                        if (preloadedUrls.containsKey(selectedEngine)) {
                             searchUrl = preloadedUrls[selectedEngine]
                        }
                        
                        // 4. SMART LOADING SEQUENCE
                        // First, ensure selected engine is initialized
                        if (!initializedEngines.contains(selectedEngine)) {
                            initializedEngines.add(selectedEngine)
                        }
                        
                        isLoading = false
                        
                        // Then, load others sequentially
                        scope.launch {
                            activeEngines.forEach { engine ->
                                if (engine != selectedEngine) {
                                    delay(300) // Reduced from 800ms for faster loading
                                    if (!initializedEngines.contains(engine)) {
                                        initializedEngines.add(engine)
                                    }
                                }
                            }
                        }
                    }
                }
                
                // Update searchUrl when engine changes
                LaunchedEffect(selectedEngine, preloadedUrls) {
                    if (preloadedUrls.containsKey(selectedEngine)) {
                        searchUrl = preloadedUrls[selectedEngine]
                    }
                }

                // Memory Optimization: REMOVED Aggressive Cleanup
                // User Requirement: "dont refresh tabs when user switch tabs keep them in background"
                // We keep them alive.
                /* 
                LaunchedEffect(selectedEngine) {
                     // ... (Cleanup logic removed)
                }
                */

                PullToRefreshBox(
                    isRefreshing = refreshingEngine != null,
                    onRefresh = {
                        val wv = webViews[selectedEngine]
                        if (wv != null) {
                            refreshingEngine = selectedEngine
                            wv.reload()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Show loading only if the SELECTED engine isn't ready or just starting
                    if (isLoading || (preloadedUrls.containsKey(selectedEngine) && !webViews.containsKey(selectedEngine))) {
                         // We delay showing the loader slightly to avoid flicker if WebView attaches instantly
                        var showLoader by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) {
                            kotlinx.coroutines.delay(100)
                            showLoader = true
                        }
                        
                        if (showLoader || isLoading) {
                             Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                ContainedLoadingIndicatorSample()
                             }
                        }
                    }

                    // Dynamic Settings Update (User Agent etc) - Now handled at top level
                    // Cleanup on Dispose
                    DisposableEffect(Unit) {
                        onDispose {
                            webViews.values.forEach { 
                                it.stopLoading()
                                it.clearHistory()
                                it.clearCache(true)
                                it.loadUrl("about:blank")
                                it.destroy() 
                            }
                            webViews.clear()
                        }
                    }

                    // Render WebViews
                    activeEngines.forEach { engine ->
                         // Logic: Render if it's in the initialized set (Smart Loading)
                         // This ensures we don't load everything at once, but once loaded, we keep it.
                         if (initializedEngines.contains(engine) && preloadedUrls.containsKey(engine)) {
                             val url = preloadedUrls[engine]!!
                             val isSelected = (engine == selectedEngine)
                             
                             androidx.compose.runtime.key(engine) {
                                AndroidView(
                                    factory = { ctx ->
                                        if (webViews.containsKey(engine)) {
                                            // Should not happen with key(), but safety check
                                            val v = webViews[engine]!!
                                            (v.parent as? ViewGroup)?.removeView(v)
                                            v
                                        } else {
                                            val webView = createWebView(ctx, engine)
                                            // Apply current settings
                                             if (isDesktop(engine)) {
                                                 webView.settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                                             }
                                            
                                            webViews[engine] = webView
                                            val image = encodedImage
                                            if (url.startsWith(ImageSearchUploader.DIRECT_UPLOAD_PREFIX) && image != null) {
                                                // Post the image straight to the engine's upload form.
                                                val (base, html) = ImageSearchUploader.uploadPage(
                                                    engine, image,
                                                    ImageSearchUploader.languageOverride ?: java.util.Locale.getDefault().language
                                                )
                                                webView.tag = DIRECT_UPLOAD_TAG
                                                webView.loadDataWithBaseURL(base, html, "text/html", "utf-8", null)
                                            } else {
                                                webView.loadUrl(url)
                                            }
                                            webView
                                        }
                                    },
                                    update = { webView ->
                                        if (!url.startsWith(ImageSearchUploader.DIRECT_UPLOAD_PREFIX) &&
                                            webView.url != url && url != webView.originalUrl
                                        ) {
                                            webView.loadUrl(url)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(if (isSelected) 1f else 0f)
                                        .graphicsLayer { 
                                            alpha = if (isSelected) 1f else 0f 
                                        }
                                )
                             }
                        }
                    }
                }
            }
        }
    ) { _ ->
        // Root Box
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent) // Changed from Black to Transparent
        ) {
            // Close button for Copy Mode (Top Left)

            // 1. Screenshot Layer
            if (screenshot != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Letterbox bars behind the Fit image are solid black, not see-through.
                        .background(Color.Black)
                        // View size for the image-fit mapping (crop-to-search, chips).
                        .onSizeChanged { canvasSizePx = it }
                ) {
                    Image(
                        bitmap = screenshot.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_screenshot),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )


                    // Tint Overlay (Punch-out style) — dimmed during normal CTS use,
                    // hidden in translator mode so the frozen backdrop stays undimmed.
                    // The Canvas renders to its OWN offscreen buffer: BlendMode.Clear then
                    // erases only the tint (the hole), while the image underneath — drawn in
                    // the parent, a separate buffer — stays intact and shows through the hole.
                    // (Offscreen on the parent Box would share one buffer: Clear would erase
                    // the image too and the hole would punch through to the black window.)
                    Canvas(modifier = Modifier.fillMaxSize().graphicsLayer {
                        alpha = if (isTranslatorMode) 0f else 1f
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                    }) {
                        // Grey scrim over the frozen screen; only the selection stays clear.
                        drawRect(Color.Black.copy(alpha = 0.55f))
                        
                        // 2. Clear selection area if it exists
                        if (selectionRect != null && selectionAnim.value > 0f) {
                            val rect = selectionRect!!
                            val progress = selectionAnim.value
                            val holeRect = androidx.compose.ui.geometry.Rect(
                                rect.left.toFloat(), 
                                rect.top.toFloat(), 
                                rect.right.toFloat(), 
                                rect.bottom.toFloat()
                            )
                            
                            // Punch the hole
                            drawRoundRect(
                                color = Color.Transparent,
                                topLeft = holeRect.topLeft,
                                size = holeRect.size,
                                cornerRadius = CornerRadius(min(48f, min(holeRect.width, holeRect.height) / 2f)),
                                blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                            )
                        }
                    }
                }
            }

            // 3. Drawing Canvas (Interactive Layer); while a circled area is translated it
            // keeps showing that circle's brackets.
            if (!isTranslatorMode || translatedRegion != null) {                Canvas(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Draw current path (Real-time)
                    if (currentPathPoints.size > 1) {
                        val path = Path().apply {
                            moveTo(currentPathPoints.first().x, currentPathPoints.first().y)
                            for (i in 1 until currentPathPoints.size) {
                                lineTo(currentPathPoints[i].x, currentPathPoints[i].y)
                            }
                        }
                        
                        drawPath(
                            path = path,
                            color = Color.White,
                            style = Stroke(width = 12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Draw Lens Animation (Rounded Corner Brackets). In the assistant window a
                    // translated circle's brackets are drawn on the layer above the
                    // translation instead (see below), so it can't cover them.
                    val selRect = selectionRect
                    if (selRect != null && !(isTranslatorMode && topLayer != null)) {
                        // The circle keeps its size while translating: the translated cutout
                        // is inset inside it (see startLassoTranslate), so nothing covers it.
                        drawCircleBrackets(selRect, selectionAnim.value, 0f)
                    }
                }

            }

            // Circle-draw gestures + instant OCR overlays. The drag detector is the PARENT of
            // the word overlay, not a lower sibling: an ancestor is always in the hit path, the
            // child sees events first (taps and handle-drags stay with text selection, since it
            // consumes them), and plain drags fall through to circle drawing — the same
            // container/overlay split the translator module uses for pan vs. word selection.
            if (!isTranslatorMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { beginCircleDrag(it) },
                                onDrag = { change, _ -> moveCircleDrag(change) },
                                onDragEnd = { endCircleDrag() },
                                onDragCancel = { cancelCircleDrag() },
                            )
                        }
                ) {
                    if (screenshot != null) {
                        val words = instantWords
                        if (words != null) {
                            WordSelectionOverlay(
                                words = words.sourceWords,
                                imageWidth = words.imageWidth,
                                imageHeight = words.imageHeight,
                                modifier = Modifier.fillMaxSize(),
                                onSelectionChanged = { selected ->
                                    wordSelected = selected
                                    // Mutually exclusive with the drawn circle: selecting
                                    // text drops the frame (and its crop) so only one stays.
                                    if (selected && selectionRect != null) {
                                        selectionRect = null
                                        selectedBitmap = null
                                        pendingChoiceRegion = null
                                    }
                                },
                                clearSelectionSignal = wordSelectionClearSignal,
                                // Own Copy / Select all bar in the pill's style (below), not
                                // Android's floating bar with system colours.
                                showActionBar = false,
                                selectAllSignal = wordSelectAllSignal,
                                onSelectedTextChanged = { selectedWordsText = it },
                                onSelectionBoundsChanged = { selectedWordsBounds = it },
                                ignoreTapAt = { p ->
                                    pillBoundsInRoot?.contains(p) == true || textBarBoundsInRoot?.contains(p) == true
                                },
                                initialSelection = restoreWordSelection,
                                onSelectionRangeChanged = { range ->
                                    wordSelectionRange = range
                                    // Another selection made: nothing left to restore. (Clearing it
                                    // for the translation keeps the one to restore.)
                                    if (range != null && range != restoreWordSelection) restoreWordSelection = null
                                },
                            )
                            // Copy / Select all over the selected text, styled like the pill.
                            val bounds = selectedWordsBounds
                            val vw = canvasSizePx.width.toFloat()
                            val vh = canvasSizePx.height.toFloat()
                            val sc = if (vw > 0f) min(vw / words.imageWidth, vh / words.imageHeight) else 1f
                            val ox = (vw - words.imageWidth * sc) / 2f
                            val oy = (vh - words.imageHeight * sc) / 2f
                            val circleRegion = pendingChoiceRegion
                            val showBar = canvasSizePx.width > 0 && !isSearching && !isTranslatorMode
                            if (showBar && wordSelected && bounds != null) {
                                PillStyleTextBar(
                                    anchorTop = bounds.top * sc + oy,
                                    anchorBottom = bounds.bottom * sc + oy,
                                    anchorCenterX = ((bounds.left + bounds.right) / 2f) * sc + ox,
                                    viewWidth = vw,
                                    viewHeight = vh,
                                    bottomLimit = pillBoundsInRoot?.top ?: vh,
                                    onBounds = { textBarBoundsInRoot = it },
                                    items = listOf(
                                        stringResource(R.string.label_copy) to {
                                            dev.davidv.translator.ui.components.SelectionTextActions.copy(context, selectedWordsText)
                                            lastCopiedKey = "words:$wordSelectionRange"
                                        },
                                        stringResource(R.string.label_select_all) to { wordSelectAllSignal++ },
                                    ),
                                    onTap = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) },
                                    // Copy is off once that text is copied (until the selection changes);
                                    // Select all is off when everything is selected.
                                    disabled = buildSet {
                                        if (lastCopiedKey == "words:$wordSelectionRange") add(stringResource(R.string.label_copy))
                                        if (wordSelectionRange == 0..(words.sourceWords.size - 1)) add(stringResource(R.string.label_select_all))
                                    },
                                    // ⋮: Share the selected text (through the overlay host, so the
                                    // overlay comes back when the share sheet is cancelled).
                                    overflow = listOf(
                                        stringResource(R.string.label_share) to {
                                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(android.content.Intent.EXTRA_TEXT, selectedWordsText)
                                            }
                                            val chooser = android.content.Intent.createChooser(send, null)
                                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                            val host = overlayHost
                                            if (host != null) host.startChooser(chooser)
                                            else dev.davidv.translator.ui.components.SelectionTextActions.share(context, selectedWordsText)
                                        },
                                    ),
                                )
                            } else if (showBar && circleRegion != null && selectionRect != null && selectedBitmap == null) {
                                // A circled area: Copy and Save it as an image.
                                val rect = selectionRect!!
                                val shot = screenshot
                                val copyLabel = stringResource(R.string.label_copy)
                                val saveLabel = stringResource(R.string.label_save)
                                PillStyleTextBar(
                                    anchorTop = rect.top.toFloat(),
                                    anchorBottom = rect.bottom.toFloat(),
                                    anchorCenterX = rect.exactCenterX(),
                                    viewWidth = vw,
                                    viewHeight = vh,
                                    bottomLimit = pillBoundsInRoot?.top ?: vh,
                                    onBounds = { textBarBoundsInRoot = it },
                                    items = buildList {
                                        add(copyLabel to {
                                            if (shot != null) scope.launch {
                                                lastCopiedKey = "circle:$circleRegion"
                                                val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                    ImageUtils.copyImageToClipboard(context, ImageUtils.cropBitmap(shot, circleRegion))
                                                }
                                                // A failed copy can be tried again.
                                                if (!ok) lastCopiedKey = null
                                            }
                                        })
                                        add(saveLabel to {
                                            if (shot != null) scope.launch {
                                                lastSavedRegion = android.graphics.Rect(circleRegion)
                                                val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                    runCatching {
                                                        ImageUtils.saveToGallery(context, ImageUtils.cropBitmap(shot, circleRegion))
                                                    }.getOrDefault(false)
                                                }
                                                // A failed save can be tried again.
                                                if (!ok) lastSavedRegion = null
                                                android.widget.Toast.makeText(
                                                    context,
                                                    context.getString(if (ok) R.string.toast_area_saved else R.string.toast_area_save_failed),
                                                    android.widget.Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        })
                                    },
                                    onTap = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) },
                                    // Same area already saved / copied: off until the circle changes.
                                    disabled = buildSet {
                                        if (lastSavedRegion == circleRegion) add(saveLabel)
                                        if (lastCopiedKey == "circle:$circleRegion") add(copyLabel)
                                    },
                                    // ⋮: Share the circled area as an image.
                                    overflow = listOf(stringResource(R.string.label_share) to { shareSelection() }),
                                )
                            } else {
                                textBarBoundsInRoot = null
                            }
                        } else if (!instantOcrDone) {
                            instantRegions?.let { regions ->
                                ScanAnimationOverlay(
                                    regions = regions,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }

            // 4. Header (Top)
            androidx.compose.animation.AnimatedVisibility(
                visible = isUIVisible && !isTranslatorMode,
                enter = androidx.compose.animation.slideInVertically(
                    initialOffsetY = { -it }, // Commence au-dessus de l'écran (-100%)
                    animationSpec = tween(500, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                ),
                modifier = Modifier.align(Alignment.TopCenter).zIndex(2000f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 4.dp, start = 16.dp, end = 16.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // No engine name above the results: the tabs already show it.

                }
            }

            // 5. Bottom Bar — Material 3 Expressive two-row card
            androidx.compose.animation.AnimatedVisibility(
                visible = isUIVisible && !(isTranslatorMode && translateToolbarShown),
                // Handing over to / back from the translate toolbar in the same place:
                // no movement, the buttons cross-fade instead.
                enter = if (isTranslatorMode || pillHandover) androidx.compose.animation.EnterTransition.None else slideInVertically(
                    initialOffsetY = { it }, // slides up from below
                    animationSpec = tween(300, easing = androidx.compose.animation.core.CubicBezierEasing(0f, 0f, 0.2f, 1f))
                ) + fadeIn(animationSpec = tween(300)),
                exit = if (isTranslatorMode || pillHandover) androidx.compose.animation.ExitTransition.None else slideOutVertically(
                    targetOffsetY = { it }, // slides back down
                    animationSpec = tween(200, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 1f, 1f))
                ) + fadeOut(animationSpec = tween(200)),
                modifier = Modifier.align(Alignment.BottomCenter).zIndex(2000f)
            ) {
                // ── Outer card container ──────────────────────────────────────────
                // Same width as the translate pills: 60 % of the full display width, not of
                // this window's (possibly narrower) width.
                val pillWidth = with(density) {
                    (context.resources.displayMetrics.widthPixels * 0.6f).toDp()
                }
                val pillTextColor = pillText()
                androidx.compose.material3.Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        // Same bottom offset as the translate pill: navigation bar (or a
                        // bottom cutout) + 16dp, so both pills sit at the same height.
                        .windowInsetsPadding(
                            androidx.compose.foundation.layout.WindowInsets.navigationBars
                                .union(androidx.compose.foundation.layout.WindowInsets.displayCutout)
                                .only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom)
                        )
                        .padding(vertical = 16.dp)
                        .requiredWidth(pillWidth)
                        .onGloballyPositioned { pillBoundsInRoot = it.boundsInRoot() },
                    shape = RoundedCornerShape(28.dp),
                    // The standard light / dark surface of Android's text selection toolbar
                    // (as in the Google app), opaque with a soft shadow.
                    color = pillFill(),
                    shadowElevation = PillElevation,
                ) {
                    // Three text buttons spread over the pill: Search, Translate, Close.
                    val buttonSize = 44.dp
                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                        @Composable
                        fun androidx.compose.foundation.layout.RowScope.BottomBarButton(
                            label: String,
                            enabled: Boolean = true,
                            onClick: () -> Unit,
                        ) {
                            PillTextButton(
                                label = label,
                                color = pillTextColor,
                                enabled = enabled,
                                modifier = Modifier.weight(1f).height(buttonSize),
                            ) {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                onClick()
                            }
                        }

                        // A circled area waiting for an action: Search / Translate act on it.
                        val circleRegion = pendingChoiceRegion
                        val circleShown = circleRegion != null && selectionRect != null && selectedBitmap == null

                        Row(
                            modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = pillButtonsAlpha },
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (wordSelected) {
                                // Search: the usual results sheet, searching the selected text.
                                BottomBarButton(
                                    stringResource(R.string.label_search),
                                    enabled = selectedWordsText.isNotBlank() && screenshot != null,
                                ) {
                                    val shot = screenshot ?: return@BottomBarButton
                                    textSearchQuery = selectedWordsText.trim()
                                    selectedBitmap = shot
                                    isSearching = true
                                }
                                // Translate the selected text in place (its bounds, a little padded).
                                BottomBarButton(
                                    stringResource(R.string.label_translate),
                                    enabled = selectedWordsBounds != null && screenshot != null,
                                ) {
                                    val shot = screenshot
                                    val bounds = selectedWordsBounds
                                    if (shot != null && bounds != null) {
                                        // An even margin around the text, in proportion to it (half a line).
                                        val pad = maxOf(16, bounds.height() / 2)
                                        val region = android.graphics.Rect(
                                            (bounds.left - pad).coerceAtLeast(0),
                                            (bounds.top - pad).coerceAtLeast(0),
                                            (bounds.right + pad).coerceAtMost(shot.width),
                                            (bounds.bottom + pad).coerceAtMost(shot.height),
                                        )
                                        // Back from the translation brings this selection back.
                                        restoreWordSelection = wordSelectionRange
                                        // If OCR can't tell the script of this small area, the
                                        // translation falls back to the selected text's language.
                                        runCatching {
                                            (context.applicationContext as TranslatorApplication)
                                                .translationCoordinator.sourceTextHint = selectedWordsText
                                        }
                                        startLassoTranslate(shot, region)
                                    }
                                }
                            } else {
                                // Search: the circle if one is on screen, otherwise the whole screen.
                                BottomBarButton(stringResource(R.string.label_search)) { searchNow() }
                                // Translate: the circle if one is on screen, otherwise the whole screen.
                                BottomBarButton(stringResource(R.string.label_translate)) {
                                    val shot = screenshot
                                    if (shot == null) {
                                        showMissingCaptureSettings()
                                        return@BottomBarButton
                                    }
                                    if (circleShown && circleRegion != null) {
                                        startLassoTranslate(shot, circleRegion)
                                        return@BottomBarButton
                                    }
                                    startFullTranslate(shot)
                                }
                            }
                            // Close always closes the overlay, also with a circle or selected text
                            // (Back still drops just the circle or selection).
                            BottomBarButton(stringResource(R.string.cd_close)) { animatedClose() }
                        }
                    }
                }
            }




        // Input shield while the translator overlay owns the screen: consumes touches so
        // the hidden chrome underneath can't be tapped (module windows sit above this).
        if (isTranslatorMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(4000f)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
            )
        }

    }
}
        }
}
}


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@androidx.compose.ui.tooling.preview.Preview
@androidx.compose.runtime.Composable
fun ContainedLoadingIndicatorSample() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.material3.ContainedLoadingIndicator()
    }
}

/**
 * The circle's rounded corner brackets (plus the flash while they appear), [outset] px
 * outside [rect]. Nothing for a whole-screen selection: that would draw a light frame
 * along the screen edge.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCircleBrackets(
    rect: android.graphics.Rect,
    progress: Float,
    outset: Float,
) {
    val wholeScreen = rect.left <= 0 && rect.top <= 0 &&
        rect.right >= size.width.toInt() && rect.bottom >= size.height.toInt()
    if (wholeScreen || progress <= 0f) return
    val left = rect.left.toFloat() - outset
    val top = rect.top.toFloat() - outset
    val right = rect.right.toFloat() + outset
    val bottom = rect.bottom.toFloat() + outset
    val width = right - left
    val height = bottom - top
    // Constant corner look for every frame size: fixed radius and fixed
    // arm length (what a small square frame used to draw), clamped only
    // so frames smaller than the radius/arm still render correctly.
    val maxRadius = min(width, height) / 2f
    val cornerRadius = min(48f, maxRadius)
    val armLength = max(cornerRadius, min(64f, maxRadius))

    // Top Left
    val tlPath = Path().apply {
        moveTo(left, top + armLength)
        lineTo(left, top + cornerRadius)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(left, top, left + 2 * cornerRadius, top + 2 * cornerRadius),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(left + armLength, top)
    }
    // Top Right
    val trPath = Path().apply {
        moveTo(right - armLength, top)
        lineTo(right - cornerRadius, top)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(right - 2 * cornerRadius, top, right, top + 2 * cornerRadius),
            startAngleDegrees = 270f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(right, top + armLength)
    }
    // Bottom Right
    val brPath = Path().apply {
        moveTo(right, bottom - armLength)
        lineTo(right, bottom - cornerRadius)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(right - 2 * cornerRadius, bottom - 2 * cornerRadius, right, bottom),
            startAngleDegrees = 0f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(right - armLength, bottom)
    }
    // Bottom Left
    val blPath = Path().apply {
        moveTo(left + armLength, bottom)
        lineTo(left + cornerRadius, bottom)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(left, bottom - 2 * cornerRadius, left + 2 * cornerRadius, bottom),
            startAngleDegrees = 90f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(left, bottom - armLength)
    }

    val bracketAlpha = progress
    val bracketStroke = Stroke(width = 12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    
    // Draw Brackets (Solid White)
    listOf(tlPath, trPath, brPath, blPath).forEach { p ->
        drawPath(p, Color.White, style = bracketStroke, alpha = bracketAlpha)
    }
    
    // Optional: Flash effect inside
     drawRoundRect(
        color = Color.White,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(cornerRadius),
        style = Stroke(width = 4f),
        alpha = (1f - progress) * 0.5f
     )
}

/**
 * The share sheet's button font: its family at weight 500. A FontFamily made from a
 * single Typeface doesn't change weight, so the medium face is created here.
 */
private val shareSheetMediumFontFamily = androidx.compose.ui.text.font.FontFamily(
    android.graphics.Typeface.create(
        dev.davidv.translator.overlayChrome.OverlayChromeFactory.shareSheetTypeface, 500, false,
    )
)

/** Screen px a translated circled area keeps clear of its brackets (half the stroke + gap). */
private const val TRANSLATE_CUTOUT_INSET_PX = 10

/** Overlay pills (bottom pill, text bars): the standard light / dark surface of Android's
 *  text selection toolbar (as in the Google app), opaque with a soft shadow. */
private val PillFillLight = Color(0xFFFFFFFF)
private val PillFillDark = Color(0xFF303030)
private val PillTextLight = Color(0xFF1F1F1F)
private val PillTextDark = Color(0xFFE3E3E3)
private val PillElevation = 6.dp

@Composable
private fun pillFill(): Color = if (isSystemInDarkTheme()) PillFillDark else PillFillLight

@Composable
private fun pillText(): Color = if (isSystemInDarkTheme()) PillTextDark else PillTextLight

/** A text button in an overlay pill: the label, a soft rounded highlight while pressed. */
@Composable
private fun PillTextButton(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
            .background(if (pressed) color.copy(alpha = 0.12f) else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = color.copy(alpha = if (enabled) 1f else 0.38f),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
    }
}

/** Icon size in the overlay pills (smaller than the 24dp default, like Circle to Share). */
private const val OverlayIconDp = 20

/** Flat overlay icon button (circular ripple, no fill) like the circle chooser pill; every button in both rows uses it. */
@Composable
private fun OverlayRoundButton(
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    framed: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit
) {
    val contentColor = color.let { if (enabled) it else it.copy(alpha = 0.38f) }
    val frameColor = color
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .size(size)
            // Framed: the same rounded corner brackets as around a circled area
            // (drawn before the round clip so the corners stay visible).
            .then(
                if (framed) Modifier.drawBehind {
                    val stroke = 2.dp.toPx()
                    // 75 % of the button size, centred around the icon.
                    val frame = this.size.minDimension * 0.75f
                    val l = (this.size.width - frame) / 2f
                    val t = (this.size.height - frame) / 2f
                    val r = l + frame
                    val b = t + frame
                    val radius = frame * 0.22f
                    val arm = frame * 0.34f
                    fun corner(x0: Float, y0: Float, sx: Float, sy: Float) = Path().apply {
                        // x0/y0: the corner; sx/sy: direction towards the button centre
                        moveTo(x0, y0 + sy * arm)
                        lineTo(x0, y0 + sy * radius)
                        quadraticBezierTo(x0, y0, x0 + sx * radius, y0)
                        lineTo(x0 + sx * arm, y0)
                    }
                    listOf(
                        corner(l, t, 1f, 1f),
                        corner(r, t, -1f, 1f),
                        corner(r, b, -1f, -1f),
                        corner(l, b, 1f, -1f),
                    ).forEach {
                        drawPath(it, frameColor, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                } else Modifier
            )
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                // Pressed: the whole button turns a lighter grey, like Circle to Share's.
                indication = null,
                onClick = onClick,
            )
            .background(if (pressed) Color.White.copy(alpha = 0.16f) else Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides contentColor,
            content = content
        )
    }
}

/** WebView tag while a results tab shows the page that posts the image to its engine. */
private const val DIRECT_UPLOAD_TAG = "direct-upload"

/** Bottom-sheet motion shared with the translator's language sheet: 450 ms in, 350 ms out. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SheetMotionTheme(content: @Composable () -> Unit) {
    val base = MaterialTheme.motionScheme
    val scheme = remember(base) {
        object : androidx.compose.material3.MotionScheme by base {
            override fun <T> defaultSpatialSpec(): androidx.compose.animation.core.FiniteAnimationSpec<T> =
                androidx.compose.animation.core.tween(450, easing = SheetOpenEasing)
            override fun <T> fastEffectsSpec(): androidx.compose.animation.core.FiniteAnimationSpec<T> =
                androidx.compose.animation.core.tween(350, easing = SheetCloseEasing)
        }
    }
    MaterialTheme(motionScheme = scheme, content = content)
}

private val SheetOpenEasing = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val SheetCloseEasing = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/**
 * Small bar of text actions (Copy, Select all, …) like Android's text selection toolbar:
 * below the [anchorTop]..[anchorBottom] area when it sits in the upper half of the screen,
 * above it in the lower half (the other side when there is no room). View px. A ⋮ button
 * opens the [overflow] actions as a vertical list, as in the Google app.
 */
@Composable
private fun PillStyleTextBar(
    anchorTop: Float,
    anchorBottom: Float,
    anchorCenterX: Float,
    viewWidth: Float,
    viewHeight: Float,
    // Lowest y the bar may reach (the bottom pill's top); the bar always stays on screen.
    bottomLimit: Float,
    onBounds: (androidx.compose.ui.geometry.Rect) -> Unit,
    items: List<Pair<String, () -> Unit>>,
    onTap: () -> Unit,
    // Labels shown greyed out and not tappable (e.g. Save for an area already saved).
    disabled: Set<String> = emptySet(),
    overflow: List<Pair<String, () -> Unit>> = emptyList(),
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    var barSize by remember { mutableStateOf(IntSize.Zero) }
    // A new selection or circle closes the ⋮ list again.
    var overflowOpen by remember(anchorTop, anchorBottom, anchorCenterX) { mutableStateOf(false) }
    val gap = with(density) { 12.dp.toPx() }
    val margin = with(density) { 8.dp.toPx() }
    val minTop = with(density) { 48.dp.toPx() }
    val maxTop = (bottomLimit - gap - barSize.height).coerceAtLeast(minTop)
    val above = anchorTop - gap - barSize.height
    val below = anchorBottom + gap
    val upperHalf = (anchorTop + anchorBottom) / 2f < viewHeight / 2f
    val barY = when {
        upperHalf && below <= maxTop -> below
        !upperHalf && above >= minTop -> above
        above >= minTop -> above
        below <= maxTop -> below
        // Area as tall as the screen: at its top inside.
        else -> (anchorTop + gap).coerceIn(minTop, maxTop)
    }
    val barX = (anchorCenterX - barSize.width / 2f)
        .coerceIn(margin, (viewWidth - barSize.width - margin).coerceAtLeast(margin))
    val fill = pillFill()
    val textColor = pillText()
    val shape = RoundedCornerShape(if (overflowOpen) 16.dp else 22.dp)
    Box(
        modifier = Modifier
            .offset { androidx.compose.ui.unit.IntOffset(barX.toInt(), barY.toInt()) }
            .onSizeChanged { barSize = it }
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .graphicsLayer { alpha = if (barSize == IntSize.Zero) 0f else 1f }
            .shadow(PillElevation, shape)
            .clip(shape)
            .background(fill),
    ) {
        @Composable
        fun pressedBg(interaction: androidx.compose.foundation.interaction.MutableInteractionSource): Color {
            val pressed by interaction.collectIsPressedAsState()
            return if (pressed) textColor.copy(alpha = 0.12f) else Color.Transparent
        }
        if (!overflowOpen) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                items.forEach { (label, action) ->
                    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val enabled = label !in disabled
                    Text(
                        label,
                        color = textColor.copy(alpha = if (enabled) 1f else 0.38f),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .background(pressedBg(interaction))
                            .clickable(interactionSource = interaction, indication = null, enabled = enabled) {
                                onTap()
                                action()
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                    )
                }
                if (overflow.isNotEmpty()) {
                    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(pressedBg(interaction))
                            .clickable(interactionSource = interaction, indication = null) { overflowOpen = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.Default.MoreVert,
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        } else {
            // The ⋮ list: a back arrow, then the actions one below the other.
            Column(modifier = Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max).widthIn(min = 160.dp)) {
                val backInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(pressedBg(backInteraction))
                        .clickable(interactionSource = backInteraction, indication = null) { overflowOpen = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                overflow.forEach { (label, action) ->
                    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    Text(
                        label,
                        color = textColor,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pressedBg(interaction))
                            .clickable(interactionSource = interaction, indication = null) {
                                onTap()
                                overflowOpen = false
                                action()
                            }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    )
                }
            }
        }
    }
}
