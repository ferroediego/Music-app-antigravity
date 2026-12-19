package com.personal.musicapp.ui.stats

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import android.util.Size
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.personal.musicapp.data.model.StatsAggregator
import com.personal.musicapp.data.model.StatsSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Immutable
data class StatsCardPalette(
    val name: String,
    val background: Color,
    val onBackground: Color,
    val chipBorder: Color,
    val badgeBg: Color,
    val badgeFg: Color
)

enum class StatsCardStyle(val label: String) {
    MINIMALISTA("Minimalista"),
    DETALHADO("Destaque #1")
}

object StatsCardPalettes {
    fun buildPalettes(dynamicAccent: Color): List<StatsCardPalette> = listOf(
        StatsCardPalette(
            name = "Rosa Terracota",
            background = Color(0xFFD99A9E),
            onBackground = Color(0xFF3E1C1F),
            chipBorder = Color(0xFF7B4449),
            badgeBg = Color(0xFF53282C),
            badgeFg = Color(0xFFFDECEF)
        ),
        StatsCardPalette(
            name = "Índigo Noturno",
            background = Color(0xFF1A1E36),
            onBackground = Color(0xFFF2F4FF),
            chipBorder = Color(0xFF5A659E),
            badgeBg = Color(0xFF7C5CFF),
            badgeFg = Color(0xFFFFFFFF)
        ),
        StatsCardPalette(
            name = "Esmeralda",
            background = Color(0xFF10312B),
            onBackground = Color(0xFFE6FFF9),
            chipBorder = Color(0xFF2B7A69),
            badgeBg = Color(0xFF00C2A8),
            badgeFg = Color(0xFF06211C)
        ),
        StatsCardPalette(
            name = "Âmbar Solar",
            background = Color(0xFFE6C27A),
            onBackground = Color(0xFF332308),
            chipBorder = Color(0xFF8C6623),
            badgeBg = Color(0xFF47300A),
            badgeFg = Color(0xFFFFF4DC)
        ),
        StatsCardPalette(
            name = "AMOLED Grafite",
            background = Color(0xFF0D0E12),
            onBackground = Color(0xFFF5F6FA),
            chipBorder = Color(0xFF3B404E),
            badgeBg = dynamicAccent,
            badgeFg = Color(0xFF0E1015)
        ),
        StatsCardPalette(
            name = "Cor do App",
            background = dynamicAccent,
            onBackground = Color(0xFF0F1117),
            chipBorder = Color(0xFF2B2F3B),
            badgeBg = Color(0xFF161922),
            badgeFg = Color(0xFFFFFFFF)
        )
    )
}

object StatsCardRenderer {

