package app.ondune.music.ui.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ondune.music.core.model.LyricLine
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 1080P (1080x1920) High-Craft Lyric Poster Studio Bottom Sheet.
 * Select 1..4 lyric lines -> renders a gallery-grade poster with album artwork, dynamic fluid color
 * palette, crisp typography, and Ondune watermark -> Save to Gallery or System Share!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricPosterSheet(
    song: Song,
    lines: List<LyricLine>,
    initialActiveIndex: Int,
    atmosphere: ArtworkAtmosphere,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = OnduneColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val selectedIndices = remember(song.mid) {
        mutableStateListOf<Int>().apply {
            if (lines.isNotEmpty()) {
                val base = initialActiveIndex.coerceIn(0, lines.lastIndex)
                add(base)
                if (base + 1 <= lines.lastIndex) add(base + 1)
            }
        }
    }
    var busy by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = "1080P 歌词海报工坊",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
            )
            Text(
                text = "选择 1~4 句喜欢的歌词（已选 ${selectedIndices.size} 句），一键导出高清海报",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 340.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(lines) { idx, line ->
                    val chosen = idx in selectedIndices
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (chosen) palette.accentSoft else palette.surfaceElevated.copy(alpha = 0.55f))
                            .border(
                                width = if (chosen) 1.dp else 0.5.dp,
                                color = if (chosen) palette.accent else palette.glassBorder,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .applePressable(pressedScale = 0.98f) {
                                if (chosen) {
                                    if (selectedIndices.size > 1) selectedIndices.remove(idx)
                                } else if (selectedIndices.size < 4) {
                                    selectedIndices.add(idx)
                                    selectedIndices.sort()
                                } else {
                                    onMessage("最多选择 4 句歌词")
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!line.translation.isNullOrBlank()) {
                                Text(
                                    text = line.translation.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (chosen) palette.accent else Color.Transparent)
                                .border(1.2.dp, if (chosen) palette.accent else palette.textTertiary, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (chosen) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (busy || selectedIndices.isEmpty()) return@OutlinedButton
                        busy = true
                        scope.launch {
                            val picked = selectedIndices.mapNotNull { lines.getOrNull(it) }
                            val uri = renderAndSaveLyricPoster(context, song, picked, atmosphere)
                            busy = false
                            if (uri != null) {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "分享歌词海报"))
                                }
                                onDismiss()
                            } else {
                                onMessage("海报生成失败，请稍后重试")
                            }
                        }
                    },
                    enabled = !busy && selectedIndices.isNotEmpty(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("系统分享")
                }

                Button(
                    onClick = {
                        if (busy || selectedIndices.isEmpty()) return@Button
                        busy = true
                        scope.launch {
                            val picked = selectedIndices.mapNotNull { lines.getOrNull(it) }
                            val uri = renderAndSaveLyricPoster(context, song, picked, atmosphere)
                            busy = false
                            if (uri != null) {
                                onMessage("1080P 歌词海报已保存到系统相册")
                                onDismiss()
                            } else {
                                onMessage("保存相册失败，请稍后重试")
                            }
                        }
                    },
                    enabled = !busy && selectedIndices.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("存到相册", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private suspend fun renderAndSaveLyricPoster(
    context: Context,
    song: Song,
    pickedLines: List<LyricLine>,
    atmosphere: ArtworkAtmosphere,
): android.net.Uri? = withContext(Dispatchers.IO) {
    runCatching {
        val w = 1080
        val h = 1920
        val poster = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(poster)

        // 1. Rich fluid dark gradient backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    atmosphere.primary.copy(alpha = 0.92f).toArgb(),
                    0xFF1A1D26.toInt(),
                    atmosphere.secondary.copy(alpha = 0.85f).toArgb(),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
        c.drawColor(0x660D1017)

        // 2. Load album artwork and draw crisp rounded physical cover at top-center
        val loader = SingletonImageLoader.get(context)
        val coverBmp = song.coverUrl?.takeIf { it.isNotBlank() }?.let { url ->
            val req = ImageRequest.Builder(context).data(url).size(720).allowHardware(false).build()
            (runCatching { loader.execute(req) }.getOrNull() as? SuccessResult)?.image?.toBitmap()
        }

        val artSize = 680f
        val artLeft = (w - artSize) / 2f
        val artTop = 180f
        val artRect = RectF(artLeft, artTop, artLeft + artSize, artTop + artSize)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55000000
            setShadowLayer(48f, 0f, 24f, 0x88000000.toInt())
        }
        c.drawRoundRect(artRect, 36f, 36f, shadowPaint)

        if (coverBmp != null && !coverBmp.isRecycled) {
            val save = c.save()
            val clipPath = android.graphics.Path().apply { addRoundRect(artRect, 36f, 36f, android.graphics.Path.Direction.CW) }
            c.clipPath(clipPath)
            c.drawBitmap(coverBmp, null, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            c.restoreToCount(save)
        } else {
            c.drawRoundRect(artRect, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF282D38.toInt() })
        }

        // 3. Draw selected lyric lines with editorial typography
        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 54f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB8FFFFFF.toInt()
            textSize = 34f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }

        var cursorY = artTop + artSize + 110f
        val textWidth = (w - 180)
        pickedLines.forEach { line ->
            val layout = StaticLayout.Builder.obtain(line.text, 0, line.text.length, lyricPaint, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(12f, 1.0f)
                .build()
            c.save()
            c.translate(90f, cursorY)
            layout.draw(c)
            c.restore()
            cursorY += layout.height + 16f

            if (!line.translation.isNullOrBlank()) {
                val tr = line.translation.orEmpty()
                val trLayout = StaticLayout.Builder.obtain(tr, 0, tr.length, subPaint, textWidth).build()
                c.save()
                c.translate(90f, cursorY)
                trLayout.draw(c)
                c.restore()
                cursorY += trLayout.height + 28f
            } else {
                cursorY += 18f
            }
        }

        // 4. Footer track metadata + Ondune signature
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x38FFFFFF
            strokeWidth = 2f
        }
        c.drawLine(90f, h - 220f, w - 90f, h - 220f, dividerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 40f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB8FFFFFF.toInt()
            textSize = 30f
        }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99FFFFFF.toInt()
            textSize = 26f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        c.drawText(song.title.take(26), 90f, h - 148f, titlePaint)
        c.drawText(song.artistLine.take(36), 90f, h - 102f, artistPaint)
        c.drawText("Ondune · 音潋", w - 90f, h - 118f, brandPaint)

        // 5. Persist via MediaStore.Images (zero storage permission needed on Android 10+!)
        val fileName = "Ondune_Lyric_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Ondune")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        resolver.openOutputStream(uri)?.use { out ->
            poster.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        poster.recycle()
        uri
    }.getOrNull()
}
