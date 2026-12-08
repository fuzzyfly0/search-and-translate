package dev.davidv.translator.accessibilityOverlay

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import dev.davidv.translator.Language
import dev.davidv.translator.MainActivity
import dev.davidv.translator.ReadingOrder
import dev.davidv.translator.SettingsManager
import dev.davidv.translator.assistantOverlay.BorderWaveView
import dev.davidv.translator.overlayChrome.FloatingBubble
import dev.davidv.translator.overlayChrome.OverlayChromeFactory
import dev.davidv.translator.overlayChrome.OverlayInsets
import dev.davidv.translator.overlayChrome.OverlayMenuHost
import dev.davidv.translator.overlayChrome.OverlayMenuManager
import dev.davidv.translator.overlayChrome.spanFullDisplay
import dev.davidv.translator.ui.components.ScanAnimationOverlay
import dev.davidv.translator.ui.components.SelectionSurface
import dev.davidv.translator.ui.components.SelectionSurfaceState
import dev.davidv.translator.ui.components.WindowComposeHost

private const val SHOW_BORDER_WAVE = false

/** Tag of the language picker shown as a bottom sheet (slides out when removed). */
private const val BOTTOM_SHEET_TAG = "bottom-sheet"

/** Button cross-fade when the translate toolbar takes the host pill's place. */
private const val BUTTON_SWAP_MS = 150L

