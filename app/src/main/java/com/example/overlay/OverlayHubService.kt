package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Choreographer
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.R
import com.example.capture.CaptureTarget
import com.example.capture.QuickCaptureActivity
import com.example.capture.QuickCaptureService
import com.example.core.AppContainer
import com.example.data.model.OverlayHubTab
import com.example.ui.components.OverlayModalHostController
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

private const val OVERLAY_CHANNEL_ID = "overlay_hub_bubble_channel"
private const val OVERLAY_NOTIFICATION_ID = 4188

class OverlayHubService : Service(), OverlayVisibilityDelegate {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val mainHandler = Handler(Looper.getMainLooper())

  private lateinit var windowManager: WindowManager
  private lateinit var appContainer: AppContainer

  private var bubbleView: DraggableBubbleFrameLayout? = null
  private var bubbleParams: WindowManager.LayoutParams? = null
  private var bubbleLifecycleOwner: OverlayLifecycleOwner? = null

  private var hubView: HubRootFrameLayout? = null
  private var hubParams: WindowManager.LayoutParams? = null
  private var hubLifecycleOwner: OverlayLifecycleOwner? = null

  private val modalController = OverlayModalHostController()
  private var currentRatioLabel by mutableStateOf("Auto")
  private var latestPrefs = com.example.data.local.UserPreferences()
  private var lastCornerAnchor = com.example.data.model.OverlayCornerAnchor.TOP_RIGHT
  private var hasCustomHubPosition = false
  private var currentHiddenForCapture = false

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    appContainer = AppContainer.getInstance(applicationContext)
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_TOGGLE_EXPAND -> {
        if (Settings.canDrawOverlays(this)) {
          val cur = appContainer.overlayHubCoordinator.state.value.isExpanded
          appContainer.overlayHubCoordinator.setExpanded(!cur)
        }
        return START_NOT_STICKY
      }
      ACTION_EXPAND_TAB -> {
        val tabName = intent.getStringExtra(EXTRA_TAB)
        val tab = OverlayHubTab.entries.firstOrNull { it.name == tabName }
        ensureOverlayInitialized(startExpanded = true, initialTab = tab)
        return START_NOT_STICKY
      }
      else -> {
        val expand = intent?.getBooleanExtra(EXTRA_START_EXPANDED, false) ?: false
        val tabName = intent?.getStringExtra(EXTRA_TAB)
        val tab = OverlayHubTab.entries.firstOrNull { it.name == tabName }
        ensureOverlayInitialized(startExpanded = expand, initialTab = tab)
      }
    }
    return START_NOT_STICKY
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    updateHubLayoutBounds(recenterIfFirst = false)
    snapBubbleInsideScreen()
  }

  override fun onDestroy() {
    mainHandler.removeCallbacksAndMessages(null)
    appContainer.overlayHubCoordinator.attachServiceDelegate(null)
    appContainer.overlayHubCoordinator.setServiceRunning(false)
    removeOverlayWindows()
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun setHiddenForCleanCapture(hidden: Boolean, onFrameCleared: () -> Unit) {
    mainHandler.post {
      currentHiddenForCapture = hidden
      syncWindowVisibilities()
      val called = AtomicBoolean(false)
      val done = {
        if (called.compareAndSet(false, true)) {
          onFrameCleared()
        }
      }
      Choreographer.getInstance().postFrameCallback { done() }
      mainHandler.postDelayed({ done() }, 60L)
    }
  }

  override fun revealAfterCleanCapture(openTab: OverlayHubTab?) {
    mainHandler.post {
      currentHiddenForCapture = false
      syncWindowVisibilities()
      updateHubLayoutBounds(recenterIfFirst = false)
    }
  }

  private fun ensureOverlayInitialized(startExpanded: Boolean, initialTab: OverlayHubTab?) {
    if (!Settings.canDrawOverlays(this)) {
      stopSelf()
      return
    }
    startForegroundCompat()

    appContainer.overlayHubCoordinator.attachServiceDelegate(this)
    appContainer.overlayHubCoordinator.setServiceRunning(true)

    if (bubbleView == null || hubView == null) {
      createOverlayWindows()
      observeCoordinatorAndPreferences()
    }

    if (initialTab != null) {
      appContainer.overlayHubCoordinator.setExpanded(startExpanded, tab = initialTab)
    } else if (startExpanded) {
      appContainer.overlayHubCoordinator.setExpanded(true)
    }
    syncWindowVisibilities()
    updateHubLayoutBounds(recenterIfFirst = !hasCustomHubPosition)
  }

  private fun createOverlayWindows() {
    val (screenW, screenH, density) = readDisplayMetricsPx()
    val overlayType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
      }

    // 1. Floating Bubble Window
    val bubbleSizePx = (56f * density).roundToInt()
    val startBubblePos =
      OverlayRatioCalculator.snapBubblePosition(
        xPx = screenW - bubbleSizePx - (12f * density).roundToInt(),
        yPx = (screenH * 0.28f).roundToInt(),
        bubbleSizePx = bubbleSizePx,
        screenWidthPx = screenW,
        screenHeightPx = screenH,
      )

    val bParams =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayType,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = startBubblePos.x
        y = startBubblePos.y
      }

    val bLifecycle = OverlayLifecycleOwner()
    val bContainer =
      DraggableBubbleFrameLayout(
        context = this,
        shouldInterceptTapWhenCollapsed = {
          !appContainer.overlayHubCoordinator.state.value.isBubbleQuickMenuOpen
        },
        onDragDelta = { dx, dy ->
          val (sw, sh, d) = readDisplayMetricsPx()
          val wPx = (bubbleView?.width ?: (56f * d).roundToInt()).coerceAtLeast(1)
          val hPx = (bubbleView?.height ?: (56f * d).roundToInt()).coerceAtLeast(1)
          bParams.x = (bParams.x + dx).roundToInt().coerceIn(0, (sw - wPx).coerceAtLeast(0))
          bParams.y = (bParams.y + dy).roundToInt().coerceIn(0, (sh - hPx).coerceAtLeast(0))
          bubbleView?.let { runCatching { windowManager.updateViewLayout(it, bParams) } }
        },
        onDragFinished = { snapBubbleInsideScreen() },
        onSingleTap = {
          val state = appContainer.overlayHubCoordinator.state.value
          if (state.isBubbleQuickMenuOpen) {
            appContainer.overlayHubCoordinator.setBubbleQuickMenuOpen(false)
          } else {
            appContainer.overlayHubCoordinator.setExpanded(true)
          }
        },
        onLongPress = {
          val cur = appContainer.overlayHubCoordinator.state.value.isBubbleQuickMenuOpen
          appContainer.overlayHubCoordinator.setBubbleQuickMenuOpen(!cur)
        },
      )

    val bCompose =
      ComposeView(this).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent {
          val prefs by
            appContainer.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
              initialValue = com.example.data.local.UserPreferences()
            )
          val quickScan by appContainer.quickScanCoordinator.uiState.collectAsStateWithLifecycle()
          val hubState by appContainer.overlayHubCoordinator.state.collectAsStateWithLifecycle()

          OverlayBubbleBadgeContent(
            preferences = prefs,
            quickScanState = quickScan,
            isQuickMenuOpen = hubState.isBubbleQuickMenuOpen,
            onExpandHub = { appContainer.overlayHubCoordinator.setExpanded(true) },
            onQuickCleanScan = { triggerBubbleCleanScan() },
            onCloseOverlay = { stopSelf() },
          )
        }
      }

    bLifecycle.attachToView(bContainer)
    bContainer.addView(bCompose)
    windowManager.addView(bContainer, bParams)
    bLifecycle.onCreateAndResume()

    bubbleView = bContainer
    bubbleParams = bParams
    bubbleLifecycleOwner = bLifecycle

    // 2. Expandable Overlay-Hub Window
    val initialDims =
      OverlayRatioCalculator.computeWindowDimensions(
        screenWidthDp = (screenW / density).roundToInt(),
        screenHeightDp = (screenH / density).roundToInt(),
        activeTab = appContainer.overlayHubCoordinator.state.value.activeTab,
        hasChampionDetailOpen = false,
        ratioPreset = com.example.data.model.OverlayWindowRatioPreset.AUTO,
        sizePreset = com.example.data.model.OverlaySizePreset.MEDIUM,
      )
    currentRatioLabel = initialDims.ratioLabel
    val initWidthPx = (initialDims.widthDp * density).roundToInt()
    val initHeightPx = (initialDims.heightDp * density).roundToInt()
    val initHubPos =
      OverlayRatioCalculator.cornerWindowPosition(
        anchor = latestPrefs.overlayCornerAnchor,
        windowWidthPx = initWidthPx,
        windowHeightPx = initHeightPx,
        screenWidthPx = screenW,
        screenHeightPx = screenH,
      )

    val hParams =
      WindowManager.LayoutParams(
        initWidthPx,
        initHeightPx,
        overlayType,
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
          WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = initHubPos.x
        y = initHubPos.y
        @Suppress("DEPRECATION")
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
      }

    lateinit var hLifecycleRef: OverlayLifecycleOwner
    val hLifecycle =
      OverlayLifecycleOwner(
        onBackFallback = { appContainer.overlayHubCoordinator.setExpanded(false) }
      )
    hLifecycleRef = hLifecycle

    val hContainer =
      HubRootFrameLayout(
        context = this,
        onBackPressed = {
          if (!modalController.dismissTop()) {
            hLifecycleRef.onBackPressedDispatcher.onBackPressed()
          }
        },
      )

    val hCompose =
      ComposeView(this).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent {
          OverlayHubRootContent(
            appContainer = appContainer,
            ratioLabel = currentRatioLabel,
            modalController = modalController,
            onDragBy = { dx, dy -> dragHubBy(dx, dy) },
            onDragEnd = { clampHubPosition() },
            onMinimizeToBubble = { appContainer.overlayHubCoordinator.setExpanded(false) },
            onOpenMainApp = { openMainAppFromOverlay() },
            onCloseService = { stopSelf() },
            onStartCountdownScan = { target -> startCountdownCleanCapture(target) },
          )
        }
      }

    hLifecycle.attachToView(hContainer)
    hContainer.addView(hCompose)
    hContainer.visibility = View.GONE
    windowManager.addView(hContainer, hParams)
    hLifecycle.onCreateAndResume()

    hubView = hContainer
    hubParams = hParams
    hubLifecycleOwner = hLifecycle
  }

  private fun observeCoordinatorAndPreferences() {
    serviceScope.launch {
      combine(
          appContainer.overlayHubCoordinator.state,
          appContainer.preferencesRepository.preferencesFlow,
        ) { hubState, prefs ->
          hubState to prefs
        }
        .collect { (hubState, prefs) ->
          val cornerChanged = prefs.overlayCornerAnchor != lastCornerAnchor
          if (cornerChanged) {
            lastCornerAnchor = prefs.overlayCornerAnchor
            hasCustomHubPosition = false
          }
          latestPrefs = prefs
          syncWindowVisibilities()
          if (hubState.isExpanded) {
            updateHubLayoutBounds(
              recenterIfFirst = !hasCustomHubPosition || cornerChanged,
              ratioPreset = prefs.overlayRatioPreset,
              sizePreset = prefs.overlaySizePreset,
              activeTab = hubState.activeTab,
              anchor = prefs.overlayCornerAnchor,
            )
          }
        }
    }
  }

  private fun syncWindowVisibilities() {
    val hubState = appContainer.overlayHubCoordinator.state.value
    val hideAll = currentHiddenForCapture || hubState.isHiddenForCleanCapture
    if (hideAll) {
      bubbleView?.visibility = View.INVISIBLE
      hubView?.visibility = if (hubState.isExpanded) View.INVISIBLE else View.GONE
    } else if (hubState.isExpanded) {
      bubbleView?.visibility = View.GONE
      hubView?.visibility = View.VISIBLE
    } else {
      bubbleView?.visibility = View.VISIBLE
      hubView?.visibility = View.GONE
    }
  }

  private fun updateHubLayoutBounds(
    recenterIfFirst: Boolean,
    ratioPreset: com.example.data.model.OverlayWindowRatioPreset = latestPrefs.overlayRatioPreset,
    sizePreset: com.example.data.model.OverlaySizePreset = latestPrefs.overlaySizePreset,
    activeTab: OverlayHubTab? = null,
    anchor: com.example.data.model.OverlayCornerAnchor = latestPrefs.overlayCornerAnchor,
  ) {
    val hView = hubView ?: return
    val hParams = hubParams ?: return
    val (screenW, screenH, density) = readDisplayMetricsPx()
    val state = appContainer.overlayHubCoordinator.state.value

    val dims =
      OverlayRatioCalculator.computeWindowDimensions(
        screenWidthDp = (screenW / density).roundToInt(),
        screenHeightDp = (screenH / density).roundToInt(),
        activeTab = activeTab ?: state.activeTab,
        ratioPreset = ratioPreset,
        sizePreset = sizePreset,
      )
    currentRatioLabel = dims.ratioLabel
    val newW = (dims.widthDp * density).roundToInt()
    val newH = (dims.heightDp * density).roundToInt()

    val pos =
      if (recenterIfFirst) {
        OverlayRatioCalculator.cornerWindowPosition(
          anchor = anchor,
          windowWidthPx = newW,
          windowHeightPx = newH,
          screenWidthPx = screenW,
          screenHeightPx = screenH,
        )
      } else {
        OverlayRatioCalculator.clampWindowPosition(
          xPx = hParams.x,
          yPx = hParams.y,
          windowWidthPx = newW,
          windowHeightPx = newH,
          screenWidthPx = screenW,
          screenHeightPx = screenH,
        )
      }

    if (hParams.width != newW || hParams.height != newH || hParams.x != pos.x || hParams.y != pos.y) {
      hParams.width = newW
      hParams.height = newH
      hParams.x = pos.x
      hParams.y = pos.y
      if (hView.isAttachedToWindow) {
        runCatching { windowManager.updateViewLayout(hView, hParams) }
      }
    }
  }

  private fun dragHubBy(dx: Float, dy: Float) {
    val hView = hubView ?: return
    val hParams = hubParams ?: return
    val (screenW, screenH, _) = readDisplayMetricsPx()
    hasCustomHubPosition = true
    val clamped =
      OverlayRatioCalculator.clampWindowPosition(
        xPx = (hParams.x + dx).roundToInt(),
        yPx = (hParams.y + dy).roundToInt(),
        windowWidthPx = hParams.width,
        windowHeightPx = hParams.height,
        screenWidthPx = screenW,
        screenHeightPx = screenH,
      )
    hParams.x = clamped.x
    hParams.y = clamped.y
    if (hView.isAttachedToWindow) {
      runCatching { windowManager.updateViewLayout(hView, hParams) }
    }
  }

  private fun clampHubPosition() {
    val hView = hubView ?: return
    val hParams = hubParams ?: return
    val (screenW, screenH, _) = readDisplayMetricsPx()
    val clamped =
      OverlayRatioCalculator.clampWindowPosition(
        xPx = hParams.x,
        yPx = hParams.y,
        windowWidthPx = hParams.width,
        windowHeightPx = hParams.height,
        screenWidthPx = screenW,
        screenHeightPx = screenH,
      )
    hParams.x = clamped.x
    hParams.y = clamped.y
    if (hView.isAttachedToWindow) {
      runCatching { windowManager.updateViewLayout(hView, hParams) }
    }
  }

  private fun snapBubbleInsideScreen() {
    val bView = bubbleView ?: return
    val bParams = bubbleParams ?: return
    val (screenW, screenH, density) = readDisplayMetricsPx()
    val bSize = (bView.width.takeIf { it > 0 } ?: (56f * density).roundToInt())
    val snapped =
      OverlayRatioCalculator.snapBubblePosition(
        xPx = bParams.x,
        yPx = bParams.y,
        bubbleSizePx = bSize,
        screenWidthPx = screenW,
        screenHeightPx = screenH,
      )
    bParams.x = snapped.x
    bParams.y = snapped.y
    if (bView.isAttachedToWindow) {
      runCatching { windowManager.updateViewLayout(bView, bParams) }
    }
  }

  private fun startCountdownCleanCapture(target: CaptureTarget) {
    appContainer.overlayHubCoordinator.setBubbleQuickMenuOpen(false)
    appContainer.overlayHubCoordinator.setLiveConsumer(LiveCaptureConsumer.OVERLAY_HUB)
    appContainer.quickScanCoordinator.setCaptureTarget(target)

    val countdownSec = latestPrefs.overlayCountdownSeconds.coerceIn(0, 3)
    if (appContainer.quickScanCoordinator.uiState.value.isQuickCaptureActive) {
      if (countdownSec > 0) {
        appContainer.overlayHubCoordinator.setExpanded(false)
        appContainer.quickScanCoordinator.startCountdownAndCapture(countdownSec) {
          QuickCaptureService.triggerCapture(applicationContext, delayMs = 40L)
        }
      } else {
        QuickCaptureService.triggerCapture(applicationContext, delayMs = 80L)
      }
    } else {
      OverlayActionBridge.launchMediaProjectionConsent(applicationContext) { resultCode, data ->
        if (resultCode == android.app.Activity.RESULT_OK && data != null) {
          if (countdownSec > 0) {
            appContainer.overlayHubCoordinator.setExpanded(false)
            appContainer.quickScanCoordinator.startCountdownAndCapture(countdownSec) {
              QuickCaptureService.triggerCapture(applicationContext, delayMs = 80L)
            }
          } else {
            QuickCaptureService.triggerCapture(applicationContext, delayMs = 600L)
          }
        } else {
          appContainer.overlayHubCoordinator.setExpanded(true, OverlayHubTab.SCAN)
        }
      }
    }
  }

  private fun triggerBubbleCleanScan() {
    startCountdownCleanCapture(CaptureTarget.QUICK_SCAN_SHEET)
  }

  private fun openMainAppFromOverlay() {
    appContainer.overlayHubCoordinator.setExpanded(false)
    val intent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
      }
    startActivity(intent)
  }

  private fun removeOverlayWindows() {
    bubbleView?.let { v ->
      if (v.isAttachedToWindow) runCatching { windowManager.removeViewImmediate(v) }
    }
    bubbleView = null
    bubbleParams = null
    bubbleLifecycleOwner?.onDestroy()
    bubbleLifecycleOwner = null

    hubView?.let { v ->
      if (v.isAttachedToWindow) runCatching { windowManager.removeViewImmediate(v) }
    }
    hubView = null
    hubParams = null
    hubLifecycleOwner?.onDestroy()
    hubLifecycleOwner = null
  }

  private fun readDisplayMetricsPx(): Triple<Int, Int, Float> {
    val density = resources.displayMetrics.density.coerceAtLeast(1f)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val bounds = windowManager.currentWindowMetrics.bounds
      Triple(bounds.width().coerceAtLeast(360), bounds.height().coerceAtLeast(360), density)
    } else {
      val dm = DisplayMetrics()
      @Suppress("DEPRECATION")
      windowManager.defaultDisplay.getMetrics(dm)
      Triple(dm.widthPixels.coerceAtLeast(360), dm.heightPixels.coerceAtLeast(360), density)
    }
  }

  private fun startForegroundCompat() {
    val notification = buildNotification()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        OVERLAY_NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(OVERLAY_NOTIFICATION_ID, notification)
    }
  }

  private fun buildNotification(): Notification {
    val toggleIntent =
      Intent(this, OverlayHubService::class.java).setAction(ACTION_TOGGLE_EXPAND)
    val togglePi =
      PendingIntent.getService(
        this,
        201,
        toggleIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val scanIntent =
      Intent(this, QuickCaptureActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val scanPi =
      PendingIntent.getActivity(
        this,
        202,
        scanIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val stopIntent = Intent(this, OverlayHubService::class.java).setAction(ACTION_STOP)
    val stopPi =
      PendingIntent.getService(
        this,
        203,
        stopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, OVERLAY_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_menu_compass)
      .setContentTitle("WR-AI Bubble Card (3 แท็บ)")
      .setContentText("แตะ Bubble เพื่อเปิดการ์ดมุมจอ หรือกดค้างเพื่อเมนูด่วนสแกนไร้บัง")
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setContentIntent(togglePi)
      .addAction(android.R.drawable.ic_menu_view, "เปิด/ย่อ Hub", togglePi)
      .addAction(android.R.drawable.ic_menu_camera, "สแกนไร้บัง", scanPi)
      .addAction(android.R.drawable.ic_menu_close_clear_cancel, "ปิด", stopPi)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .build()
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channel =
        NotificationChannel(
            OVERLAY_CHANNEL_ID,
            getString(R.string.overlay_hub_channel_name),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply { description = getString(R.string.overlay_hub_channel_desc) }
      nm.createNotificationChannel(channel)
    }
  }

  companion object {
    const val ACTION_START = "com.example.overlay.ACTION_START"
    const val ACTION_STOP = "com.example.overlay.ACTION_STOP"
    const val ACTION_TOGGLE_EXPAND = "com.example.overlay.ACTION_TOGGLE_EXPAND"
    const val ACTION_EXPAND_TAB = "com.example.overlay.ACTION_EXPAND_TAB"
    const val EXTRA_START_EXPANDED = "extra_start_expanded"
    const val EXTRA_TAB = "extra_tab"

    fun start(
      context: Context,
      expanded: Boolean = false,
      tab: OverlayHubTab? = null,
    ) {
      val intent =
        Intent(context, OverlayHubService::class.java).apply {
          action = if (tab != null) ACTION_EXPAND_TAB else ACTION_START
          putExtra(EXTRA_START_EXPANDED, expanded)
          if (tab != null) putExtra(EXTRA_TAB, tab.name)
        }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      context.startService(Intent(context, OverlayHubService::class.java).setAction(ACTION_STOP))
    }
  }
}

private class HubRootFrameLayout(
  context: Context,
  private val onBackPressed: () -> Unit,
) : FrameLayout(context) {
  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
      onBackPressed()
      return true
    }
    return super.dispatchKeyEvent(event)
  }
}

