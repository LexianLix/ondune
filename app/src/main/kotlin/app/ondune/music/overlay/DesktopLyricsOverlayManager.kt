package app.ondune.music.overlay

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.ondune.music.R
import app.ondune.music.core.data.AppScope
import app.ondune.music.core.model.LyricData
import app.ondune.music.core.player.PlayerController
import app.ondune.music.ui.theme.DesktopLyricsStyle
import app.ondune.music.ui.theme.UiPreferencesState
import app.ondune.music.ui.theme.UiPreferencesStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Custom soft-halo TextView so minimal desktop lyrics remain crisp and legible over
 * both bright white apps and dark home-screen wallpapers without harsh cartoon outlines.
 */
private class HaloLyricTextView(context: Context) : TextView(context) {
    private var fillColor: Int = Color.WHITE
    private var strokeColor: Int = 0x77050812
    private var strokePx: Float = 2.6f
    private var drawingHalo = false

    fun setHaloColors(fill: Int, stroke: Int, strokeWidthPx: Float) {
        fillColor = fill
        strokeColor = stroke
        strokePx = strokeWidthPx
        setTextColor(fill)
        invalidate()
    }

    override fun invalidate() {
        if (drawingHalo) return
        super.invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        drawingHalo = true
        try {
            if (strokePx > 0.25f) {
                val p = paint
                p.style = Paint.Style.STROKE
                p.strokeJoin = Paint.Join.ROUND
                p.strokeCap = Paint.Cap.ROUND
                p.strokeWidth = strokePx
                setTextColor(strokeColor)
                super.onDraw(canvas)
            }
            paint.style = Paint.Style.FILL
            setTextColor(fillColor)
            super.onDraw(canvas)
        } finally {
            drawingHalo = false
        }
    }
}

/**
 * Native TYPE_APPLICATION_OVERLAY floating desktop lyrics manager.
 *
 * - Safe Android 12–15 WindowContext + ContextThemeWrapper mounting.
 * - Driven directly by [PlayerController.positionMs] so lyrics keep scrolling in background.
 * - Dual visual themes: Liquid Glass frosted pill & Minimal halo floating text.
 * - Vertical drag persistence + FLAG_NOT_TOUCHABLE touch-through lock with 1-tap notification unlock.
 */
