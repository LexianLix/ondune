package app.ondune.music.ui.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import app.ondune.music.core.model.RecentPlay
import app.ondune.music.ui.graphics.LiquidGlassCircleButton
import app.ondune.music.ui.theme.artistLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ListeningStatsSummary(
    val totalMinutes: Int,
    val uniqueTrackCount: Int,
    val topTracks: List<RecentPlay>,
    val favoriteArtist: String,
    val periodLabel: String,
)

fun computeListeningStats(recents: List<RecentPlay>): ListeningStatsSummary {
    val totalMs = recents.sumOf { rp ->
        val pos = rp.positionMs.coerceAtLeast(0L)
        val dur = rp.song.durationMs.coerceAtLeast(0L)
        when {
            pos > 15_000L -> pos
            dur > 0L -> dur
            else -> 180_000L
        }
    }
    val totalMin = (totalMs / 60_000L).toInt().coerceAtLeast(if (recents.isNotEmpty()) 1 else 0)
    val topArtist = recents
        .flatMap { it.song.artists }
        .groupingBy { it.name }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key
        ?: "沉浸聆听中"
    val monthLabel = SimpleDateFormat("yyyy 年 M 月", Locale.CHINA).format(Date())
    return ListeningStatsSummary(
        totalMinutes = totalMin,
        uniqueTrackCount = recents.distinctBy { it.song.mid }.size,
        topTracks = recents.take(5),
        favoriteArtist = topArtist,
        periodLabel = monthLabel,
    )
}

/**
 * Restrained Gallery-Grade 1080P Vinyl Listening Report Poster Dialog ("听歌印记").
 */
@Composable
fun ListeningReportPosterDialog(
    recents: List<RecentPlay>,
    userName: String,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stats = remember(recents) { computeListeningStats(recents) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Live Gallery Poster Preview Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF151822), Color(0xFF1E2233), Color(0xFF101219)),
                        )
                    )
                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp))
                    .padding(22.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x33F36B24)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Album, contentDescription = null, tint = Color(0xFFF36B24), modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text(
                                    text = "ONDUNE · 听歌印记",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp,
                                    ),
                                    color = Color(0xFFF36B24),
                                )
                                Text(
                                    text = "${stats.periodLabel} · $userName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.60f),
                                )
                            }
                        }
                        LiquidGlassCircleButton(onClick = onDismiss, size = 32.dp) {
                            Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }

                    // Key KPIs Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "${stats.totalMinutes}",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                            )
                            Text("累计聆听（分钟）", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.58f))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stats.favoriteArtist,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFFB284),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text("最常陪伴 · 共 ${stats.uniqueTrackCount} 首", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.58f))
                        }
                    }

                    // Top 5 Tracks
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "近期循环 TOP ${stats.topTracks.size}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.52f),
                        )
                        stats.topTracks.forEachIndexed { idx, rp ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "0${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (idx == 0) Color(0xFFF36B24) else Color.White.copy(alpha = 0.45f),
                                    modifier = Modifier.width(24.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rp.song.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = rp.song.artistLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.56f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                val bmp = renderVinylReportBitmap(stats, userName)
                                saveReportToGallery(context, bmp)
                            }
                            onMessage(if (ok) "1080P 听歌月报已保存至相册 Pictures/Ondune" else "保存海报失败")
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("保存海报", color = Color.White)
                }
                Button(
                    onClick = {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                val bmp = renderVinylReportBitmap(stats, userName)
                                val out = File(context.cacheDir, "ondune_monthly_report.png")
                                FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                out
                            }
                            runCatching {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "分享音潋听歌印记"))
                            }.onFailure { onMessage("拉起分享失败") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF36B24)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("分享海报", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun renderVinylReportBitmap(stats: ListeningStatsSummary, userName: String): Bitmap {
    val w = 1080
    val h = 1620
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)

    // Deep obsidian-aurora gradient backdrop
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(0xFF12151E.toInt(), 0xFF1D2234.toInt(), 0xFF0E1017.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    // Stylized Collector Vinyl Disc Graphic (top-right bleed)
    val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26F36B24 }
    c.drawCircle(w * 0.84f, 240f, 300f, discPaint)
    val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0x33FFFFFF
    }
    for (r in 110..270 step 26) {
        c.drawCircle(w * 0.84f, 240f, r.toFloat(), groovePaint)
    }

    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF36B24.toInt()
        textSize = 34f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    c.drawText("ONDUNE · 听歌印记", 88f, 150f, accentPaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 72f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    c.drawText(stats.periodLabel, 88f, 245f, titlePaint)

    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xAAFFFFFF.toInt()
        textSize = 34f
    }
    c.drawText("聆听者 · $userName", 88f, 308f, subPaint)

    // KPI Glass Card
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x16FFFFFF }
    c.drawRoundRect(RectF(88f, 380f, w - 88f, 610f), 42f, 42f, cardPaint)

    val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 86f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    c.drawText("${stats.totalMinutes} min", 136f, 498f, numPaint)
    c.drawText("累计沉浸聆听 · ${stats.uniqueTrackCount} 首曲目 · 最常陪伴 ${stats.favoriteArtist}", 136f, 560f, subPaint)

    val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x88FFFFFF.toInt()
        textSize = 32f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    c.drawText("近期循环 TOP ${stats.topTracks.size}", 88f, 710f, secPaint)

    val songTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 44f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val songSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99FFFFFF.toInt()
        textSize = 32f
    }
    var y = 810f
    stats.topTracks.forEachIndexed { idx, rp ->
        val idxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (idx == 0) 0xFFF36B24.toInt() else 0x77FFFFFF
            textSize = 46f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        c.drawText("0${idx + 1}", 88f, y, idxPaint)
        c.drawText(rp.song.title.take(22), 180f, y, songTitlePaint)
        c.drawText(rp.song.artistLine.take(28), 180f, y + 46f, songSubPaint)
        y += 140f
    }

    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x66FFFFFF
        textSize = 28f
    }
    c.drawText("Generated by Ondune 音潋 · 32-bit Pure Audio Engine", 88f, h - 84f, footerPaint)
    return bmp
}

private fun saveReportToGallery(context: Context, bitmap: Bitmap): Boolean = runCatching {
    val name = "Ondune_Report_${System.currentTimeMillis()}.png"
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Ondune")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    resolver.openOutputStream(uri)?.use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) } ?: return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }
    true
}.getOrDefault(false)
