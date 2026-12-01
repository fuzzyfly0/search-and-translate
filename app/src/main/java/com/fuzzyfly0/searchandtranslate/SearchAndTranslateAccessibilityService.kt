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

package com.fuzzyfly0.searchandtranslate

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.animation.ValueAnimator
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraManager
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.BitmapShader
import android.graphics.Shader
import android.graphics.Matrix
import androidx.core.graphics.drawable.toBitmap
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Display
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.DecelerateInterpolator
import com.fuzzyfly0.searchandtranslate.R
import com.fuzzyfly0.searchandtranslate.data.ActionType
import com.fuzzyfly0.searchandtranslate.data.BitmapRepository
import com.fuzzyfly0.searchandtranslate.data.GestureType
import com.fuzzyfly0.searchandtranslate.data.OverlayConfigurationManager
import com.fuzzyfly0.searchandtranslate.data.OverlaySegment
import com.fuzzyfly0.searchandtranslate.utils.ImageUtils
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Corner radius for pinned stickers: never smaller than 16dp, and proportional
 * to the sticker size (12.7% of the short side) so enlarged stickers keep a
 * visually equivalent roundness instead of reading as square.
 */
private fun stickerCornerRadius(width: Int, height: Int, density: Float): Float =
    maxOf(16f * density, minOf(width, height) * 0.127f)


class SearchAndTranslateAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private val overlayViews = mutableListOf<View>() // Track all added segment views
    private var statusBarView: View? = null // Dedicated status-bar double-tap strip (independent of segments)
    private val bottomEdgeViews = mutableListOf<View>() // Removed bottom-edge triggers (cleanup only)
    private val executor: Executor = Executors.newSingleThreadExecutor()
    private lateinit var configManager: OverlayConfigurationManager

    private var translatorBridge: TranslatorOverlayBridge? = null
    
    private val overlayPrefs by lazy { getSharedPreferences("overlay_prefs", Context.MODE_PRIVATE) } // Watch overlay prefs too
    
    private val overlayPrefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        // On any overlay config change, rebuild the overlay
        updateOverlay()
        updateBottomEdgeOverlays()
        updateStatusBarOverlay()
    }

    // After a reboot the service connects while the system UI is still settling (lock
    // screen, display/status-bar not final). The strip added then can end up dead until
    // something rebuilds it, so it is rebuilt fresh on unlock / screen-on and a few
    // seconds after connecting.
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var unlockReceiverRegistered = false
    private val unlockReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            rebuildStatusBarOverlay()
        }
    }

    private fun rebuildStatusBarOverlay() {
        if (!::configManager.isInitialized) return
        statusBarView?.let { view ->
            try { windowManager?.removeView(view) } catch (_: Exception) {}
        }
        statusBarView = null
        updateStatusBarOverlay()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        configManager = OverlayConfigurationManager(this)
        
        // node info from other windows without touching AndroidManifest.xml.
        // Also enable enhanced web accessibility for better WebView coverage.
        val info = serviceInfo
        info.flags = info.flags or 
            android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
            android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_ENHANCED_WEB_ACCESSIBILITY or
            android.accessibilityservice.AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
            // Route keys through onKeyEvent for the Home long-press (see onKeyEvent)
            android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        serviceInfo = info

        // No accessibility button is requested (like Circle to Share): turning the service
        // on then adds no floating accessibility icon on 3-button navigation.

        overlayPrefs.registerOnSharedPreferenceChangeListener(overlayPrefsListener)

        val wm = windowManager
        if (wm != null) {
            runCatching {
                TranslatorOverlayBridge(this, wm).also {
                    translatorBridge = it
                    it.start()
                }
            }.onFailure {
                android.util.Log.e("SearchAndTranslate", "Translator overlay bridge failed to start", it)
                translatorBridge = null
            }
        }

        updateOverlay()
        updateBottomEdgeOverlays()
        updateStatusBarOverlay()

        if (!unlockReceiverRegistered) {
            val filter = android.content.IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_USER_UNLOCKED)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(unlockReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    registerReceiver(unlockReceiver, filter)
                }
                unlockReceiverRegistered = true
            }
        }
        // Boot race: rebuild once the system UI has settled.
        mainHandler.postDelayed({ rebuildStatusBarOverlay() }, 3_000L)
        mainHandler.postDelayed({ rebuildStatusBarOverlay() }, 15_000L)
    }
    
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateOverlay()
        updateBottomEdgeOverlays()
        updateStatusBarOverlay()
    }

    /** Force a rebuild/redraw from the latest saved config (called by the settings UI). */
    fun refreshOverlays() {
        if (!::configManager.isInitialized) return
        updateOverlay()
        updateBottomEdgeOverlays()
        updateStatusBarOverlay()
    }

    private fun statusBarPrimaryColor(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getColor(android.R.color.system_accent1_500)
        } else {
            Color.parseColor("#FF6200EE") // Default Material Primary
        }

    /**
     * Dedicated, always-on status-bar double-tap strip (SearchAndTranslate),
     * configured from the home screen's status-bar section. Fully independent
     * from the user-defined Custom overlay segments: neither its existence nor
     * its visibility is affected by OverlayConfig.segments or the "Show overlay"
     * switch, and vice versa. Transparent while running; tinted only while the
     * home dropdown preview is open.
     */
    private fun updateStatusBarOverlay() {
        val wm = windowManager ?: return
        if (!::configManager.isInitialized) return
        val cfg = configManager.getStatusBarConfig()

        // Landscape gate: the Custom overlay screen's "Landscape Mode" switch
        // (OverlayConfig.isEnabledInLandscape) disables every overlay in
        // landscape when off; an open home preview still shows the strip so it
        // can be adjusted on-device.
        val landscapeBlocked =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
                !configManager.getConfig().isEnabledInLandscape && !cfg.previewVisible

        val density = resources.displayMetrics.density
        val screenWidth = resources.displayMetrics.widthPixels
        val width = if (cfg.widthPx > 0) cfg.widthPx else screenWidth
        val height = if (cfg.heightPx > 0) cfg.heightPx else (24 * density).toInt()
        val yOffset = (3 * density).toInt() + cfg.yOffsetPx
        fun buildSegment() = OverlaySegment(
            width = width,
            height = height,
            xOffset = 0,
            yOffset = cfg.yOffsetPx,
            gestures = mutableMapOf(GestureType.DOUBLE_TAP to ActionType.SEARCH_AUTO)
        )

        if ((!cfg.isEnabled && !cfg.previewVisible) || landscapeBlocked) {
            statusBarView?.let { view ->
                try { wm.removeView(view) } catch (_: Exception) {}
            }
            statusBarView = null
            return
        }

        val existing = statusBarView
        if (existing != null) {
            val params = existing.layoutParams as WindowManager.LayoutParams
            var changed = false
            if (params.width != width) { params.width = width; changed = true }
            if (params.height != height) { params.height = height; changed = true }
            if (params.y != yOffset) { params.y = yOffset; changed = true }
            if (changed) {
                try { wm.updateViewLayout(existing, params) } catch (_: Exception) {}
                // Re-attach so the full-width smart-swipe check uses the new width.
                attachTouchListener(existing, buildSegment(), 0)
            }
            applyStatusBarTint(existing, cfg.previewVisible)
            return
        }
        val view = View(this)
        val params = WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = 0
        params.y = yOffset
        attachTouchListener(view, buildSegment(), 0)
        applyStatusBarTint(view, cfg.previewVisible)
        try {
            wm.addView(view, params)
            statusBarView = view
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun applyStatusBarTint(view: View, tinted: Boolean) {
        if (tinted) {
            val drawable = GradientDrawable().apply {
                setColor(statusBarPrimaryColor())
                cornerRadius = 3 * resources.displayMetrics.density
            }
            view.background = drawable
        } else {
            view.background = null
            view.setBackgroundColor(Color.TRANSPARENT)
        }
    }

    private fun updateOverlay() {
        val config = configManager.getConfig()

        // Keep strips alive while their settings dropdown is open (preview), even
        // when the master switch is off, and tint them so slider adjustments are
        // visible live (normal running strips are fully transparent).
        val previewing = config.previewVisible
        // "Show overlay" or an open segment preview forces the strips to exist and
        // tint — including in landscape, so position can be adjusted on-device.
        val forceShow = config.isVisible || previewing
        if (!config.isEnabled && !forceShow) {
            overlayViews.forEach { 
                try { windowManager?.removeView(it) } catch(e: Exception) {} 
            }
            overlayViews.clear()
            return
        }

        // --- Resolution of Colors ---
        val primaryColor = statusBarPrimaryColor()
        
        // Landscape check
        val currentOrientation = resources.configuration.orientation
        if (currentOrientation == Configuration.ORIENTATION_LANDSCAPE && !config.isEnabledInLandscape && !forceShow) {
             overlayViews.forEach { 
                try { windowManager?.removeView(it) } catch(e: Exception) {} 
            }
            overlayViews.clear()
            return
        }

        // --- OPTIMIZATION: Diff Update to prevent flashing ---
        // If the number of segments matches, we try to update existing views' LayoutParams
        // If not, we rebuild.
        
        if (overlayViews.size == config.segments.size) {
            // Update mode
            config.segments.forEachIndexed { index, segment ->
                val view = overlayViews[index]
                val params = view.layoutParams as WindowManager.LayoutParams
                
                // Update params
                var changed = false
                if (params.width != segment.width) { params.width = segment.width; changed = true }
                if (params.height != segment.height) { params.height = segment.height; changed = true }
                if (params.x != segment.xOffset) { params.x = segment.xOffset; changed = true }
                // Keep strips that sit at the very top (status-bar trigger) 3dp below the edge.
                val targetY = segment.yOffset +
                        if (segment.yOffset == 0) (3 * resources.displayMetrics.density).toInt() else 0
                if (params.y != targetY) { params.y = targetY; changed = true }
                
                if (changed) {
                    try {
                        windowManager?.updateViewLayout(view, params)
                    } catch (e: Exception) {
                        // Fallback implies view might be detached, shouldn't happen commonly
                    }
                }
                
                // Update Color (Debug / dropdown preview)
                if (config.isVisible || previewing) {
                    val drawable = GradientDrawable().apply {
                        setColor(primaryColor)
                        cornerRadius = 6 * resources.displayMetrics.density
                    }
                    view.background = drawable
                    view.elevation = 0f
                } else {
                    view.background = null
                    view.setBackgroundColor(Color.TRANSPARENT)
                    view.elevation = 0f
                }
                
                // Update gesture listener
                // Since we created the detector in the loop, we can't easily "update" its inner logic if it closes over the *old* segment.
                // WE MUST re-attach the listener or make the listener dynamic.
                // The cleanest way is to just attach a NEW listener wrapper that reads the LATEST segment config.
                // But `segment` here is from the new config.
                // Creating a new detector is cheap.
                attachTouchListener(view, segment, index)
            }
        } else {
            // Rebuild mode (Count changed)
            overlayViews.forEach { 
                try { windowManager?.removeView(it) } catch(e: Exception) {} 
            }
            overlayViews.clear()
            
            config.segments.forEachIndexed { index, segment ->
                val view = View(this)
                val params = WindowManager.LayoutParams(
                    segment.width,
                    segment.height,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                )
                
                params.gravity = Gravity.TOP or Gravity.START
                params.x = segment.xOffset
                // Keep strips that sit at the very top (status-bar trigger) 3dp below the edge.
                params.y = segment.yOffset +
                        if (segment.yOffset == 0) (3 * resources.displayMetrics.density).toInt() else 0
                
                 if (config.isVisible || previewing) {
                    val drawable = GradientDrawable().apply {
                        setColor(primaryColor)
                        cornerRadius = 6 * resources.displayMetrics.density
                    }
                    view.background = drawable
                    view.elevation = 0f
                } else {
                    view.background = null
                    view.setBackgroundColor(Color.TRANSPARENT)
                    view.elevation = 0f
                }

                attachTouchListener(view, segment, index)
                
                try {
                    windowManager?.addView(view, params)
                    overlayViews.add(view)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    /**
     * The bottom-edge long-press triggers were removed (they sat on the system home gesture,
     * which then also sent the app underneath home). Only clears views left from a running
     * session; the saved config is ignored.
     */
    private fun updateBottomEdgeOverlays() {
        val wm = windowManager ?: return
        bottomEdgeViews.forEach { view ->
            try { wm.removeView(view) } catch (_: Exception) {}
        }
        bottomEdgeViews.clear()
    }
    
    @SuppressLint("ClickableViewAccessibility")
    private fun attachTouchListener(view: View, segment: OverlaySegment, segmentIndex: Int) {
        // Slow drags and taps on an overlay must still reach the system UI below
        // (notification shade / quick settings on the status bar, the app under a strip).
        var lastScrollForwardAt = 0L
        var scrollForwardedThisGesture = false
        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                val action = segment.gestures[GestureType.DOUBLE_TAP] ?: ActionType.NONE
                if (action != ActionType.NONE) { performAction(action, segment); return true }
                return false
            }
            
            override fun onLongPress(e: MotionEvent) {
                val action = segment.gestures[GestureType.LONG_PRESS] ?: ActionType.NONE
                if (action != ActionType.NONE) performAction(action, segment)
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                if (e1 == null) return false
                val dx = e2.rawX - e1.rawX
                val dy = e2.rawY - e1.rawY
                // Only treat this as a real drag once the finger has clearly moved — tiny
                // jitter during a tap/double-tap must NOT be forwarded (forwarding briefly
                // makes the window untouchable and swallows the second tap).
                val minForwardDist = 40 * resources.displayMetrics.density
                if (Math.abs(dx) < minForwardDist && Math.abs(dy) < minForwardDist) return false
                val mostlyVertical = Math.abs(dy) > Math.abs(dx)
                val direction = when {
                    mostlyVertical && dy > 0 -> GestureType.SWIPE_DOWN
                    mostlyVertical && dy < 0 -> GestureType.SWIPE_UP
                    dx > 0 -> GestureType.SWIPE_RIGHT
                    else -> GestureType.SWIPE_LEFT
                }
                // A configured custom action wins: don't forward, let the fling handler trigger it.
                val custom = segment.gestures[direction]
                if (custom != null && custom != ActionType.NONE) return false
                // Otherwise forward the drag so the system below still tracks it
                // (e.g. pulling down the notification shade / quick settings on the status bar).
                val now = android.os.SystemClock.uptimeMillis()
                if (now - lastScrollForwardAt < 180L) return true
                lastScrollForwardAt = now
                scrollForwardedThisGesture = true
                val path = android.graphics.Path().apply {
                    moveTo(e1.rawX, e1.rawY)
                    lineTo(e2.rawX, e2.rawY)
                }
                forwardPassthroughGesture(view, path, 140)
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                 // User wants "buttons behind to be clickable" 
                 // We temporarily disable touch on our window and dispatch the click through.
                 propagateSingleTap(view, e.rawX, e.rawY)
                 return false
            }
            
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null) return false
                // This drag was already forwarded to the system below; don't also fire
                // a global action (would open the shade a second time).
                if (scrollForwardedThisGesture) return true
                val diffY = e2.y - e1.y
                val diffX = e2.x - e1.x
                
                if (Math.abs(diffX) > Math.abs(diffY)) {
                    if (Math.abs(diffX) > 100 && Math.abs(velocityX) > 100) {
                        if (diffX > 0) {
                             // Swipe Right
                             val action = segment.gestures[GestureType.SWIPE_RIGHT] ?: ActionType.NONE
                             if (action != ActionType.NONE) { performAction(action, segment); return true }
                        } else {
                            // Swipe Left
                            val action = segment.gestures[GestureType.SWIPE_LEFT] ?: ActionType.NONE
                             if (action != ActionType.NONE) { performAction(action, segment); return true }
                        }
                    }
                } else {
                    // Reduced threshold for vertical swipes to work with smaller overlay heights
                    if (Math.abs(diffY) > 50 && Math.abs(velocityY) > 100) {
                        if (diffY > 0) {
                             // Swipe Down
                             android.util.Log.d("ST_Swipe", "Swipe DOWN detected - segmentIndex=$segmentIndex, diffY=$diffY, velocityY=$velocityY")
                             val action = segment.gestures[GestureType.SWIPE_DOWN] ?: ActionType.NONE
                             if (action != ActionType.NONE) {
                                 android.util.Log.d("ST_Swipe", "Custom action assigned: $action")
                                 performAction(action, segment) 
                             } else {
                                 // Smart Swipe Logic: Only apply for first overlay (index 0) when it's full width
                                 val screenWidth = resources.displayMetrics.widthPixels
                                 val isFirstOverlay = segmentIndex == 0
                                 val isFullWidth = segment.width >= screenWidth
                                 
                                 android.util.Log.d("ST_Swipe", "Smart swipe check - isFirstOverlay=$isFirstOverlay, isFullWidth=$isFullWidth (width=${segment.width}, screenWidth=$screenWidth)")
                                 
                                 if (isFirstOverlay && isFullWidth) {
                                     // Smart logic: Check where user actually swiped (touch X position)
                                     // Left half of screen = Notifications, Right half = Quick Settings
                                     val touchX = e1.rawX
                                     android.util.Log.d("ST_Swipe", "Smart swipe active - touchX=$touchX, screenWidth/2=${screenWidth/2}")
                                     if (touchX < (screenWidth / 2)) {
                                         android.util.Log.d("ST_Swipe", "Opening NOTIFICATIONS (left half)")
                                         performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                                     } else {
                                         android.util.Log.d("ST_Swipe", "Opening QUICK_SETTINGS (right half)")
                                         performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
                                     }
                                 } else {
                                     // Default: Always open notification shade
                                     android.util.Log.d("ST_Swipe", "Default behavior - Opening NOTIFICATIONS")
                                     performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                                 }
                             }
                             return true
                        } else {
                            // Swipe Up
                             val action = segment.gestures[GestureType.SWIPE_UP] ?: ActionType.NONE
                             if (action != ActionType.NONE) { performAction(action, segment); return true }
                        }
                    }
                }
                return false
            }
        }).apply {
             setOnDoubleTapListener(object : GestureDetector.OnDoubleTapListener {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    // Forward single taps so status-bar taps still reach the system UI below.
                    propagateSingleTap(view, e.rawX, e.rawY)
                    return false
                }
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    val action = segment.gestures[GestureType.DOUBLE_TAP] ?: ActionType.NONE
                    if (action != ActionType.NONE) { performAction(action, segment); return true }
                    return false
                }
                override fun onDoubleTapEvent(e: MotionEvent): Boolean = false
            })
        }
        
        var lastTapTime: Long = 0
        var tapCount = 0
        
        view.setOnTouchListener { _, event ->
             if (event.action == MotionEvent.ACTION_DOWN) {
                scrollForwardedThisGesture = false
                val currentTime = System.currentTimeMillis()
                if (currentTime - lastTapTime < 400) {
                    tapCount++
                } else {
                    tapCount = 1
                }
                lastTapTime = currentTime
                
                if (tapCount == 3) {
                     val action = segment.gestures[GestureType.TRIPLE_TAP] ?: ActionType.NONE
                     if (action != ActionType.NONE) {
                         performAction(action, segment)
                         tapCount = 0 
                         return@setOnTouchListener true
                     }
                }
            }
            gestureDetector.onTouchEvent(event)
            true
        }
    }
    
    private fun performAction(action: ActionType, segment: OverlaySegment) {
        if (action == ActionType.NONE) return
        
        // Haptic feedback for action trigger
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else {
             @Suppress("DEPRECATION")
            vibrator.vibrate(10)
        }

        when(action) {
            ActionType.SCREENSHOT -> performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            ActionType.FLASHLIGHT -> toggleFlashlight()
            ActionType.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            ActionType.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            ActionType.RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            ActionType.LOCK_SCREEN -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            }
            ActionType.OPEN_NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            ActionType.OPEN_QUICK_SETTINGS -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            ActionType.OPEN_APP -> {
                // Open App Logic
                val packageName = segment.gestureData[findGestureForAction(segment, ActionType.OPEN_APP)]
                if (!packageName.isNullOrEmpty()) {
                    val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(launchIntent)
                    }
                }
            }
            ActionType.SEARCH_AUTO -> {
                 // Respect Global Preference
                 performCapture(null)
            }
            ActionType.SEARCH_LENS -> {
                 // Google Lens was removed; segments saved with this action search normally.
                 performCapture(null)
            }
            ActionType.SEARCH_MULTI -> {
                 // Force Multi Mode for this session only
                 performCapture(false)
            }
            ActionType.SPLIT_SCREEN -> {
                 val success = performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                 if (!success) {
                     android.widget.Toast.makeText(this, getString(R.string.toast_split_screen_failed), android.widget.Toast.LENGTH_SHORT).show()
                 }
            }
            ActionType.SCROLL_TOP -> performScroll(true)
            ActionType.SCROLL_BOTTOM -> performScroll(false)
            ActionType.SCREEN_OFF -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                } else {
                     android.widget.Toast.makeText(this, getString(R.string.toast_screen_off_requires_api), android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            ActionType.TOGGLE_AUTO_ROTATE -> toggleAutoRotate()
            ActionType.MEDIA_PLAY_PAUSE -> injectMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            ActionType.MEDIA_NEXT -> injectMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_NEXT)
            ActionType.MEDIA_PREVIOUS -> injectMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            else -> {}
        }
    }
    
    // Helpers for new actions
    
    private fun performScroll(toTop: Boolean) {
        android.util.Log.d("ST_Scroll", "performScroll called - toTop=$toTop")
        
        // We simulate multiple quick swipes instead of one long one
        // This is more reliable and less likely to be cancelled
        val displayMetrics = resources.displayMetrics
        val centerX = displayMetrics.widthPixels / 2f
        
        // Perform 3 quick swipes with delays
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        
        for (i in 0..2) {
            handler.postDelayed({
                // Scroll To Top = Swipe DOWN (drag content down, revealing top)
                // Scroll To Bottom = Swipe UP (drag content up, revealing bottom)
                val startY = if (toTop) displayMetrics.heightPixels * 0.3f else displayMetrics.heightPixels * 0.7f
                val endY = if (toTop) displayMetrics.heightPixels * 0.7f else displayMetrics.heightPixels * 0.3f
                
                android.util.Log.d("ST_Scroll", "Scroll swipe #${i+1} - toTop=$toTop, centerX=$centerX, startY=$startY, endY=$endY")
                
                val path = android.graphics.Path().apply {
                    moveTo(centerX, startY)
                    lineTo(centerX, endY)
                }
                // Shorter, faster swipes (200ms each)
                val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 200)
                val gesture = android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build()
                
                val success = dispatchGesture(gesture, object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: android.accessibilityservice.GestureDescription?) {
                        android.util.Log.d("ST_Scroll", "Scroll swipe #${i+1} COMPLETED")
                    }
                    
                    override fun onCancelled(gestureDescription: android.accessibilityservice.GestureDescription?) {
                        android.util.Log.e("ST_Scroll", "Scroll swipe #${i+1} CANCELLED")
                    }
                }, null)
                
                android.util.Log.d("ST_Scroll", "Scroll swipe #${i+1} dispatched: $success")
            }, i * 250L) // 250ms delay between each swipe
        }
    }
    
    private fun injectMediaKey(keyCode: Int) {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        val eventTime = android.os.SystemClock.uptimeMillis()
        
        val downEvent = android.view.KeyEvent(eventTime, eventTime, android.view.KeyEvent.ACTION_DOWN, keyCode, 0)
        val upEvent = android.view.KeyEvent(eventTime, eventTime, android.view.KeyEvent.ACTION_UP, keyCode, 0)
        
        audioManager.dispatchMediaKeyEvent(downEvent)
        audioManager.dispatchMediaKeyEvent(upEvent)
    }
    
    private fun toggleAutoRotate() {
        if (android.provider.Settings.System.canWrite(this)) {
            val current = android.provider.Settings.System.getInt(contentResolver, android.provider.Settings.System.ACCELEROMETER_ROTATION, 0)
            val next = if (current == 1) 0 else 1
            android.provider.Settings.System.putInt(contentResolver, android.provider.Settings.System.ACCELEROMETER_ROTATION, next)
            android.widget.Toast.makeText(this, getString(R.string.toast_auto_rotate, if (next == 1) getString(R.string.status_on) else getString(R.string.status_off)), android.widget.Toast.LENGTH_SHORT).show()
        } else {
             android.widget.Toast.makeText(this, getString(R.string.toast_auto_rotate_permission), android.widget.Toast.LENGTH_SHORT).show()
             val intent = android.content.Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                 data = android.net.Uri.parse("package:$packageName")
                 addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
             }
             startActivity(intent)
        }
    }
    
    private fun findGestureForAction(segment: OverlaySegment, action: ActionType): GestureType {
        return segment.gestures.entries.firstOrNull { it.value == action }?.key ?: GestureType.DOUBLE_TAP
    }
    
    // Pass-through Logic for Single Tap
    // Temporarily makes the window untouchable, injects the tap, and (via
    // forwardPassthroughGesture) guarantees the window is restored even if the
    // dispatch fails — a missing restore would leave the overlay dead.
    private fun propagateSingleTap(view: View, x: Float, y: Float) {
        val path = android.graphics.Path().apply { moveTo(x, y) }
        forwardPassthroughGesture(view, path, 50)
    }
    
    private fun toggleFlashlight() {
         try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList[0]
            // This is tricky because we don't know current state easily without callback.
            // For now, let's assume valid flash.
            // A robust implementation needs a callback to track state.
            // We'll just try to turn it on for a second for testing or we need a tracked state.
            // Let's implement a simple tracking using static var or prefs?
            // Or just ignore toggle for now and just turn ON? No, user expects toggle.
            // Let's use a static state?
            if (isFlashlightOn) {
                cameraManager.setTorchMode(cameraId, false)
                isFlashlightOn = false
            } else {
                cameraManager.setTorchMode(cameraId, true)
                isFlashlightOn = true
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun performCapture(searchModeOverride: Boolean? = null) {
        android.util.Log.d("SearchAndTranslate", "performCapture called. hasWindowManager=${windowManager != null}")
        // Never launch on the lock screen, only once the device is unlocked.
        if (com.fuzzyfly0.searchandtranslate.utils.isDeviceLocked(this)) {
            android.util.Log.d("SearchAndTranslate", "Device locked, trigger ignored")
            return
        }
        
        // Clear repository at the source to prevent any "ghost" flash of old data
        BitmapRepository.clear()

        takeScreenshotNow(searchModeOverride)
    }

    private fun takeScreenshotNow(searchModeOverride: Boolean?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                executor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                         try {
                            val hardwareBuffer = screenshot.hardwareBuffer
                            val colorSpace = screenshot.colorSpace
                            
                            val bitmap = Bitmap.wrapHardwareBuffer(hardwareBuffer, colorSpace)
                            if (bitmap == null) {
                                hardwareBuffer.close()
                                return
                            }

                            // Copy to software bitmap
                            val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
                            hardwareBuffer.close() // Close buffer after copy

                            if (copy == null) {
                                return
                            }
                            
                            // Store in Repository (In-Memory)
                            BitmapRepository.setScreenshot(copy)
                            
                            // Launch Overlay Immediately
                            launchOverlay(searchModeOverride)
                            
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        android.util.Log.e("SearchAndTranslate", "Screenshot failed with error code: $errorCode")
                    }
                }
            )
        }
    }

    fun launchOverlay(searchModeOverride: Boolean? = null) {
        // Default assistant: the overlay opens in the assistant window (Home can't hide it).
        if (AssistOverlaySession.showFromRepository(searchModeOverride)) {
            android.util.Log.d("SearchAndTranslateAccess", "Overlay handed to assistant session")
            return
        }
        android.util.Log.d("SearchAndTranslateAccess", "AccessibilityService launching OverlayActivity")
        val intent = Intent(this, OverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION) // Disable animation for faster feel
            searchModeOverride?.let { putExtra("EXTRA_SEARCH_MODE_OVERRIDE", it) }
        }
        startActivity(intent)
    }

    // Custom ImageView that clips to rounded corners on the Canvas level.
    // Draws the sticker into a content rect inset from the view bounds: the window
    // carries headroom margin during transforms (hold/drag/pinch/entrance springs)
    // so the fixed window surface never square-crops the rounded corners; at rest
    // the content rect equals the full window.
    private class RoundedImageView(context: android.content.Context) : android.widget.ImageView(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()
        private val matrix = Matrix()

        // Content size (px) drawn centered in the view. Derived at draw time from
        // the view's own bounds — never a stored offset — so a window relayout and
        // a redraw can never disagree: grow/shrink preserves the center, which makes
        // every intermediate draw pixel-identical to the settled state.
        var contentWidth = -1
        var contentHeight = -1

        fun setContentSize(w: Int, h: Int) {
            contentWidth = w
            contentHeight = h
            invalidateOutline()
            invalidate()
        }

        private fun contentLeft() = (width - minOf(contentWidth, width)) / 2
        private fun contentTop() = (height - minOf(contentHeight, height)) / 2
        private fun contentDrawW() = if (contentWidth <= 0) width else minOf(contentWidth, width)
        private fun contentDrawH() = if (contentHeight <= 0) height else minOf(contentHeight, height)

        override fun onDraw(canvas: android.graphics.Canvas) {
            val drawable = drawable ?: return
            if (contentWidth <= 0 || contentHeight <= 0) return
            val bitmap = try {
                drawable.toBitmap()
            } catch (e: Exception) {
                return
            }

            val cw = contentDrawW()
            val ch = contentDrawH()
            val left = contentLeft()
            val top = contentTop()

            val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)

            matrix.reset()
            matrix.setScale(cw.toFloat() / bitmap.width, ch.toFloat() / bitmap.height)
            matrix.postTranslate(left.toFloat(), top.toFloat())
            shader.setLocalMatrix(matrix)

            paint.shader = shader
            rect.set(
                left.toFloat(),
                top.toFloat(),
                (left + cw).toFloat(),
                (top + ch).toFloat()
            )

            val radius = stickerCornerRadius(cw, ch, context.resources.displayMetrics.density)
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
    }

    private val stickerAnimScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val stickerFrameClock = object : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R =
            suspendCoroutine { cont ->
                android.view.Choreographer.getInstance().postFrameCallback { frameTimeNanos ->
                    cont.resume(onFrame(frameTimeNanos))
                }
            }
    }

    /**
     * Drives Compose animation springs on plain Views (no Composition needed): the
     * Choreographer-backed frame clock lets [animate] run against WindowManager views.
     * [expressive] uses the M3 MotionScheme.expressive() spatial spring spec.
     */
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    private fun springAnim(
        from: Float,
        to: Float,
        dampingRatio: Float,
        stiffness: Float,
        expressive: Boolean = false,
        onEnd: (() -> Unit)? = null,
        onFrame: (Float) -> Unit
    ): Job =
        stickerAnimScope.launch(stickerFrameClock) {
            val spec: androidx.compose.animation.core.AnimationSpec<Float> =
                if (expressive) MotionScheme.expressive().defaultSpatialSpec()
                else spring(dampingRatio = dampingRatio, stiffness = stiffness)
            animate(from, to, animationSpec = spec) { value, _ -> onFrame(value) }
            onEnd?.invoke()
        }

    /**
     * Bakes rounded corners into the sticker bitmap itself so the crop survives
     * any expansion (grab/pinch springs) or renderer-side clipping: the corners
     * are transparent pixels, not a per-frame drawing decision.
     */
    private fun cropBitmapToRoundedCorners(src: Bitmap, radiusPx: Float): Bitmap {
        if (radiusPx <= 0f) return src
        return try {
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(
                RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()),
                radiusPx, radiusPx, paint
            )
            out
        } catch (e: Exception) {
            src
        }
    }

    /**
     * Headroom (px) to add around the sticker content so scale/rotation transforms
     * (grab spring, drag tilt, entrance/pinch overshoot) stay fully inside the window
     * surface instead of being square-cropped at its fixed bounds.
     */
    private fun stickerMargins(cw: Int, ch: Int, sMax: Float, thetaDeg: Float): Pair<Int, Int> {
        if (sMax <= 0f) return 0 to 0
        val th = Math.toRadians(thetaDeg.toDouble())
        val ct = Math.abs(Math.cos(th)).toFloat()
        val st = Math.abs(Math.sin(th)).toFloat()
        val ex = sMax * (cw / 2f * ct + ch / 2f * st)
        val ey = sMax * (cw / 2f * st + ch / 2f * ct)
        val mx = (ex - cw / 2f).toInt() + 8
        val my = (ey - ch / 2f).toInt() + 8
        return mx.coerceAtLeast(0) to my.coerceAtLeast(0)
    }

    private fun showPinnedArea(bitmap: Bitmap, rect: android.graphics.Rect) {
        android.util.Log.d("SearchAndTranslate", "showPinnedArea called for rect: $rect")
        
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels

        // Initial Position: Center of the selection
        val centerX = rect.centerX()
        val centerY = rect.centerY()
        
        // --- Phase 32: 1:1 Scaling ---
        // Use natural dimensions of the cropped bitmap (match what user saw in lens)
        val width = bitmap.width
        val height = bitmap.height

        val params = WindowManager.LayoutParams(
            width, height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = centerX - width / 2
        params.y = centerY - height / 2

        var entranceScaleXJob: Job? = null
        var entranceScaleYJob: Job? = null
        var scaleJob: Job? = null
        var rotJob: Job? = null
        var alphaJob: Job? = null
        var lastTiltRawX = 0f
        var lastTiltTime = 0L
        var contentW = width
        var contentH = height
        var targetTilt = 0f
        var tiltSmoothJob: Job? = null

        // --- Two-window architecture ---
        // The window surface clips at its fixed bounds, and any window RESIZE
        // during motion start/stop flashes on this OEM (surface transition). So
        // the sticker is split into two windows that are created once and then
        // only ever moved together:
        //   V (visual) = RoundedImageView grown with transform headroom,
        //                FLAG_NOT_TOUCHABLE, added first; carries all springs.
        //   T (touch)  = plain content-sized transparent View that owns every
        //                touch handler, added on top; exactly the sticker
        //                content, so there is no invisible ring around it.
        // Drag start / release / fling start-end perform ZERO window resizes —
        // the only resize left is a live pinch, which the user is driving anyway.
        val headroomScale = 1.35f
        val headroomTilt = 15f
        var marginX = 0
        var marginY = 0
        run {
            val (mx, my) = stickerMargins(width, height, headroomScale, headroomTilt)
            marginX = mx
            marginY = my
        }

        val visualParams = WindowManager.LayoutParams(
            width + 2 * marginX,
            height + 2 * marginY,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        visualParams.gravity = Gravity.TOP or Gravity.START
        visualParams.x = params.x - marginX
        visualParams.y = params.y - marginY

        lateinit var pinnedView: RoundedImageView
        lateinit var touchView: View

        // V is always centered on T: one call keeps both windows in sync.
        fun moveWindows(x: Int, y: Int) {
            params.x = x
            params.y = y
            visualParams.x = x - marginX
            visualParams.y = y - marginY
            try {
                if (touchView.isAttachedToWindow) windowManager?.updateViewLayout(touchView, params)
                if (pinnedView.isAttachedToWindow) windowManager?.updateViewLayout(pinnedView, visualParams)
            } catch (e: Exception) {}
        }

        // Crop corners into the bitmap (view is 1:1 with bitmap, so radius maps directly)
        val stickerRadiusPx = stickerCornerRadius(bitmap.width, bitmap.height, displayMetrics.density)
        val stickerBitmap = cropBitmapToRoundedCorners(bitmap, stickerRadiusPx)

        pinnedView = RoundedImageView(this).apply {
            setImageBitmap(stickerBitmap)
            setContentSize(bitmap.width, bitmap.height)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            elevation = 0f
            // Round-rect clip on the content rect (not the window): with headroom
            // margin the clip transforms with the view, so no expansion can square it.
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, o: android.graphics.Outline) {
                    if (v.width <= 0 || v.height <= 0 || contentWidth <= 0 || contentHeight <= 0) return
                    val cw = minOf(contentWidth, v.width)
                    val ch = minOf(contentHeight, v.height)
                    val l = (v.width - cw) / 2
                    val t = (v.height - ch) / 2
                    o.setRoundRect(
                        l, t, l + cw, t + ch,
                        stickerCornerRadius(cw, ch, resources.displayMetrics.density)
                    )
                }
            }
            clipToOutline = true
        }

        // --- Touch window (T): content-sized, transparent, owns every gesture ---
        touchView = View(this).apply {
            var initialX = 0
            var initialY = 0
            var initialTouchX = 0f
            var initialTouchY = 0f
            var isDragging = false
            var isScaling = false
            var currentMenu: View? = null
            
            // --- Phase 45: Sticker Physics ---
            var velocityTracker: android.view.VelocityTracker? = null
            var flingAnimator: android.animation.ValueAnimator? = null
            
            val stopFling = {
                flingAnimator?.cancel()
                flingAnimator = null
            }

            // --- Phase 33: ScaleGestureDetector for pinch zoom ---
            val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    isScaling = true
                    val scaleFactor = detector.scaleFactor

                    val newContentW = (contentW * scaleFactor).toInt()
                    val newContentH = (contentH * scaleFactor).toInt()

                    // Constraints: 15% to 95% of screen
                    val minDim = (screenWidth * 0.15f).toInt()
                    val maxDim = (screenWidth * 0.95f).toInt()

                    if (newContentW in minDim..maxDim && newContentH in minDim..maxDim) {
                        // Keep the point under the pinch focus fixed on screen
                        val focusX = detector.focusX
                        val focusY = detector.focusY
                        val oldW = params.width
                        val oldH = params.height

                        val (nmx, nmy) = stickerMargins(newContentW, newContentH, headroomScale, headroomTilt)

                        params.x -= ((newContentW - oldW) * (focusX / oldW)).toInt()
                        params.y -= ((newContentH - oldH) * (focusY / oldH)).toInt()

                        contentW = newContentW
                        contentH = newContentH
                        marginX = nmx
                        marginY = nmy
                        params.width = newContentW
                        params.height = newContentH
                        visualParams.width = newContentW + 2 * nmx
                        visualParams.height = newContentH + 2 * nmy
                        visualParams.x = params.x - marginX
                        visualParams.y = params.y - marginY
                        pinnedView.setContentSize(newContentW, newContentH)
                        try {
                            windowManager?.updateViewLayout(this@apply, params)
                            windowManager?.updateViewLayout(pinnedView, visualParams)
                        } catch (e: Exception) {}
                    }
                    return true
                }
            })

            // --- Phase 31: GestureDetector for reliable long-press ---
            val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
                override fun onLongPress(e: MotionEvent) {
                    if (!isDragging) {
                        // Show actions
                        if (currentMenu == null) {
                            showPinnedActions(pinnedView, touchView, bitmap, params, params.y, contentH) { menu ->
                                currentMenu = menu
                            }
                        }
                    }
                }
            })

            // Dead zone: the sticker only moves/tilts once the finger exceeds the
            // system touch slop, so a trembling hold still reaches the long-press
            // menu instead of creeping or entering drag mode.
            val dragSlop = android.view.ViewConfiguration.get(context).scaledTouchSlop

            @SuppressLint("ClickableViewAccessibility")
            setOnTouchListener { v, event ->
                // Feed both detectors
                scaleDetector.onTouchEvent(event)
                gestureDetector.onTouchEvent(event)
                
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        tiltSmoothJob?.cancel()
                        tiltSmoothJob = null
                        targetTilt = 0f
                        // A bare touch must be completely inert: no window resize,
                        // no scale pop, no position change. Every reaction starts
                        // only after the drag dead zone is crossed; the long-press
                        // menu comes from the gesture detector.
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        lastTiltRawX = event.rawX
                        lastTiltTime = event.eventTime
                        isDragging = false
                        isScaling = false
                        stopFling()
                        velocityTracker?.recycle()
                        velocityTracker = android.view.VelocityTracker.obtain()
                        velocityTracker?.addMovement(event)
                        true
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        isScaling = true
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (isScaling) return@setOnTouchListener true

                        val dx = (event.rawX - initialTouchX).toInt()
                        val dy = (event.rawY - initialTouchY).toInt()
                        if (!isDragging && (Math.abs(dx) > dragSlop || Math.abs(dy) > dragSlop)) {
                            isDragging = true
                            // Dead zone crossed: rebase so the sticker doesn't jump
                            // by the slop amount when the drag actually starts.
                            // No window operations here at all — V already carries
                            // permanent headroom, so motion start can't flicker.
                            initialX = params.x
                            initialY = params.y
                            initialTouchX = event.rawX
                            initialTouchY = event.rawY
                            // If dragging, dismiss menu
                            currentMenu?.let { try { windowManager?.removeView(it) } catch(e: Exception) {} }
                            currentMenu = null
                            // Take over from any entrance springs (UP settles scale
                            // back to 1). No grab-pop: the sticker must not visually
                            // jump when a drag starts or when it's released.
                            entranceScaleXJob?.cancel()
                            entranceScaleYJob?.cancel()
                            scaleJob?.cancel()
                            rotJob?.cancel()
                        }

                        velocityTracker?.addMovement(event)
                        if (isDragging) {
                            moveWindows(
                                initialX + (event.rawX - initialTouchX).toInt(),
                                initialY + (event.rawY - initialTouchY).toInt()
                            )
                            // Playful lean toward the drag direction. The per-event
                            // velocity is noisy, so it only nudges a target value
                            // (low-pass); a per-frame smoothing loop eases rotation
                            // toward that target so the tilt flows instead of flickers.
                            val tiltDt = (event.eventTime - lastTiltTime).coerceAtLeast(1L)
                            val tiltVx = (event.rawX - lastTiltRawX) / tiltDt * 1000f
                            lastTiltRawX = event.rawX
                            lastTiltTime = event.eventTime
                            val rawTilt = (tiltVx * 0.006f).coerceIn(-8f, 8f)
                            targetTilt += (rawTilt - targetTilt) * 0.3f
                            if (tiltSmoothJob == null) {
                                tiltSmoothJob = stickerAnimScope.launch(stickerFrameClock) {
                                    while (true) {
                                        stickerFrameClock.withFrameNanos {
                                            // Finger resting: ease back toward upright
                                            if (android.os.SystemClock.uptimeMillis() - lastTiltTime > 150) {
                                                targetTilt *= 0.82f
                                            }
                                            pinnedView.rotation += (targetTilt - pinnedView.rotation) * 0.3f
                                        }
                                    }
                                }
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        isScaling = false
                        tiltSmoothJob?.cancel()
                        tiltSmoothJob = null
                        // Settle: bouncy springs back to rest (scale + tilt).
                        // No window resize on release — V keeps its headroom forever.
                        scaleJob?.cancel()
                        rotJob?.cancel()
                        scaleJob = springAnim(pinnedView.scaleX, 1f, 0.5f, 300f) {
                            pinnedView.scaleX = it
                            pinnedView.scaleY = it
                        }
                        rotJob = springAnim(pinnedView.rotation, 0f, 0.4f, 260f) { pinnedView.rotation = it }
                        if (isDragging) {
                            velocityTracker?.computeCurrentVelocity(1000)
                            val vx = velocityTracker?.xVelocity ?: 0f
                            val vy = velocityTracker?.yVelocity ?: 0f
                            
                            if (Math.abs(vx) > 150 || Math.abs(vy) > 150) {
                                // Physics fling: real-time friction + bouncy edge restitution
                                flingAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                                    duration = 4000
                                    interpolator = android.view.animation.LinearInterpolator()
                                    var lastPlayMs = 0L
                                    var posXf = params.x.toFloat()
                                    var posYf = params.y.toFloat()
                                    var currVx = vx * 1.5f
                                    var currVy = vy * 1.5f
                                    val display = resources.displayMetrics

                                    addUpdateListener { anim ->
                                        val nowMs = anim.currentPlayTime
                                        val dt = ((nowMs - lastPlayMs).coerceIn(0L, 50L)) / 1000f
                                        lastPlayMs = nowMs

                                        posXf += currVx * dt
                                        posYf += currVy * dt

                                        // Bounce off screen edges (restitution), but not forever
                                        if (posXf < 0f) {
                                            posXf = -posXf
                                            currVx = if (Math.abs(currVx) < 180f) 0f else -currVx * 0.8f
                                        } else if (posXf + contentW > display.widthPixels) {
                                            posXf = 2f * (display.widthPixels - contentW) - posXf
                                            currVx = if (Math.abs(currVx) < 180f) 0f else -currVx * 0.8f
                                        }
                                        if (posYf < 0f) {
                                            posYf = -posYf
                                            currVy = if (Math.abs(currVy) < 180f) 0f else -currVy * 0.8f
                                        } else if (posYf + contentH > display.heightPixels) {
                                            posYf = 2f * (display.heightPixels - contentH) - posYf
                                            currVy = if (Math.abs(currVy) < 180f) 0f else -currVy * 0.8f
                                        }

                                        // Air friction (frame-rate independent)
                                        val decay = Math.exp(-1.1 * dt).toFloat()
                                        currVx *= decay
                                        currVy *= decay

                                        moveWindows(posXf.toInt(), posYf.toInt())

                                        if (Math.hypot(currVx.toDouble(), currVy.toDouble()) < 50.0) {
                                            anim.cancel()
                                            flingAnimator = null
                                        }
                                    }
                                    addListener(object : android.animation.AnimatorListenerAdapter() {
                                        override fun onAnimationEnd(animation: android.animation.Animator) {
                                            flingAnimator = null
                                        }
                                        override fun onAnimationCancel(animation: android.animation.Animator) {
                                            flingAnimator = null
                                        }
                                    })
                                    start()
                                }
                            }
                        }
                        velocityTracker?.recycle()
                        velocityTracker = null
                        true
                    }
                    else -> false
                }
            }
        }

        try {
            // V first (below), T on top: V carries permanent headroom so the
            // entrance springs (overshoot + -15° rotation) are never square-cropped;
            // T is the exact content size so touches never land on an invisible ring.
            windowManager?.addView(pinnedView, visualParams)
            windowManager?.addView(touchView, params)

            // --- Beautiful Pin Animation: expressive springs (jelly squash & stretch) ---
            pinnedView.scaleX = 0f
            pinnedView.scaleY = 0f
            pinnedView.rotation = -15f
            pinnedView.alpha = 0f
            entranceScaleXJob = springAnim(0f, 1f, 0.55f, 240f, expressive = true) { pinnedView.scaleX = it }
            entranceScaleYJob = springAnim(0f, 1f, 0.5f, 430f, expressive = true) { pinnedView.scaleY = it }
            rotJob = springAnim(0f, 1f, 0.5f, 300f, expressive = true) { pinnedView.rotation = -15f + 15f * it }
            alphaJob = springAnim(0f, 1f, 1f, 1200f) { pinnedView.alpha = it.coerceIn(0f, 1f) }

        } catch (e: Exception) {
            android.util.Log.e("SearchAndTranslate", "Failed to add pinned view", e)
        }
    }

    private fun showPinnedActions(anchorView: View, touchView: View, bitmap: Bitmap, anchorParams: WindowManager.LayoutParams, contentTop: Int, contentHeight: Int, onMenuCreated: (View) -> Unit) {
        val displayMetrics = resources.displayMetrics
        val menuPadding = (10 * displayMetrics.density).toInt()
        val cornerRadius = 32f * displayMetrics.density

        // --- Matches the Share/Save/Pin selection toolbar: pill surface + plain text buttons ---
        val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        val toolbarBgColor = try { getColor(if (isNight) android.R.color.system_surface_container_dark else android.R.color.system_surface_container_light) } catch(e: Exception) { if (isNight) Color.parseColor("#FF1C1C1C") else Color.parseColor("#FFF3EDF7") }
        val contentColor = if (isNight) Color.parseColor("#FFE6E0E9") else Color.parseColor("#FF1C1B1F")
        val rippleColor = android.content.res.ColorStateList.valueOf(if (isNight) 0x2FFFFFFF else 0x1F000000)

        val menuLayout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            // Breathing room at start/end so labels aren't flush with the pill edge
            val edgePad = (8 * displayMetrics.density).toInt()
            setPadding(edgePad, 0, edgePad, 0)
            elevation = 24f
            
            val background = GradientDrawable().apply {
                setColor(toolbarBgColor)
                setCornerRadius(cornerRadius)
            }
            setBackground(background)
            
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, cornerRadius)
                }
            }
            clipToOutline = true
        }

        fun createTextActionButton(label: String, onClick: () -> Unit) = android.widget.Button(this).apply {
            text = label
            transformationMethod = null
            setTextColor(contentColor)
            setTypeface(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 14f
            gravity = Gravity.CENTER
            // Platform Button style enforces ~64dp minWidth/minHeight which stretches
            // WRAP_CONTENT buttons and blows up the gaps between labels.
            minWidth = 0
            minHeight = 0
            minimumWidth = 0
            minimumHeight = 0

            // Transparent background with a shaped ripple, like the selection toolbar buttons
            background = android.graphics.drawable.RippleDrawable(
                rippleColor,
                null,
                GradientDrawable().apply { setCornerRadius(24f * displayMetrics.density) }
            )
            stateListAnimator = null
            elevation = 0f

            setPadding((8 * displayMetrics.density).toInt(), 0, (8 * displayMetrics.density).toInt(), 0)

            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                (48 * displayMetrics.density).toInt()
            )
            setOnClickListener { onClick() }
        }

        // --- Action: Share ---
        menuLayout.addView(createTextActionButton(getString(R.string.pinned_btn_share)) {
            try {
                val fileName = "share_pin_${java.util.UUID.randomUUID()}.png"
                val path = ImageUtils.saveBitmap(this@SearchAndTranslateAccessibilityService, bitmap, fileName)
                val file = java.io.File(path)
                val uri = androidx.core.content.FileProvider.getUriForFile(this@SearchAndTranslateAccessibilityService, "${packageName}.fileprovider", file)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_chooser_pin)).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            } catch (e: Exception) {
                android.util.Log.e("SearchAndTranslate", "Failed to share pinned image", e)
            }
            try { windowManager?.removeView(menuLayout) } catch (e: Exception) {}
        })

        // --- Action: Save ---
        menuLayout.addView(createTextActionButton(getString(R.string.pinned_btn_save)) {
            val success = ImageUtils.saveToGallery(this@SearchAndTranslateAccessibilityService, bitmap)
            android.widget.Toast.makeText(this@SearchAndTranslateAccessibilityService, if (success) getString(R.string.toast_saved_to_gallery) else getString(R.string.toast_save_failed), android.widget.Toast.LENGTH_SHORT).show()
            try { windowManager?.removeView(menuLayout) } catch (e: Exception) {}
        })

        // --- Action: Delete (destructive, last) ---
        menuLayout.addView(createTextActionButton(getString(R.string.pinned_btn_delete)) {
            try { windowManager?.removeView(menuLayout) } catch (e: Exception) {}
            // The touch window goes first so the disappearing sticker can't be grabbed
            try { windowManager?.removeView(touchView) } catch (e: Exception) {}
            // Playful shrink-spin-out before the visual window is removed
            springAnim(1f, 0f, 1f, 900f,
                onEnd = {
                    try { windowManager?.removeView(anchorView) } catch (e: Exception) {}
                }
            ) { p ->
                anchorView.scaleX = 0.15f + 0.85f * p
                anchorView.scaleY = 0.15f + 0.85f * p
                anchorView.rotation = 35f * (1f - p)
                anchorView.alpha = (p * 1.5f).coerceAtMost(1f)
            }
        })

        // Measure properly and clamp to screen bounds to avoid cutoff
        menuLayout.measure(View.MeasureSpec.makeMeasureSpec(displayMetrics.widthPixels, View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED)
        val measuredMenuWidth = menuLayout.measuredWidth
        val measuredMenuHeight = menuLayout.measuredHeight
        android.util.Log.d("PinnedMenu", "pill=$measuredMenuWidth buttons=" + (0 until menuLayout.childCount).joinToString { i ->
            val c = menuLayout.getChildAt(i)
            "${c}:w=${c.measuredWidth},minW=${(c as? android.widget.Button)?.minimumWidth},pad=${c.paddingLeft}/${c.paddingRight}"
        })

        val menuParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        menuParams.gravity = Gravity.TOP or Gravity.START
        
        // Perfectly center the menu above the sticker
        // anchorParams.x is start of sticker, add stickerWidth/2 to get center, then subtract menuWidth/2
        var targetX = anchorParams.x + (anchorParams.width / 2) - (measuredMenuWidth / 2)
        
        // Clamp to screen edges to prevent cutoff on left/right
        if (targetX < menuPadding) targetX = (menuPadding).toInt()
        if (targetX + measuredMenuWidth > displayMetrics.widthPixels - menuPadding) {
            targetX = (displayMetrics.widthPixels - measuredMenuWidth - menuPadding).toInt()
        }
        menuParams.x = targetX.toInt()
        
        val yPadding = (12 * displayMetrics.density).toInt()
        menuParams.y = if (contentTop > measuredMenuHeight + yPadding) {
            contentTop - measuredMenuHeight - yPadding
        } else {
            contentTop + contentHeight + yPadding
        }

        try {
            windowManager?.addView(menuLayout, menuParams)
            // Pop in with a playful overshoot
            menuLayout.alpha = 0f
            menuLayout.scaleX = 0.85f
            menuLayout.scaleY = 0.85f
            menuLayout.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(190)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.4f))
                .start()
            onMenuCreated(menuLayout)
        } catch (e: Exception) {
            android.util.Log.e("SearchAndTranslate", "Failed to add menu view", e)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        translatorBridge?.onHostAccessibilityEvent(event)
    }

    override fun onInterrupt() {}

    // --- Home long-press ---
    // A long-press of HOME is claimed by us (the release is consumed) because this
    // ROM routes long-press-home into the launcher's contextual search, which fails
    // silently, instead of dispatching assist — so we detect the hold ourselves and
    // a consumed UP prevents the stray "go home". Every other key passes through.
    private val homeKeyHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var homeDownEventTime = 0L
    private var homeLongPressTriggered = false
    private val homeLongPressRunnable = Runnable {
        if (homeDownEventTime == 0L) return@Runnable
        homeLongPressTriggered = true
        android.util.Log.d("SearchAndTranslate", "Home long-press fired (threshold while held)")
        fireHomeLongPress()
    }

    override fun onKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.keyCode != android.view.KeyEvent.KEYCODE_HOME) return false
        when (event.action) {
            android.view.KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount != 0) return false
                homeDownEventTime = event.eventTime
                homeLongPressTriggered = false
                homeKeyHandler.removeCallbacks(homeLongPressRunnable)
                homeKeyHandler.postDelayed(
                    homeLongPressRunnable,
                    android.view.ViewConfiguration.getLongPressTimeout().toLong(),
                )
                android.util.Log.d("SearchAndTranslate", "HOME down observed by a11y filter")
                return false // short tap must still behave like the Home button
            }
            android.view.KeyEvent.ACTION_UP -> {
                homeKeyHandler.removeCallbacks(homeLongPressRunnable)
                val sawDown = homeDownEventTime != 0L
                val held = if (sawDown) event.eventTime - homeDownEventTime else 0L
                val wasLongPress = sawDown &&
                    (homeLongPressTriggered ||
                        held >= android.view.ViewConfiguration.getLongPressTimeout())
                homeDownEventTime = 0L
                if (wasLongPress) {
                    if (!homeLongPressTriggered) fireHomeLongPress()
                    // Consume the release: we handled this press, so the system
                    // must not also run its "go home" on key-up.
                    android.util.Log.d("SearchAndTranslate", "HOME long-press release consumed")
                    return true
                }
                return false // normal short tap → Home behaves as usual
            }
        }
        return false
    }

    /** Distinct click so a fired trigger never feels silent or ambiguous. */
    private fun hapticTriggerFeedback() {
        try {
            val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_CLICK))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(20)
            }
        } catch (_: Exception) {}
    }

    private fun fireHomeLongPress() {
        hapticTriggerFeedback()
        android.util.Log.d("SearchAndTranslate", "Home long-press trigger fired")
        performCapture(null)
    }

    /**
     * Translates the screenshot captured when SearchAndTranslate launched using the
     * translator module's overlay. OCR and
     * translation start immediately; the overlay chrome is drawn after [uiDelayMs],
     * once the caller's UI has been hidden. [onClosed] is invoked when the overlay is
     * dismissed (toolbar close / back press) so the caller can restore its UI. Returns
     * false if the overlay bridge is not running. [tapToCopy] — false when the live
     * screen stays interactive underneath (long-press translate); the result overlay
     * then passes taps through instead of consuming them for word selection.
     */
    fun translateCapturedScreen(
        screenshot: Bitmap,
        uiDelayMs: Long = 0L,
        onClosed: (() -> Unit)? = null,
        tapToCopy: Boolean = true,
        region: android.graphics.Rect? = null,
    ): Boolean {
        val bridge = translatorBridge ?: return false
        bridge.startCapturedTranslation(screenshot, uiDelayMs, onClosed, tapToCopy, region)
        return true
    }

    /** Closes the translate toolbar's language picker if open; true if it was. */
    fun dismissTranslatePicker(): Boolean = translatorBridge?.dismissMenuIfShowing() ?: false

    fun isTranslatePickerShowing(): Boolean = translatorBridge?.isMenuShowing() ?: false

    fun isTranslateSelecting(): Boolean = translatorBridge?.isSelectModeActive() ?: false

    fun exitTranslateSelect(): Boolean = translatorBridge?.exitSelectModeIfActive() ?: false

    /** Dismisses the translator overlay if active, notifying its return callback. */
    fun closeTranslateOverlay() {
        translatorBridge?.deactivate()
    }

    /** Back: only the toolbar pill animates out, then the translation closes. */
    fun closeTranslateOverlayAnimated() {
        translatorBridge?.deactivateAnimated()
    }

    /** Fades translator overlay windows during the system back gesture so the
     *  predictive back arrow (drawn below accessibility overlays) stays visible. */
    fun setTranslatorGestureAlpha(alpha: Float) {
        translatorBridge?.setGestureAlpha(alpha)
    }


    /** The default target language for OCR-only plans (no translation rendered). */
    fun defaultTargetLanguage(): dev.davidv.translator.Language? =
        translatorBridge?.defaultTargetLanguage()

    companion object {
        var instance: SearchAndTranslateAccessibilityService? = null
            private set
            
        private var isFlashlightOn = false // Simple static state tracking
        
        fun triggerCapture() {
            android.util.Log.d("SearchAndTranslate", "triggerCapture static called. instance=${instance != null}")
            instance?.performCapture(null)
        }

        fun pinArea(bitmap: Bitmap, rect: android.graphics.Rect): Boolean {
            android.util.Log.d("SearchAndTranslate", "pinArea static called. instance=${instance != null}")
            if (instance == null) return false
            instance?.showPinnedArea(bitmap, rect)
            return true
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        // configManager init moved to onServiceConnected or safe lazy? 
        // WindowManager is needed for views which happens in onServiceConnected mostly.
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        homeKeyHandler.removeCallbacksAndMessages(null)
        mainHandler.removeCallbacksAndMessages(null)
        if (unlockReceiverRegistered) {
            runCatching { unregisterReceiver(unlockReceiver) }
            unlockReceiverRegistered = false
        }
        runCatching { translatorBridge?.destroy() }
        translatorBridge = null
        overlayPrefs.unregisterOnSharedPreferenceChangeListener(overlayPrefsListener)
        
        overlayViews.forEach { view ->
             try {
                windowManager?.removeView(view)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        statusBarView?.let { view ->
            try { windowManager?.removeView(view) } catch (_: Exception) {}
        }
        statusBarView = null
        bottomEdgeViews.forEach { view ->
            try { windowManager?.removeView(view) } catch (_: Exception) {}
        }
        bottomEdgeViews.clear()
    }

    /**
     * Forwards a synthetic gesture (tap or swipe) to whatever is underneath an overlay window.
     * The overlay is temporarily made FLAG_NOT_TOUCHABLE so the dispatched stroke reaches the app
     * below instead of being swallowed by our own window.
     */
    private fun forwardPassthroughGesture(
        view: View,
        path: android.graphics.Path,
        durationMs: Long,
    ) {
        val params = view.layoutParams as WindowManager.LayoutParams
        val originalFlags = params.flags
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        try { windowManager?.updateViewLayout(view, params) } catch (_: Exception) {}

        val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, durationMs)
        val gesture = android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build()
        val handler = android.os.Handler(android.os.Looper.getMainLooper())

        // The window MUST become touchable again no matter what: if it stayed
        // FLAG_NOT_TOUCHABLE the overlay would silently stop receiving touches and
        // long-press would appear dead until the service rebuilt the views.
        var restored = false
        fun restore() {
            if (restored) return
            restored = true
            handler.post {
                params.flags = originalFlags
                try { windowManager?.updateViewLayout(view, params) } catch (_: Exception) {}
            }
        }

        handler.postDelayed({
            val dispatched = try {
                dispatchGesture(
                    gesture,
                    object : android.accessibilityservice.AccessibilityService.GestureResultCallback() {
                        override fun onCompleted(g: android.accessibilityservice.GestureDescription?) { restore() }
                        override fun onCancelled(g: android.accessibilityservice.GestureDescription?) { restore() }
                    },
                    null,
                )
            } catch (e: Exception) {
                false
            }
            // dispatchGesture returns false when a gesture is already running (or the
            // service can't dispatch): restore immediately instead of waiting forever.
            if (!dispatched) restore()
            // Safety net: never leave the window untouchable for more than a moment.
            handler.postDelayed({ restore() }, durationMs + 1000L)
        }, 100)
    }
}