@Singleton
class DesktopLyricsOverlayManager @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val player: PlayerController,
    private val uiPrefs: UiPreferencesStore,
    @AppScope private val appScope: CoroutineScope,
) {
    companion object {
        private const val ACTION_UNLOCK_LYRICS = "app.ondune.music.action.UNLOCK_DESKTOP_LYRICS"
        private const val ACTION_HIDE_LYRICS = "app.ondune.music.action.HIDE_DESKTOP_LYRICS"
        private const val CHANNEL_ID = "ondune_desktop_lyrics_lock"
        private const val NOTIFICATION_ID = 4401
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val appForeground = MutableStateFlow(true)
    private val previewUntilMs = MutableStateFlow(0L)
    private val currentLyrics = MutableStateFlow<Pair<String?, LyricData?>>(null to null)
    private val currentOffsetMs = MutableStateFlow(0L)

    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var primaryText: HaloLyricTextView? = null
    private var secondaryText: HaloLyricTextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var lastRenderedPrimary = ""
    private var lastRenderedSecondary = ""
    private var previewClearJob: Job? = null
    private var receiverRegistered = false

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_UNLOCK_LYRICS -> uiPrefs.setDesktopLyricsLocked(false)
                ACTION_HIDE_LYRICS -> {
                    uiPrefs.setDesktopLyricsLocked(false)
                    uiPrefs.setDesktopLyricsEnabled(false)
                }
            }
        }
    }

    init {
        registerUnlockReceiver()
        appScope.launch {
            combine(
                uiPrefs.state,
                player.state,
                appForeground,
                previewUntilMs,
            ) { prefs, playback, inForeground, previewEnd ->
                val isPreview = previewEnd > System.currentTimeMillis()
                val shouldShow = prefs.desktopLyricsEnabled &&
                    canDrawOverlays() &&
                    (isPreview || ((playback.song != null && playback.isPlaying) && (prefs.desktopLyricsShowInApp || !inForeground)))
                Triple(prefs, shouldShow, isPreview)
            }.collectLatest { (prefs, shouldShow, isPreview) ->
                mainHandler.post {
                    if (shouldShow) {
                        ensureAttached(prefs)
                        applyStyleAndLayout(prefs)
                        updateLockNotification(prefs.desktopLyricsLocked)
                        updateDisplayedLine(prefs, isPreview)
                    } else {
                        detach()
                        updateLockNotification(prefs.desktopLyricsEnabled && prefs.desktopLyricsLocked && canDrawOverlays())
                    }
                }
            }
        }

        // Direct native lyric timeline ticker while attached + background Bluetooth AVRCP lyric push
        appScope.launch {
            player.positionMs.collectLatest {
                val prefs = uiPrefs.state.value
                if (rootView != null) {
                    val isPreview = previewUntilMs.value > System.currentTimeMillis()
                    mainHandler.post { updateDisplayedLine(prefs, isPreview) }
                }
                syncBluetoothAvrcpLyric(prefs)
            }
        }
        appScope.launch {
            combine(
                uiPrefs.state.map { it.bluetoothLyricsEnabled }.distinctUntilChanged(),
                player.state.map { it.isPlaying to it.song?.mid }.distinctUntilChanged(),
            ) { enabled, (playing, _) ->
                enabled && playing
            }.distinctUntilChanged().collect { active ->
                if (!active) {
                    player.updateAvrcpLyricLine(null)
                } else {
                    syncBluetoothAvrcpLyric(uiPrefs.state.value)
                }
            }
        }
    }

    private fun syncBluetoothAvrcpLyric(prefs: UiPreferencesState) {
        if (!prefs.bluetoothLyricsEnabled || !player.state.value.isPlaying) {
            player.updateAvrcpLyricLine(null)
            return
        }
        val song = player.state.value.song ?: run {
            player.updateAvrcpLyricLine(null)
            return
        }
        val (lyricMid, lyricData) = currentLyrics.value
        if (lyricMid != song.mid || lyricData == null || lyricData.lines.isEmpty()) {
            player.updateAvrcpLyricLine(null)
            return
        }
        val posMs = (player.positionMs.value + currentOffsetMs.value + 90L).coerceAtLeast(0L)
        val idx = findActiveLineIndex(lyricData.lines, posMs)
        val activeLine = lyricData.lines.getOrNull(idx)?.text?.trim()?.takeIf { it.isNotEmpty() }
        player.updateAvrcpLyricLine(activeLine)
    }

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(appContext)

    fun setAppForeground(foreground: Boolean) {
        appForeground.value = foreground
    }

    fun updateLyrics(songMid: String?, data: LyricData?, offsetMs: Long = 0L) {
        currentLyrics.value = songMid to data
        currentOffsetMs.value = offsetMs
        if (rootView != null) {
            val prefs = uiPrefs.state.value
            val isPreview = previewUntilMs.value > System.currentTimeMillis()
            mainHandler.post { updateDisplayedLine(prefs, isPreview) }
        }
    }

    fun triggerPreview(durationMs: Long = 4500L) {
        if (!canDrawOverlays()) return
        previewUntilMs.value = System.currentTimeMillis() + durationMs
        previewClearJob?.cancel()
        previewClearJob = appScope.launch {
            delay(durationMs + 50L)
            previewUntilMs.value = 0L
        }
    }

    private fun registerUnlockReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_UNLOCK_LYRICS)
            addAction(ACTION_HIDE_LYRICS)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                unlockReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureAttached(prefs: UiPreferencesState) {
        if (rootView != null) return
        val overlayCtx = createOverlayContext()
        val wm = overlayCtx.getSystemService(WindowManager::class.java) ?: return

        val screenH = overlayCtx.resources.displayMetrics.heightPixels.coerceAtLeast(1200)
        val density = overlayCtx.resources.displayMetrics.density

        val container = LinearLayout(overlayCtx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val hPad = (18f * density).roundToInt()
            val vPad = (9f * density).roundToInt()
            setPadding(hPad, vPad, hPad, vPad)
        }

        val line1 = HaloLyricTextView(overlayCtx).apply {
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
        }
        val line2 = HaloLyricTextView(overlayCtx).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = false
            setPadding(0, (3f * density).roundToInt(), 0, 0)
        }

        container.addView(
            line1,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        container.addView(
            line2,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        val flags = baseFlags(prefs.desktopLyricsLocked)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (screenH * prefs.desktopLyricsPosY).roundToInt()
        }

        // Smooth vertical drag handler (when unlocked)
        var dragStartRawY = 0f
        var dragStartParamY = 0
        var moved = false
        container.setOnTouchListener { _, event ->
            if (uiPrefs.state.value.desktopLyricsLocked) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartRawY = event.rawY
                    dragStartParamY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - dragStartRawY
                    if (abs(dy) > 4f) moved = true
                    val maxY = (screenH * 0.86f).roundToInt()
                    val minY = (screenH * 0.06f).roundToInt()
                    params.y = (dragStartParamY + dy.roundToInt()).coerceIn(minY, maxY)
                    runCatching { wm.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moved) {
                        val frac = (params.y.toFloat() / screenH.toFloat()).coerceIn(0.06f, 0.86f)
                        uiPrefs.setDesktopLyricsPosY(frac)
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(container, params)
            windowManager = wm
            rootView = container
            primaryText = line1
            secondaryText = line2
            layoutParams = params
            lastRenderedPrimary = ""
            lastRenderedSecondary = ""
        }
    }

    private fun applyStyleAndLayout(prefs: UiPreferencesState) {
        val container = rootView ?: return
        val wm = windowManager ?: return
        val params = layoutParams ?: return
        val line1 = primaryText ?: return
        val line2 = secondaryText ?: return
        val density = container.resources.displayMetrics.density
        val maxWidth = (container.resources.displayMetrics.widthPixels * 0.88f).roundToInt()

        line1.maxWidth = maxWidth
        line2.maxWidth = maxWidth
        line1.setTextSize(TypedValue.COMPLEX_UNIT_SP, prefs.desktopLyricsFontSp)
        line2.setTextSize(TypedValue.COMPLEX_UNIT_SP, (prefs.desktopLyricsFontSp - 3.2f).coerceAtLeast(11.5f))

        when (prefs.desktopLyricsStyle) {
            DesktopLyricsStyle.LIQUID_GLASS -> {
                val pill = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 24f * density
                    setColor(0xA610131C.toInt()) // Crystal smoky translucent dark glass
                    setStroke((1.0f * density).roundToInt().coerceAtLeast(1), 0x4DFFFFFF)
                }
                container.background = pill
                container.elevation = 10f * density
                line1.setHaloColors(Color.WHITE, 0x33000000, 0f)
                line2.setHaloColors(0xCCEEF2FF.toInt(), 0x22000000, 0f)
            }
            DesktopLyricsStyle.MINIMAL -> {
                container.background = null
                container.elevation = 0f
                line1.setHaloColors(Color.WHITE, 0x99060912.toInt(), 3.2f * density)
                line2.setHaloColors(0xE6E8ECF5.toInt(), 0x80060912.toInt(), 2.4f * density)
            }
        }

        val desiredFlags = baseFlags(prefs.desktopLyricsLocked)
        if (params.flags != desiredFlags) {
            params.flags = desiredFlags
            runCatching { wm.updateViewLayout(container, params) }
        }
    }

    private fun updateDisplayedLine(prefs: UiPreferencesState, isPreview: Boolean) {
        val line1 = primaryText ?: return
        val line2 = secondaryText ?: return

        val song = player.state.value.song
        val (lyricMid, lyricData) = currentLyrics.value
        val posMs = (player.positionMs.value + currentOffsetMs.value + 90L).coerceAtLeast(0L)

        var mainText = ""
        var subText = ""

        if (song != null && lyricMid == song.mid && lyricData != null && lyricData.lines.isNotEmpty()) {
            val lines = lyricData.lines
            val idx = findActiveLineIndex(lines, posMs)
            val active = lines.getOrNull(idx)
            if (active != null) {
                mainText = active.text.trim()
                if (prefs.desktopLyricsDualLine) {
                    subText = active.translation?.takeIf { it.isNotBlank() }?.trim()
                        ?: lines.getOrNull(idx + 1)?.text?.trim().orEmpty()
                }
            } else {
                mainText = song.title
                subText = song.artists.joinToString(" / ") { it.name }
            }
        } else if (song != null) {
            mainText = song.title
            subText = song.artists.joinToString(" / ") { it.name }
        } else if (isPreview) {
            mainText = "音潋 · 原生液态玻璃桌面歌词"
            subText = if (prefs.desktopLyricsLocked) "已开启穿透锁定 · 可从通知栏一键解锁" else "上下拖动可自由调节显示高度"
        }

        if (mainText.isBlank()) mainText = "♪ 音潋 · Ondune"

        if (mainText != lastRenderedPrimary) {
            line1.text = mainText
            lastRenderedPrimary = mainText
        }
        if (subText != lastRenderedSecondary) {
            line2.text = subText
            line2.visibility = if (prefs.desktopLyricsDualLine && subText.isNotBlank()) View.VISIBLE else View.GONE
            lastRenderedSecondary = subText
        } else {
            line2.visibility = if (prefs.desktopLyricsDualLine && subText.isNotBlank()) View.VISIBLE else View.GONE
        }
    }

    private fun findActiveLineIndex(lines: List<app.ondune.music.core.model.LyricLine>, posMs: Long): Int {
        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].startMs <= posMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    private fun detach() {
        val view = rootView ?: return
        runCatching { windowManager?.removeViewImmediate(view) }
        rootView = null
        primaryText = null
        secondaryText = null
        layoutParams = null
        windowManager = null
    }

    private fun baseFlags(locked: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (locked) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return flags
    }

    private fun createOverlayContext(): Context {
        val dm = appContext.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && display != null) {
            runCatching {
                appContext.createDisplayContext(display)
                    .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            }.getOrElse { appContext }
        } else {
            appContext
        }
        return ContextThemeWrapper(base, R.style.Theme_Ondune)
    }

    private fun updateLockNotification(showUnlockNotification: Boolean) {
        val nm = appContext.getSystemService(NotificationManager::class.java) ?: return
        if (!showUnlockNotification) {
            runCatching { nm.cancel(NOTIFICATION_ID) }
            return
        }
        runCatching {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "桌面悬浮歌词解锁",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "桌面歌词处于触摸穿透锁定状态时提供一键解锁入口"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)

            val unlockIntent = Intent(ACTION_UNLOCK_LYRICS).setPackage(appContext.packageName)
            val unlockPi = PendingIntent.getBroadcast(
                appContext,
                1,
                unlockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val hideIntent = Intent(ACTION_HIDE_LYRICS).setPackage(appContext.packageName)
            val hidePi = PendingIntent.getBroadcast(
                appContext,
                2,
                hideIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notif = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher_aurora)
                .setContentTitle("桌面悬浮歌词已锁定")
                .setContentText("点击此处可一键解除触摸穿透锁定")
                .setOngoing(true)
                .setSilent(true)
                .setContentIntent(unlockPi)
                .addAction(0, "解锁歌词", unlockPi)
                .addAction(0, "关闭悬浮", hidePi)
                .build()
            nm.notify(NOTIFICATION_ID, notif)
        }
    }
}