private class DraggableBubbleFrameLayout(
  context: Context,
  private val shouldInterceptTapWhenCollapsed: () -> Boolean,
  private val onDragDelta: (Float, Float) -> Unit,
  private val onDragFinished: () -> Unit,
  private val onSingleTap: () -> Unit,
  private val onLongPress: () -> Unit,
) : FrameLayout(context) {
  private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
  private val longPressTimeoutMs = ViewConfiguration.getLongPressTimeout().toLong()
  private val handler = Handler(Looper.getMainLooper())

  private var downRawX = 0f
  private var downRawY = 0f
  private var lastRawX = 0f
  private var lastRawY = 0f
  private var dragging = false
  private var longPressTriggered = false

  private val longPressRunnable = Runnable {
    if (!dragging) {
      longPressTriggered = true
      onLongPress()
    }
  }

  override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
    when (ev.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        downRawX = ev.rawX
        downRawY = ev.rawY
        lastRawX = ev.rawX
        lastRawY = ev.rawY
        dragging = false
        longPressTriggered = false
        handler.removeCallbacks(longPressRunnable)
        handler.postDelayed(longPressRunnable, longPressTimeoutMs)
        return shouldInterceptTapWhenCollapsed()
      }
      MotionEvent.ACTION_MOVE -> {
        if (hypot((ev.rawX - downRawX).toDouble(), (ev.rawY - downRawY).toDouble()) > touchSlop) {
          dragging = true
          handler.removeCallbacks(longPressRunnable)
          return true
        }
      }
      MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
        handler.removeCallbacks(longPressRunnable)
      }
    }
    return super.onInterceptTouchEvent(ev)
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> return true
      MotionEvent.ACTION_MOVE -> {
        val dx = event.rawX - lastRawX
        val dy = event.rawY - lastRawY
        if (!dragging && hypot((event.rawX - downRawX).toDouble(), (event.rawY - downRawY).toDouble()) > touchSlop) {
          dragging = true
          handler.removeCallbacks(longPressRunnable)
        }
        if (dragging) {
          onDragDelta(dx, dy)
        }
        lastRawX = event.rawX
        lastRawY = event.rawY
        return true
      }
      MotionEvent.ACTION_UP -> {
        handler.removeCallbacks(longPressRunnable)
        if (dragging) {
          onDragFinished()
        } else if (!longPressTriggered) {
          onSingleTap()
        }
        return true
      }
      MotionEvent.ACTION_CANCEL -> {
        handler.removeCallbacks(longPressRunnable)
        if (dragging) onDragFinished()
        return true
      }
    }
    return super.onTouchEvent(event)
  }
}
