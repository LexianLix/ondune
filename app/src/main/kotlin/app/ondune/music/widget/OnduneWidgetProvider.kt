package app.ondune.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.widget.RemoteViews
import app.ondune.music.R
import app.ondune.music.core.data.AppScope
import app.ondune.music.core.model.ContentKind
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.core.player.PlayerController
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@AndroidEntryPoint
class OnduneWidgetProvider : AppWidgetProvider() {
    companion object {
        const val ACTION_PREV = "app.ondune.music.widget.PREV"
        const val ACTION_PLAY_PAUSE = "app.ondune.music.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "app.ondune.music.widget.NEXT"
    }

    @Inject lateinit var player: PlayerController
    @Inject @AppScope lateinit var appScope: CoroutineScope
    @Inject lateinit var updater: OnduneWidgetUpdater

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updater.pushUpdate(player.state.value, player.positionMs.value)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PREV -> appScope.launch { runCatching { player.skipPrevious() } }
            ACTION_PLAY_PAUSE -> appScope.launch {
                runCatching {
                    if (player.state.value.isPlaying) player.pause() else player.play()
                }
            }
            ACTION_NEXT -> appScope.launch { runCatching { player.skipNext() } }
        }
    }
}

@Singleton
class OnduneWidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val player: PlayerController,
    @AppScope private val appScope: CoroutineScope,
) {
    private var lastCoverUrl: String? = null
    private var cachedRoundedCover: Bitmap? = null
    private var cachedBackdropAura: Bitmap? = null
    private var lastProgressPushAtMs: Long = 0L

    init {
        appScope.launch {
            player.state
                .map { Triple(it.song?.mid, it.isPlaying, it.song?.coverUrl) }
                .distinctUntilChanged()
                .collect { pushUpdate(player.state.value, player.positionMs.value) }
        }
        appScope.launch {
            player.positionMs.collect { pos ->
                val state = player.state.value
                if (!state.isPlaying || state.song == null) return@collect
                val now = System.currentTimeMillis()
                if (now - lastProgressPushAtMs >= 5000L) {
                    lastProgressPushAtMs = now
                    pushUpdate(state, pos)
                }
            }
        }
    }

    fun pushUpdate(state: PlaybackState, positionMs: Long = state.positionMs) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, OnduneWidgetProvider::class.java))
        if (ids.isEmpty()) return

        appScope.launch(Dispatchers.IO) {
            val song = state.song
            val coverUrl = song?.coverUrl
            if (coverUrl != lastCoverUrl) {
                lastCoverUrl = coverUrl
                val bitmaps = coverUrl?.takeIf { it.isNotBlank() }?.let { loadCoverAndAura(it) }
                cachedRoundedCover = bitmaps?.first
                cachedBackdropAura = bitmaps?.second
            }

            val views = RemoteViews(context.packageName, R.layout.widget_ondune_4x2)
            val badgeText = when {
                song == null -> "Ondune · 音潋"
                song.contentKind == ContentKind.AUDIOBOOK -> "喜马拉雅有声书 · ${state.speed}x"
                song.contentKind == ContentKind.PODCAST -> "播客 · ${state.speed}x"
                state.isPlaying -> "正在播放 · ${song.source.label}"
                else -> "已暂停 · ${song.source.label}"
            }
            views.setTextViewText(R.id.widget_badge, badgeText)
            views.setTextViewText(R.id.widget_title, song?.title ?: "Ondune · 音潋")
            views.setTextViewText(
                R.id.widget_artist,
                song?.artists?.joinToString(" / ") { it.name }?.ifBlank { "轻点打开开始播放" } ?: "轻点打开开始播放",
            )
            val dur = state.durationMs.coerceAtLeast(1L)
            val prog = if (song != null) ((positionMs.toDouble() / dur.toDouble()) * 1000.0).toInt().coerceIn(0, 1000) else 0
            views.setProgressBar(R.id.widget_progress, 1000, prog, false)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )

            val rounded = cachedRoundedCover
            if (rounded != null && !rounded.isRecycled) {
                views.setImageViewBitmap(R.id.widget_cover, rounded)
            } else {
                views.setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher_aurora)
            }

            val aura = cachedBackdropAura
            if (aura != null && !aura.isRecycled) {
                views.setImageViewBitmap(R.id.widget_backdrop, aura)
            } else {
                views.setImageViewBitmap(R.id.widget_backdrop, null)
            }

            // Launch app on cover/container tap
            val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            if (launchIntent != null) {
                val pi = PendingIntent.getActivity(context, 10, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(R.id.widget_root, pi)
            }

            views.setOnClickPendingIntent(R.id.widget_prev, actionPendingIntent(OnduneWidgetProvider.ACTION_PREV, 11))
            views.setOnClickPendingIntent(R.id.widget_play_pause, actionPendingIntent(OnduneWidgetProvider.ACTION_PLAY_PAUSE, 12))
            views.setOnClickPendingIntent(R.id.widget_next, actionPendingIntent(OnduneWidgetProvider.ACTION_NEXT, 13))

            runCatching { manager.updateAppWidget(ids, views) }
        }
    }

    private fun actionPendingIntent(action: String, code: Int): PendingIntent {
        val intent = Intent(context, OnduneWidgetProvider::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private suspend fun loadCoverAndAura(url: String): Pair<Bitmap, Bitmap>? = runCatching {
        val loader = SingletonImageLoader.get(context)
        val req = ImageRequest.Builder(context).data(url).size(240).allowHardware(false).build()
        val src = (loader.execute(req) as? SuccessResult)?.image?.toBitmap() ?: return null
        val size = minOf(src.width, src.height)

        // 1. Rounded Album Cover
        val rounded = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(rounded)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(0, 0, size, size)
        c.drawRoundRect(RectF(rect), size * 0.20f, size * 0.20f, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        c.drawBitmap(src, null, rect, p)

        // 2. Ultra-soft Liquid Aurora Backdrop (downsample to 16x10 then bilinear upscale for smooth Gaussian-like wash!)
        val tiny = Bitmap.createScaledBitmap(src, 14, 10, true)
        val soft = Bitmap.createScaledBitmap(tiny, 320, 180, true)
        tiny.recycle()
        val aura = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
        val ac = Canvas(aura)
        val ap = Paint(Paint.ANTI_ALIAS_FLAG)
        val aRect = RectF(0f, 0f, 320f, 180f)
        ac.drawRoundRect(aRect, 42f, 42f, ap)
        ap.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        ac.drawBitmap(soft, 0f, 0f, ap)
        soft.recycle()

        rounded to aura
    }.getOrNull()
}