    /**
     * Renders the shareable card directly onto a native Bitmap, compresses to PNG,
     * saves to Pictures/PulseMusic via MediaStore (with IS_PENDING), and recycles Bitmap in finally.
     */
    suspend fun saveCardToGallery(
        context: Context,
        snapshot: StatsSnapshot,
        topCount: Int,
        palette: StatsCardPalette,
        style: StatsCardStyle
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var bitmap: Bitmap? = null
        try {
            bitmap = renderCardBitmap(context, snapshot, topCount, palette, style)
            val fileName = "PulseMusic_Top${topCount}_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/PulseMusic"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Não foi possível criar arquivo na galeria."))

            val outStream = resolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Não foi possível abrir fluxo de escrita."))

            outStream.use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    "Falha ao comprimir PNG."
                }
                out.flush()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publishValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, publishValues, null, null)
            }

            Result.success(uri)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            bitmap?.recycle()
        }
    }

    /**
     * Renders the card to cacheDir/shared_cards, compresses to PNG, recycles Bitmap in finally,
     * and returns a ready-to-launch Share Intent with FLAG_GRANT_READ_URI_PERMISSION.
     */
    suspend fun buildShareIntent(
        context: Context,
        snapshot: StatsSnapshot,
        topCount: Int,
        palette: StatsCardPalette,
        style: StatsCardStyle
    ): Result<Intent> = withContext(Dispatchers.IO) {
        var bitmap: Bitmap? = null
        try {
            bitmap = renderCardBitmap(context, snapshot, topCount, palette, style)
            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            // Keep cache tidy by pruning old temporary cards
            dir.listFiles()?.forEach { old -> runCatching { old.delete() } }

            val outFile = File(dir, "pulse_music_top_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)) {
                    "Falha ao gerar PNG para compartilhamento."
                }
                fos.flush()
            }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Pulse Music · Mais tocadas (${snapshot.range.cardTitleLabel})"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Result.success(Intent.createChooser(shareIntent, "Compartilhar Top Músicas"))
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            bitmap?.recycle()
        }
    }

    private fun renderCardBitmap(
        context: Context,
        snapshot: StatsSnapshot,
        topCount: Int,
        palette: StatsCardPalette,
        style: StatsCardStyle
    ): Bitmap {
        val items = snapshot.rankedTracks.take(topCount)
        val width = 1080
        val pad = 64f
        val rowHeight = 84f
        val headerHeight = if (style == StatsCardStyle.DETALHADO && items.isNotEmpty()) 500f else 330f
        val footerHeight = 110f
        val height = (headerHeight + (items.size.coerceAtLeast(1) * rowHeight) + footerHeight)
            .toInt()
            .coerceIn(760, 2600)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Rounded card background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.background.toArgb() }
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 48f, 48f, bgPaint)

        val fgInt = palette.onBackground.toArgb()
        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.badgeBg.toArgb() }
        val badgeFgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.badgeFg.toArgb()
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgInt
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgInt
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            alpha = 230
        }
        val pillStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.chipBorder.toArgb()
            this.style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val pillTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgInt
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        // App icon badge + header title
        val iconRect = RectF(pad, pad, pad + 92f, pad + 92f)
        canvas.drawRoundRect(iconRect, 24f, 24f, badgeBgPaint)
        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.badgeFg.toArgb()
            textSize = 52f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("♪", iconRect.centerX(), iconRect.centerY() + 18f, notePaint)

        canvas.drawText("Pulse Music", pad + 118f, pad + 42f, titlePaint)
        val periodLine = "Mais tocadas • ${snapshot.range.cardTitleLabel}"
        val clippedPeriod = TextUtils.ellipsize(periodLine, subtitlePaint, width - pad * 2 - 120f, TextUtils.TruncateAt.END).toString()
        canvas.drawText(clippedPeriod, pad + 118f, pad + 88f, subtitlePaint)

        // Summary pills: total hours + up to 3 top artists with %
        val pills = buildList {
            add("⏱ ${StatsAggregator.formatCardDurationPill(snapshot.totalListenedMs)}")
            snapshot.rankedArtists.take(3).forEach { artist ->
                val shortArtist = if (artist.artistName.length > 16) {
                    artist.artistName.take(15) + "…"
                } else {
                    artist.artistName
                }
                add("${artist.percentage}% $shortArtist")
            }
        }

        var pillX = pad
        var pillY = pad + 132f
        val pillH = 54f
        pills.forEach { pill ->
            val tw = pillTextPaint.measureText(pill)
            val pw = tw + 44f
            if (pillX + pw > width - pad) {
                pillX = pad
                pillY += pillH + 14f
            }
            val rect = RectF(pillX, pillY, pillX + pw, pillY + pillH)
            canvas.drawRoundRect(rect, 27f, 27f, pillStrokePaint)
            canvas.drawText(pill, pillX + 22f, pillY + 37f, pillTextPaint)
            pillX += pw + 14f
        }

        var cursorY = pillY + pillH + 34f

        // Detailed style: Hero #1 track highlight
        if (style == StatsCardStyle.DETALHADO && items.isNotEmpty()) {
            val top1 = items.first()
            val heroRect = RectF(pad, cursorY, width - pad, cursorY + 148f)
            val heroBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.badgeBg.toArgb()
                alpha = 40
            }
            canvas.drawRoundRect(heroRect, 24f, 24f, heroBgPaint)

            val heroArtRect = RectF(pad + 18f, cursorY + 18f, pad + 130f, cursorY + 130f)
            drawArtworkThumb(context, canvas, top1.albumArtUri, top1.trackUri, heroArtRect, badgeBgPaint)

            val heroLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgInt
                textSize = 24f
                alpha = 200
            }
            val heroTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgInt
                textSize = 36f
                typeface = Typeface.DEFAULT_BOLD
            }
            canvas.drawText("#1 MAIS TOCADA (${top1.playCount}x)", pad + 152f, cursorY + 54f, heroLabelPaint)
            val ellipHero = TextUtils.ellipsize(top1.title, heroTitlePaint, width - pad * 2 - 172f, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipHero, pad + 152f, cursorY + 98f, heroTitlePaint)
            val ellipHeroSub = TextUtils.ellipsize(top1.artist, heroLabelPaint, width - pad * 2 - 172f, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipHeroSub, pad + 152f, cursorY + 130f, heroLabelPaint)

            cursorY += 174f
        }

        // Numbered Top 1..N rows
        val rankPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgInt
            textSize = 28f
            alpha = 185
            textAlign = Paint.Align.CENTER
        }
        val rowTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgInt
            textSize = 31f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        if (items.isEmpty()) {
            canvas.drawText("Sem reproduções registradas neste período.", pad, cursorY + 42f, pillTextPaint)
        } else {
            items.forEachIndexed { idx, item ->
                val centerY = cursorY + rowHeight / 2f
                canvas.drawText("${idx + 1}", pad + 20f, centerY + 10f, rankPaint)

                val thumbSize = 62f
                val artRect = RectF(pad + 54f, centerY - thumbSize / 2f, pad + 54f + thumbSize, centerY + thumbSize / 2f)
                drawArtworkThumb(context, canvas, item.albumArtUri, item.trackUri, artRect, badgeBgPaint)

                val badgeW = 84f
                val badgeH = 52f
                val badgeRect = RectF(width - pad - badgeW, centerY - badgeH / 2f, width - pad, centerY + badgeH / 2f)
                canvas.drawRoundRect(badgeRect, 12f, 12f, badgeBgPaint)
                canvas.drawText("${item.playCount}", badgeRect.centerX(), centerY + 11f, badgeFgPaint)

                val textStartX = artRect.right + 22f
                val maxTextW = (badgeRect.left - 18f - textStartX).coerceAtLeast(100f)
                val line = "${item.title} • ${item.artist}"
                val ellipsized = TextUtils.ellipsize(line, rowTextPaint, maxTextW, TextUtils.TruncateAt.END).toString()
                canvas.drawText(ellipsized, textStartX, centerY + 11f, rowTextPaint)

                cursorY += rowHeight
            }
        }

        // Clean app-only footer (no third-party marks)
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgInt
            textSize = 26f
            alpha = 190
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Pulse Music · Offline Audio Player", width / 2f, height - 42f, footerPaint)

        return bitmap
    }

    private fun drawArtworkThumb(
        context: Context,
        canvas: Canvas,
        albumArtUri: Uri?,
        trackUri: Uri?,
        dest: RectF,
        fallbackPaint: Paint
    ) {
        val thumb = loadSmallThumb(context, albumArtUri, trackUri, 96)
        if (thumb != null) {
            try {
                canvas.drawBitmap(thumb, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            } finally {
                thumb.recycle()
            }
        } else {
            canvas.drawRoundRect(dest, 10f, 10f, fallbackPaint)
        }
    }

    private fun loadSmallThumb(
        context: Context,
        albumArtUri: Uri?,
        trackUri: Uri?,
        sizePx: Int
    ): Bitmap? {
        if (albumArtUri != null) {
            val fromAlbumArt = runCatching {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = 2
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                context.contentResolver.openInputStream(albumArtUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }.getOrNull()
            if (fromAlbumArt != null) return fromAlbumArt
        }
        if (trackUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return runCatching {
                context.contentResolver.loadThumbnail(trackUri, Size(sizePx, sizePx), null)
            }.getOrNull()
        }
        return null
    }
}