class OverlayUI(
  private val service: TranslatorOverlayHost,
  private val serviceContext: Context,
  private val windowManager: WindowManager,
  private val settingsManager: SettingsManager,
  private val windowTypeOverride: Int? = null,
  private val container: android.view.ViewGroup? = null,
) {
  private fun windowType(): Int =
    windowTypeOverride ?: WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY

  /** Adds a chrome view: to the in-activity container when hosted by our overlay activity
   *  (which is already a full-screen window, so no separate overlay window is needed), or
   *  to the WindowManager when running in the accessibility service. */
  private fun addChromeView(view: View, lp: android.view.ViewGroup.LayoutParams) {
    if (container != null) {
      container.addView(view, lp)
    } else {
      windowManager.addView(view, lp as WindowManager.LayoutParams)
    }
  }

  private fun removeChromeView(view: View) {
    if (container != null) {
      container.removeView(view)
    } else {
      windowManager.removeView(view)
    }
  }
  private val handler = Handler(Looper.getMainLooper())
  private var launcherBubble: FloatingBubble? = null
  private var toolbarView: View? = null
  private var toolbarParams: WindowManager.LayoutParams? = null
  /** Mode the current toolbar was built for (select-text button vs flip-only). */
  private var toolbarShowSelectButton: Boolean? = null
  private var hasSelectButton = false
  private var sourceLabelView: TextView? = null
  private var targetLabelView: TextView? = null
  private var readingOrderButtonView: View? = null
  private var readingOrderIconView: ImageView? = null
  private var selectIconView: ImageView? = null
  private var refreshButtonView: View? = null
  private var flipButtonView: View? = null
  private var flipIconView: ImageView? = null
  private val translationOverlays = mutableListOf<View>()
  private var touchWatcher: View? = null
  private var borderView: BorderWaveView? = null
  private var borderParams: WindowManager.LayoutParams? = null
  private var selectDialog: Dialog? = null
  private var selectHost: WindowComposeHost? = null
  private var selectSurfaceView: View? = null
  private var scanHost: WindowComposeHost? = null
  private var messageView: TextView? = null
  private val menuChildren = mutableListOf<View>()

  private val menuManager =
    OverlayMenuManager(
      serviceContext,
      ::dpToPx,
      object : OverlayMenuHost {
        override fun addDismissLayer(view: View) {
          val lp =
            if (container != null) {
              android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
              )
            } else {
              WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                windowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
              ).apply { windowAnimations = 0 }
            }
          addChromeView(view, lp)
          menuChildren.add(view)
          OverlayChromeFactory.hostMenuShownListener?.invoke(true)
        }

        override fun addMenuView(view: View) {
          val menuBottom = dpToPx(84) + OverlayInsets.bottomInset(windowManager, serviceContext.resources)
          val lp =
            if (container != null) {
              android.widget.FrameLayout.LayoutParams(dpToPx(180), android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                bottomMargin = menuBottom
                marginEnd = dpToPx(8)
              }
            } else {
              WindowManager.LayoutParams(
                dpToPx(180),
                WindowManager.LayoutParams.WRAP_CONTENT,
                windowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT,
              ).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                x = dpToPx(8)
                y = menuBottom
                windowAnimations = 0
              }
            }
          addChromeView(view, lp)
          menuChildren.add(view)
          OverlayChromeFactory.hostMenuShownListener?.invoke(true)
        }

        override fun addPickerView(view: View) {
          val dm = serviceContext.resources.displayMetrics
          if (OverlayChromeFactory.hostPillMode) {
            // Host app mode: a bottom sheet like the share sheet, full width from the bottom
            // edge, as high as the share sheet (77 %), sliding up; the nav bar inset pads its list.
            val sheetH = (dm.heightPixels * 0.77f).toInt()
            // Pulled up it grows to just below the status bar, like the share sheet.
            val fullH = dm.heightPixels - OverlayInsets.topInset(windowManager, serviceContext.resources)
            OverlayChromeFactory.sheetHeights[view] = sheetH to Math.max(sheetH, fullH)
            OverlayChromeFactory.sheetResizer = { v, h ->
              val lp = v.layoutParams
              if (lp != null) {
                lp.height = h
                if (container != null) {
                  v.layoutParams = lp
                } else {
                  runCatching { windowManager.updateViewLayout(v, lp) }
                }
              }
            }
            view.setPadding(0, 0, 0, OverlayInsets.bottomInset(windowManager, serviceContext.resources))
            val sheetLp =
              if (container != null) {
                android.widget.FrameLayout.LayoutParams(
                  android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                  sheetH,
                ).apply { gravity = Gravity.BOTTOM }
              } else {
                WindowManager.LayoutParams(
                  WindowManager.LayoutParams.MATCH_PARENT,
                  sheetH,
                  windowType(),
                  WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                  PixelFormat.TRANSLUCENT,
                ).apply {
                  gravity = Gravity.BOTTOM
                  windowAnimations = 0
                }
              }
            view.translationY = sheetH.toFloat()
            view.tag = BOTTOM_SHEET_TAG
            addChromeView(view, sheetLp)
            menuChildren.add(view)
            OverlayChromeFactory.hostMenuShownListener?.invoke(true)
            // Open like the share sheet: emphasized decelerate.
            view.animate().translationY(0f).setDuration(450)
              .setInterpolator(android.view.animation.PathInterpolator(0.05f, 0.7f, 0.1f, 1f)).start()
            return
          }
          val (pickerW, maxPickerH) = OverlayChromeFactory.pickerWindowSize(serviceContext)
          // Above the toolbar pill (its offset + height + 12dp), never over it, and no
          // taller than the space left up to the status bar.
          val pillTop =
            OverlayInsets.bottomInset(windowManager, serviceContext.resources) + dpToPx(16) +
              (toolbarView?.height?.takeIf { it > 0 } ?: dpToPx(52)) + dpToPx(12)
          val pickerH = maxPickerH.coerceAtMost(dm.heightPixels - pillTop - dpToPx(48))
          val lp =
            if (container != null) {
              android.widget.FrameLayout.LayoutParams(pickerW, pickerH).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                bottomMargin = pillTop
              }
            } else {
              WindowManager.LayoutParams(
                pickerW,
                pickerH,
                windowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT,
              ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = pillTop
                windowAnimations = 0
              }
            }
          addChromeView(view, lp)
          menuChildren.add(view)
          OverlayChromeFactory.hostMenuShownListener?.invoke(true)
        }

        override fun removeMenuChild(view: View) {
          menuChildren.remove(view)
          if (menuChildren.isEmpty()) OverlayChromeFactory.hostMenuShownListener?.invoke(false)
          // The language sheet slides down first, like the share sheet on Back.
          if (view.tag == BOTTOM_SHEET_TAG && view.isAttachedToWindow && view.height > 0) {
            view.tag = null
            // Already pushed out by a drag: remove at once instead of a second animation.
            val remaining = view.height - view.translationY
            if (remaining <= 1f) {
              removeChromeView(view)
            } else {
              // Close like the share sheet: emphasized accelerate, shorter for what's left.
              val duration = (350f * remaining / view.height).toLong().coerceAtLeast(120L)
              view.animate().translationY(view.height.toFloat()).setDuration(duration)
                .setInterpolator(android.view.animation.PathInterpolator(0.3f, 0f, 0.8f, 0.15f))
                .withEndAction { removeChromeView(view) }.start()
            }
          } else {
            removeChromeView(view)
          }
        }
      },
    )

  fun showFloatingButton() {
    val bubble = launcherBubble
    if (bubble == null) {
      launcherBubble =
        FloatingBubble(serviceContext, windowManager, windowType(), ::dpToPx) {
          service.activate()
        }.also { it.show() }
    } else {
      bubble.setShown(true)
    }
  }

  fun removeFloatingButton() {
    launcherBubble?.setShown(false)
  }

  fun restoreFloatingButton() {
    showFloatingButton()
  }

  fun showToolbar(
    forcedSourceLanguage: Language?,
    forcedTargetLanguage: Language?,
    readingOrder: ReadingOrder?,
    isAutoSource: Boolean,
    showSelectButton: Boolean = false,
  ) {
    if (toolbarView != null) {
      // The toolbar is mode-dependent: live-screen modes get the select-text
      // button, frozen captured modes get flip. Re-triggering with a different
      // mode used to keep the stale chrome (captured toolbar shown for a
      // long-press/screen translate, select hidden). Same mode → just sync labels.
      if (toolbarShowSelectButton == showSelectButton) {
        updateToolbarState(forcedSourceLanguage, forcedTargetLanguage, readingOrder, isAutoSource)
        return
      }
      removeToolbar()
    }

    val toolbarViews =
      OverlayChromeFactory.createLanguageToolbar(
          context = serviceContext,
        dpToPx = ::dpToPx,
        forcedSourceLanguage = forcedSourceLanguage,
        forcedTargetLanguage = forcedTargetLanguage,
        defaultTargetLanguage = service.langStateManager.languageByCode(settingsManager.settings.value.defaultTargetLanguageCode) ?: return,
        onClose = { animateToolbarOut { service.deactivate() } },
        onSelectModeClick = if (showSelectButton) {
          { service.toggleSelectMode() }
        } else {
          null
        },
        onSourceClick = { service.showLanguagePicker(true) },
        onSwap = { service.swapLanguages() },
        onTargetClick = { service.showLanguagePicker(false) },
        showReadingOrderButton = forcedSourceLanguage?.code == "ja",
        readingOrder = readingOrder,
        onReadingOrderClick = { service.toggleJapaneseOcrMode() },
        onRefreshClick = { service.handleFullScreenOcr() },
        onFlipOriginal = { service.toggleFlipOriginal() },
        isAutoSource = isAutoSource,
      )
    val toolbar = toolbarViews.root
    sourceLabelView = toolbarViews.sourceLabel
    targetLabelView = toolbarViews.targetLabel
    readingOrderButtonView = toolbarViews.readingOrderButton
    readingOrderIconView = toolbarViews.readingOrderIcon
    selectIconView = toolbarViews.selectIcon
    refreshButtonView = toolbarViews.refreshButton
    flipButtonView = toolbarViews.flipButton
    flipIconView = toolbarViews.flipIcon
    hasSelectButton = showSelectButton
    // Flip (original/translated) is a permanent control outside select mode when
    // there's no select button; with select mode it stays hidden until entered.
    flipButtonView?.visibility = if (showSelectButton) View.GONE else View.VISIBLE

    val bottomInset = OverlayInsets.bottomInset(windowManager, serviceContext.resources)
    // Extra padding above the nav bar so the bar doesn't sit flush at the screen edge.
    // Host pill mode: full width, the lower pill in place of the host's main pill (the
    // window's shadow room below it is taken off the offset).
    val hostPill = OverlayChromeFactory.hostPillMode
    val bottomOffset = bottomInset + dpToPx(16) -
      (if (hostPill) dpToPx(OverlayChromeFactory.HOST_SHADOW_ROOM_DP) else 0)
    val lp: android.view.ViewGroup.LayoutParams =
      if (container != null) {
        android.widget.FrameLayout.LayoutParams(
          if (hostPill) android.view.ViewGroup.LayoutParams.MATCH_PARENT else android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
          android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
          gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
          bottomMargin = bottomOffset
        }
      } else {
        WindowManager.LayoutParams(
          if (hostPill) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          windowType(),
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        ).apply {
          gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
          x = 0
          y = bottomOffset
          windowAnimations = 0
          // y already clears the navigation bar: the window must not fit the system-bar
          // insets as well, or the pill sits a nav-bar height higher than the main pill.
          // Full display width too, like the main pill's width formula.
          spanFullDisplay()
        }
      }

    // Host keeps its pill: only the buttons change (see hostToolbarShownListener).
    val swapListener = OverlayChromeFactory.hostToolbarShownListener.takeIf { hostPill }
    if (swapListener != null) {
      barButtons(toolbar).forEach { it.alpha = 0f }
    }
    addChromeView(toolbar, lp)
    toolbarView = toolbar
    toolbarParams = lp as? WindowManager.LayoutParams
    toolbarShowSelectButton = showSelectButton
    if (swapListener != null) {
      hostToolbarReported = true
      toolbar.post {
        if (toolbarView !== toolbar) return@post
        swapListener(true)
        barButtons(toolbar).forEach {
          it.animate().alpha(1f).setDuration(BUTTON_SWAP_MS).start()
        }
      }
    }
    // The host pill stays where the main pill is.
    if (!hostPill) makeToolbarDraggable(toolbar)
  }

  private var dragStartRawX = 0f
  private var dragStartRawY = 0f
  private var dragStartTx = 0f
  private var dragStartTy = 0f
  private var dragStartWinX = 0
  private var dragStartWinY = 0

  /**
   * Makes the toolbar draggable from anywhere on its bar/grip that isn't a button
   * (buttons consume their own clicks). Container mode moves via translation;
   * window mode updates the WindowManager params. Drag is vertical + horizontal,
   * clamped so the bar stays on screen.
   */
  @android.annotation.SuppressLint("ClickableViewAccessibility")
  private fun makeToolbarDraggable(toolbar: View) {
    val touchSlop = android.view.ViewConfiguration.get(serviceContext).scaledTouchSlop
    var dragging = false
    toolbar.setOnTouchListener { v, event ->
      when (event.actionMasked) {
        android.view.MotionEvent.ACTION_DOWN -> {
          dragStartRawX = event.rawX
          dragStartRawY = event.rawY
          dragStartTx = v.translationX
          dragStartTy = v.translationY
          dragStartWinX = toolbarParams?.x ?: 0
          dragStartWinY = toolbarParams?.y ?: 0
          dragging = false
          true
        }
        android.view.MotionEvent.ACTION_MOVE -> {
          val dx = event.rawX - dragStartRawX
          val dy = event.rawY - dragStartRawY
          if (!dragging && (kotlin.math.abs(dx) > touchSlop || kotlin.math.abs(dy) > touchSlop)) {
            dragging = true
          }
          if (dragging) {
            val params = toolbarParams
            if (container != null) {
              val parent = v.parent as? android.view.View
              val maxY = (parent?.height ?: 0) - v.height
              v.translationX = dragStartTx + dx
              v.translationY = (dragStartTy + dy).coerceIn(-maxY.toFloat(), 0f)
            } else if (params != null) {
              val maxY = OverlayInsets.contentBounds(windowManager).bottom - v.height
              params.x = (dragStartWinX + dx.toInt())
              params.y = (dragStartWinY - dy.toInt()).coerceIn(dpToPx(8), maxY.coerceAtLeast(dpToPx(8)))
              runCatching { windowManager.updateViewLayout(v, params) }
            }
          }
          true
        }
        android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
          if (!dragging) v.performClick()
          dragging = false
          true
        }
        else -> false
      }
    }
  }

  private var toolbarExiting = false

  /** The host was told its pill is covered by the toolbar (button swap mode). */
  private var hostToolbarReported = false

  /** The buttons inside the host-mode toolbar bar (root > bar > cells). */
  private fun barButtons(toolbar: View): List<View> {
    // Host pill mode: the whole language pill fades in above the host's pill (the pill
    // below it looks the same as the host's, so it stays as it is).
    if (OverlayChromeFactory.hostPillMode) {
      return listOfNotNull((toolbar as? android.view.ViewGroup)?.getChildAt(0))
    }
    val bar = (toolbar as? android.view.ViewGroup)?.getChildAt(0) as? android.view.ViewGroup ?: return emptyList()
    return (0 until bar.childCount).map { bar.getChildAt(it) }
  }

  private fun reportHostToolbarGone() {
    if (!hostToolbarReported) return
    hostToolbarReported = false
    OverlayChromeFactory.hostToolbarShownListener?.invoke(false)
  }

  /**
   * Closing the translation: only the toolbar pill animates (standard Material exit —
   * slide down + fade, 200ms, accelerate); everything else then goes at once in [onEnd].
   */
  fun animateToolbarOut(onEnd: () -> Unit) {
    val tv = toolbarView
    if (tv == null || !tv.isAttachedToWindow || tv.height == 0) {
      onEnd()
      return
    }
    if (toolbarExiting) return
    toolbarExiting = true
    if (hostToolbarReported) {
      // Button swap mode: the pill stays, its buttons fade out; the host's own pill
      // (same place) takes over before the toolbar goes.
      val buttons = barButtons(tv)
      buttons.forEach { it.animate().alpha(0f).setDuration(BUTTON_SWAP_MS).start() }
      tv.postDelayed({
        toolbarExiting = false
        reportHostToolbarGone()
        tv.post { onEnd() }
      }, BUTTON_SWAP_MS)
      return
    }
    tv.animate()
      .translationY(tv.height.toFloat() + dpToPx(16))
      .alpha(0f)
      .setDuration(200L)
      .setInterpolator(android.view.animation.PathInterpolator(0.4f, 0f, 1f, 1f))
      .withEndAction {
        toolbarExiting = false
        onEnd()
      }
      .start()
  }

  fun removeToolbar() {
    reportHostToolbarGone()
    toolbarExiting = false
    toolbarView?.animate()?.cancel()
    toolbarView?.let {
      removeChromeView(it)
      toolbarView = null
      toolbarParams = null
      toolbarShowSelectButton = null
      sourceLabelView = null
      targetLabelView = null
      readingOrderButtonView = null
      readingOrderIconView = null
      selectIconView = null
      refreshButtonView = null
      flipButtonView = null
      flipIconView = null
    }
  }

  /** Select-mode toolbar slot: flip joins in select mode; refresh stays put —
   *  hiding it when select mode engaged (by tapping the translated text) made
   *  the refresh control vanish mid-read, which users hit as a bug. */
  fun setSelectModeUi(active: Boolean) {
    val onSurface = OverlayChromeFactory.palette(serviceContext).onSurface
    val activeTint = OverlayChromeFactory.activeIconTint(serviceContext)
    selectIconView?.setColorFilter(if (active) activeTint else onSurface)
    refreshButtonView?.visibility = View.VISIBLE
    // Without a select button, flip is a permanent control — only hide it when
    // leaving select mode if select mode is what made it visible.
    flipButtonView?.visibility =
      if (active) View.VISIBLE else if (hasSelectButton) View.GONE else View.VISIBLE
    if (!active) flipIconView?.setColorFilter(onSurface)
  }

  fun setFlipActive(active: Boolean) {
    flipIconView?.setColorFilter(
      if (active) OverlayChromeFactory.activeIconTint(serviceContext)
      else OverlayChromeFactory.palette(serviceContext).onSurface,
    )
  }

  fun updateToolbarState(
    forcedSourceLanguage: Language?,
    forcedTargetLanguage: Language?,
    readingOrder: ReadingOrder?,
    isAutoSource: Boolean,
  ) {
    sourceLabelView?.text = OverlayChromeFactory.formatSourceLabel(forcedSourceLanguage, isAutoSource)
    val currentTarget = forcedTargetLanguage ?: service.langStateManager.languageByCode(settingsManager.settings.value.defaultTargetLanguageCode)
    targetLabelView?.text = currentTarget?.shortDisplayName ?: "?"
    OverlayChromeFactory.updateReadingOrderButtonState(
      readingButton = readingOrderButtonView,
      readingIcon = readingOrderIconView,
      visible = forcedSourceLanguage?.code == "ja",
      readingOrder = readingOrder,
    )
  }

  fun showDotsMenu() {
    menuManager.showDotsMenu(
      listOf(
        "Open App" to {
          service.deactivate()
          val intent = Intent(serviceContext, MainActivity::class.java)
          intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          serviceContext.startActivity(intent)
        },
        "Disable Service" to {
          service.deactivate()
          service.disableService()
        },
      ),
    )
  }

  fun showLanguagePicker(
    isSource: Boolean,
    rowsProvider: () -> List<dev.davidv.translator.OverlayLanguagePickerRow>,
    onToggleFavorite: (Language, Boolean) -> Unit,
    onDelete: (Language) -> Unit,
    onPick: (Language?) -> Unit,
  ) {
    menuManager.showLanguagePicker(
      isSource,
      rowsProvider,
      onToggleFavorite = onToggleFavorite,
      onDelete = onDelete,
      onPick = onPick,
    )
  }

  fun isMenuShowing(): Boolean = menuManager.isShowing()

  fun dismissMenu() {
    menuManager.dismiss()
  }

  fun showBitmapOverlay(
    bitmap: Bitmap,
    bounds: Rect,
    tapToCopy: Boolean = true,
  ) {
    val imageView = ImageView(serviceContext)
    imageView.setImageBitmap(bitmap)
    imageView.scaleType = ImageView.ScaleType.FIT_XY
    // A translated circled area gets rounded corners inside the host's corner brackets.
    val corner = OverlayChromeFactory.hostCutoutCornerPx
    if (corner > 0) {
      imageView.outlineProvider =
        object : android.view.ViewOutlineProvider() {
          override fun getOutline(view: View, outline: android.graphics.Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, corner.toFloat())
          }
        }
      imageView.clipToOutline = true
    }

    val lp: android.view.ViewGroup.LayoutParams =
      if (container != null) {
        android.widget.FrameLayout.LayoutParams(bounds.width(), bounds.height()).apply {
          leftMargin = bounds.left
          topMargin = bounds.top
        }
      } else {
        WindowManager.LayoutParams(
          bounds.width(),
          bounds.height(),
          windowType(),
          // tapToCopy: the window must consume taps (word selection). Pass-through
          // mode (live screen under a long-press translate) keeps NOT_TOUCHABLE so
          // taps/swipes reach the app below and the overlay auto-clears via
          // onAccessibilityEvent. NOT_FOCUSABLE keeps the app below focused.
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            (if (tapToCopy) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        ).apply {
          gravity = Gravity.TOP or Gravity.START
          x = bounds.left
          y = bounds.top
          spanFullDisplay()
        }
      }

    if (tapToCopy) {
      // Tap or long-press the translated result to switch to the word-selection surface
      // (tap a word → floating Copy/Share/Search bar), matching the SearchAndTranslate
      // text-selection UX. Only wired when the result should be interactive — the
      // long-press/live-screen mode needs the taps to reach the app underneath.
      imageView.setOnClickListener { service.toggleSelectMode() }
      imageView.setOnLongClickListener {
        service.toggleSelectMode()
        true
      }
    }

    addChromeView(imageView, lp)
    translationOverlays.add(imageView)
    raiseBorder()
    raiseToolbar()
    ensureTouchWatcher()
  }

  /**
   * The frozen select-text surface: one touchable window over the translated region hosting the
   * same Compose selection stack as the assistant. A Dialog rather than a raw WindowManager view
   * because the word-selection action bar needs `startActionMode(TYPE_FLOATING)`, which only a
   * DecorView provides; NOT_TOUCH_MODAL keeps the toolbar's own window clickable, and the back key
   * cancels the dialog (the service then exits select mode via `onDismiss`).
   */
  fun showSelectSurface(
    state: SelectionSurfaceState,
    region: Rect,
    onDismiss: () -> Unit,
  ) {
    if (container != null) {
      // In-activity hosting: the selection surface is a child view, not a dialog window
      // (no SYSTEM_ALERT_WINDOW / a11y overlay window type is available to us).
      val host = WindowComposeHost(serviceContext)
      host.setContent { SelectionSurface(state) }
      val lp = android.widget.FrameLayout.LayoutParams(region.width(), region.height()).apply {
        leftMargin = region.left
        topMargin = region.top
      }
      container.addView(host.view, lp)
      selectHost = host
      selectSurfaceView = host.view
      host.view.setOnClickListener { onDismiss() }
    } else {
      val dialog = Dialog(serviceContext, android.R.style.Theme_Material_NoActionBar)
      val host = WindowComposeHost(serviceContext)
      host.setContent { SelectionSurface(state) }
      dialog.setContentView(host.view)
      dialog.setCanceledOnTouchOutside(false)
      dialog.window?.apply {
        setType(windowType())
        addFlags(
          WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        )
        clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        setWindowAnimations(0)
        setGravity(Gravity.TOP or Gravity.START)
        attributes =
          attributes.apply {
            x = region.left
            y = region.top
            width = region.width()
            height = region.height()
            spanFullDisplay()
          }
        decorView.setPadding(0, 0, 0, 0)
        host.installOn(decorView)
      }
      dialog.setOnCancelListener { onDismiss() }
      dialog.show()
      selectDialog = dialog
      selectHost = host
    }
    raiseToolbar()
  }

  fun removeSelectSurface() {
    selectSurfaceView?.let {
      container?.removeView(it)
      selectSurfaceView = null
    }
    selectHost?.let {
      if (selectSurfaceView == null) it.dispose()
    }
    selectHost = null
    val dialog = selectDialog ?: return
    selectDialog = null
    dialog.setOnCancelListener(null)
    dialog.dismiss()
  }

  fun hasSelectSurface(): Boolean = selectDialog != null || selectSurfaceView != null

  /** A 1×1 watcher window: WATCH_OUTSIDE_TOUCH fires ACTION_OUTSIDE on the *down* of
   *  any touch anywhere on screen, and NOT_TOUCH_MODAL lets that same touch reach the
   *  app — so a tap or swipe both clear the result instantly and pass straight through. */
  @android.annotation.SuppressLint("ClickableViewAccessibility")
  private fun ensureTouchWatcher() {
    if (touchWatcher != null) return
    val watcher = View(serviceContext)
    watcher.setOnTouchListener { _, event ->
      // The system zeroes ACTION_OUTSIDE coordinates unless the touched window belongs to our
      // own UID: real coordinates mean the touch landed on our chrome (toolbar, menus, their
      // dismiss layer), which can't change the screen underneath — keep the overlays up.
      if (event.action == MotionEvent.ACTION_OUTSIDE && event.rawX == 0f && event.rawY == 0f) {
        removeTranslationOverlays()
      }
      false
    }
    val lp: android.view.ViewGroup.LayoutParams =
      if (container != null) {
        android.widget.FrameLayout.LayoutParams(1, 1)
      } else {
        WindowManager.LayoutParams(
          1,
          1,
          windowType(),
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        ).apply {
          gravity = Gravity.TOP or Gravity.START
          windowAnimations = 0
        }
      }
    addChromeView(watcher, lp)
    touchWatcher = watcher
  }

  private fun removeTouchWatcher() {
    touchWatcher?.let {
      try {
        if (container != null) container.removeView(it) else windowManager.removeView(it)
      } catch (_: Exception) {
      }
    }
    touchWatcher = null
  }

  /** The detect-pass progress animation, drawn over the live screen itself: a transparent
   *  non-touchable window whose scan pills appear once the detector reports regions. */
  fun showScanOverlay(
    state: SelectionSurfaceState,
    region: Rect,
  ) {
    if (scanHost != null) return
    val host = WindowComposeHost(serviceContext)
    host.setContent {
      state.regions.value?.let {
        ScanAnimationOverlay(regions = it, modifier = Modifier.fillMaxSize())
      }
    }
    if (container != null) {
      val lp = android.widget.FrameLayout.LayoutParams(region.width(), region.height()).apply {
        leftMargin = region.left
        topMargin = region.top
      }
      container.addView(host.view, lp)
    } else {
      val params =
        WindowManager.LayoutParams(
          region.width(),
          region.height(),
          windowType(),
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        )
      params.gravity = Gravity.TOP or Gravity.START
      params.x = region.left
      params.y = region.top
      params.spanFullDisplay()
      params.windowAnimations = 0
      windowManager.addView(host.view, params)
    }
    scanHost = host
  }

  private fun removeScanOverlay() {
    scanHost?.let {
      try {
        if (container != null) container.removeView(it.view) else windowManager.removeView(it.view)
      } catch (_: Exception) {
      }
      it.dispose()
    }
    scanHost = null
  }

  fun showOverlayMessage(message: String) {
    val p = OverlayChromeFactory.palette(serviceContext)
    val textView = TextView(serviceContext)
    textView.text = message
    textView.setTextColor(p.onSurface)
    textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
    val pad = dpToPx(16)
    textView.setPadding(pad, pad, pad, pad)
    val bg = GradientDrawable()
    bg.setColor(p.barColor)
    bg.cornerRadius = dpToPx(16).toFloat()
    bg.setStroke(dpToPx(1), p.barStroke)
    textView.background = bg

    if (container != null) {
      val lp = android.widget.FrameLayout.LayoutParams(
        android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
        android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
      ).apply {
        gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        bottomMargin = dpToPx(80)
      }
      container.addView(textView, lp)
    } else {
      val params =
        WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          windowType(),
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
          PixelFormat.TRANSLUCENT,
        )
      params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
      params.y = dpToPx(80)
      windowManager.addView(textView, params)
    }
    messageView = textView
    handler.postDelayed({
      if (messageView === textView) messageView = null
      try {
        if (container != null) container.removeView(textView) else windowManager.removeView(textView)
      } catch (_: Exception) {
      }
    }, 3000)
  }

  /**
   * Sets the alpha of every window this UI owns ([1f] = normal). The system's
   * back-gesture arrow is drawn *below* accessibility overlays, so during a predictive
   * back gesture they must become transparent to keep the arrow visible.
   */
  fun setOverlayAlpha(alpha: Float) {
    // The toolbar pill stays: it sits at the bottom, away from the edge arrow, and only
    // it animates (slides out) when the back gesture completes.
    borderView?.alpha = alpha
    touchWatcher?.alpha = alpha
    scanHost?.view?.alpha = alpha
    selectDialog?.window?.decorView?.alpha = alpha
    messageView?.alpha = alpha
    translationOverlays.forEach { it.alpha = alpha }
    menuChildren.forEach { it.alpha = alpha }
  }

  fun hasToolbar(): Boolean = toolbarView != null

  /** Re-inserts the toolbar so it stacks above windows added after it (result bitmap,
   *  select surface) — windows stack in insertion order. */
  private fun raiseToolbar() {
    val tv = toolbarView ?: return
    runCatching {
      if (container != null) {
        container.removeView(tv)
        container.addView(tv, tv.layoutParams)
      } else {
        // Container mode stores FrameLayout.LayoutParams, so toolbarParams is null there;
        // the window path needs the original WindowManager.LayoutParams to re-add.
        val tp = toolbarParams ?: return
        windowManager.removeView(tv)
        windowManager.addView(tv, tp)
      }
    }
  }

  fun removeTranslationOverlays() {
    for (view in translationOverlays) {
      try {
        if (container != null) container.removeView(view) else windowManager.removeView(view)
      } catch (_: Exception) {
      }
    }
    translationOverlays.clear()
    removeScanOverlay()
    removeTouchWatcher()
  }

  fun getStatusBarHeight(): Int = OverlayInsets.topInset(windowManager, serviceContext.resources)

  fun showBorderWave() {
    // No coloured screen frame while translating: the overlay shows only the translation.
    if (!SHOW_BORDER_WAVE) return
    if (borderView != null) return
    val view = BorderWaveView.create(serviceContext)
    if (container != null) {
      container.addView(
        view,
        android.widget.FrameLayout.LayoutParams(
          android.view.ViewGroup.LayoutParams.MATCH_PARENT,
          android.view.ViewGroup.LayoutParams.MATCH_PARENT,
        ),
      )
    } else {
      val params =
        WindowManager.LayoutParams(
          WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.MATCH_PARENT,
          windowType(),
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        )
      params.spanFullDisplay()
      windowManager.addView(view, params)
      borderParams = params
    }
    borderView = view
    view.startAnimation()
  }

  fun removeBorderWave() {
    borderView?.stopAnimation()
    borderView?.let {
      try {
        if (container != null) container.removeView(it) else windowManager.removeView(it)
      } catch (_: Exception) {
      }
    }
    borderView = null
    borderParams = null
  }

  /** Keeps the border above translation results added after it, which would cover it. */
  private fun raiseBorder() {
    val bv = borderView ?: return
    runCatching {
      if (container != null) {
        container.removeView(bv)
        container.addView(bv, bv.layoutParams)
      } else {
        val bp = borderParams ?: return
        windowManager.removeView(bv)
        windowManager.addView(bv, bp)
      }
    }
  }

  fun cleanup() {
    handler.removeCallbacksAndMessages(null)
    launcherBubble?.remove()
    launcherBubble = null
  }

  // Rounded like Compose's roundToPx, so chrome in place of the host pill matches it to the pixel.
  fun dpToPx(dp: Int): Int = Math.round(dp * serviceContext.resources.displayMetrics.density)
}
