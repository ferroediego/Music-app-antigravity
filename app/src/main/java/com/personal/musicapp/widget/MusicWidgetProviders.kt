package com.personal.musicapp.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.util.Size
import android.widget.RemoteViews
import com.personal.musicapp.MainActivity
import com.personal.musicapp.MusicApplication
import com.personal.musicapp.R
import com.personal.musicapp.data.model.MoodCategory
import com.personal.musicapp.data.prefs.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object WidgetContracts {
    const val EXTRA_OPEN_DESTINATION = "com.personal.musicapp.EXTRA_OPEN_DESTINATION"
    const val DEST_PLAYER = "PLAYER"
    const val DEST_MOOD = "MOOD"
    const val DEST_LAB = "LAB"

    const val ACTION_PLAY_PAUSE = "com.personal.musicapp.widget.ACTION_PLAY_PAUSE"
    const val ACTION_NEXT = "com.personal.musicapp.widget.ACTION_NEXT"
    const val ACTION_PREV = "com.personal.musicapp.widget.ACTION_PREV"
    const val ACTION_TOGGLE_FAV = "com.personal.musicapp.widget.ACTION_TOGGLE_FAV"
    const val ACTION_TOGGLE_SHUFFLE = "com.personal.musicapp.widget.ACTION_TOGGLE_SHUFFLE"
}

class CompactMusicWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        MusicWidgetUpdater.updateAllWidgets(context)
    }
}

class ExpandedMusicWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        MusicWidgetUpdater.updateAllWidgets(context)
    }
}

class MusicWidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? MusicApplication ?: return
        val action = intent.action ?: return
        val pendingResult = goAsync()

        MusicWidgetUpdater.scope.launch {
            try {
                when (action) {
                    WidgetContracts.ACTION_PLAY_PAUSE -> {
                        launch(Dispatchers.Main) { app.playerController.togglePlayPause() }.join()
                    }
                    WidgetContracts.ACTION_NEXT -> {
                        launch(Dispatchers.Main) { app.playerController.skipNext() }.join()
                    }
                    WidgetContracts.ACTION_PREV -> {
                        launch(Dispatchers.Main) { app.playerController.skipPrevious() }.join()
                    }
                    WidgetContracts.ACTION_TOGGLE_SHUFFLE -> {
                        launch(Dispatchers.Main) { app.playerController.toggleShuffle() }.join()
                    }
                    WidgetContracts.ACTION_TOGGLE_FAV -> {
                        val trackId = app.playerController.state.value.currentTrack?.id
                        if (trackId != null) {
                            app.database.musicDao().toggleFavorite(trackId)
                        }
                    }
                }
                MusicWidgetUpdater.updateAllWidgetsNow(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * Event-driven Home Screen widget updater (zero background polling).
 * Downsamples album artwork to <= 160x160 RGB_565 (~50 KB) to prevent TransactionTooLargeException
 * on Samsung One UI / Android 14.
 */
object MusicWidgetUpdater {
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private const val MAX_ARTWORK_PX = 160
    @Volatile
    private var cachedTrackId: Long? = null
    @Volatile
    private var cachedBitmap: Bitmap? = null

    fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateAllWidgetsNow(appContext)
        }
    }

    suspend fun updateAllWidgetsNow(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val compactIds = manager.getAppWidgetIds(
            ComponentName(context, CompactMusicWidgetProvider::class.java)
        )
        val expandedIds = manager.getAppWidgetIds(
            ComponentName(context, ExpandedMusicWidgetProvider::class.java)
        )
        if (compactIds.isEmpty() && expandedIds.isEmpty()) return

        val app = context.applicationContext as? MusicApplication ?: return
        val playback = app.playerController.state.value
        val lab = app.audioLabEngine.state.value
        val prefs = runCatching { app.preferencesRepository.preferencesFlow.first() }.getOrNull()
        val isLight = prefs?.themeMode == ThemeMode.LIGHT
        val accentInt = (prefs?.accentColorArgb ?: 0xFF7C6BFFL).toInt()

        val track = playback.currentTrack
        val isFavorite = if (track != null) {
            runCatching { app.database.musicDao().getTrackMeta(track.id)?.isFavorite == true }
                .getOrDefault(false)
        } else {
            false
        }
        val primaryMoodLabel = if (track != null) {
            runCatching {
                val moodKey = app.database.musicDao().getMoodKeysForTrack(track.id).firstOrNull()
                moodKey?.let { MoodCategory.fromKey(it)?.label }
            }.getOrNull()
        } else {
            null
        }

        val artworkBitmap = if (track != null) {
            loadDownsampledArtwork(context, track.id, track.albumArtUri)
        } else {
            null
        }

        val dspChipText = buildChipLabel(primaryMoodLabel, lab.activePreset.label, lab.activeCustomPresetName, lab.audio8DEnabled)

        if (compactIds.isNotEmpty()) {
            val views = buildCompactViews(
                context = context,
                title = track?.title ?: "Pulse Music",
                artist = track?.artist ?: "Toque para abrir a biblioteca",
                isPlaying = playback.isPlaying,
                artwork = artworkBitmap,
                isLight = isLight,
                accentColor = accentInt
            )
            manager.updateAppWidget(compactIds, views)
        }

        if (expandedIds.isNotEmpty()) {
            val views = buildExpandedViews(
                context = context,
                title = track?.title ?: "Pulse Music",
                artist = track?.artist ?: "Toque para abrir a biblioteca",
                chipText = dspChipText,
                isPlaying = playback.isPlaying,
                isFavorite = isFavorite,
                isShuffle = playback.shuffleEnabled,
                artwork = artworkBitmap,
                isLight = isLight,
                accentColor = accentInt
            )
            manager.updateAppWidget(expandedIds, views)
        }
    }

    private fun buildChipLabel(
        moodLabel: String?,
        presetLabel: String,
        customPresetName: String?,
        audio8D: Boolean
    ): String {
        val parts = mutableListOf<String>()
        if (!moodLabel.isNullOrBlank()) parts += moodLabel
        val dspName = customPresetName ?: presetLabel
        parts += if (audio8D) "$dspName · 8D" else dspName
        return parts.joinToString(" · ")
    }

    private fun buildCompactViews(
        context: Context,
        title: String,
        artist: String,
        isPlaying: Boolean,
        artwork: Bitmap?,
        isLight: Boolean,
        accentColor: Int
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_music_compact)
        val primaryText = if (isLight) Color.parseColor("#16161C") else Color.parseColor("#F4F4F8")
        val secondaryText = if (isLight) Color.parseColor("#545463") else Color.parseColor("#B0B0BC")

        views.setInt(
            R.id.widget_root,
            "setBackgroundResource",
            if (isLight) R.drawable.widget_bg_light else R.drawable.widget_bg_dark
        )
        views.setTextViewText(R.id.widget_title, title)
        views.setTextViewText(R.id.widget_artist, artist)
        views.setTextColor(R.id.widget_title, primaryText)
        views.setTextColor(R.id.widget_artist, secondaryText)

        if (artwork != null) {
            views.setImageViewBitmap(R.id.widget_artwork, artwork)
        } else {
            views.setImageViewResource(R.id.widget_artwork, R.mipmap.ic_launcher)
        }

        views.setImageViewResource(
            R.id.widget_btn_play_pause,
            if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        )
        views.setInt(R.id.widget_btn_prev, "setColorFilter", primaryText)
        views.setInt(R.id.widget_btn_next, "setColorFilter", primaryText)
        views.setInt(R.id.widget_btn_play_pause, "setColorFilter", accentColor)

        val openPlayer = createOpenAppPendingIntent(context, WidgetContracts.DEST_PLAYER, 101)
        views.setOnClickPendingIntent(R.id.widget_artwork, openPlayer)
        views.setOnClickPendingIntent(R.id.widget_text_container, openPlayer)

        views.setOnClickPendingIntent(
            R.id.widget_btn_prev,
            createActionPendingIntent(context, WidgetContracts.ACTION_PREV, 201)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_play_pause,
            createActionPendingIntent(context, WidgetContracts.ACTION_PLAY_PAUSE, 202)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_next,
            createActionPendingIntent(context, WidgetContracts.ACTION_NEXT, 203)
        )
        return views
    }

    private fun buildExpandedViews(
        context: Context,
        title: String,
        artist: String,
        chipText: String,
        isPlaying: Boolean,
        isFavorite: Boolean,
        isShuffle: Boolean,
        artwork: Bitmap?,
        isLight: Boolean,
        accentColor: Int
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_music_expanded)
        val primaryText = if (isLight) Color.parseColor("#16161C") else Color.parseColor("#F4F4F8")
        val secondaryText = if (isLight) Color.parseColor("#545463") else Color.parseColor("#B0B0BC")
        val inactiveIcon = if (isLight) Color.parseColor("#6B6B7A") else Color.parseColor("#9B9BA8")

        views.setInt(
            R.id.widget_root,
            "setBackgroundResource",
            if (isLight) R.drawable.widget_bg_light else R.drawable.widget_bg_dark
        )
        views.setTextViewText(R.id.widget_title, title)
        views.setTextViewText(R.id.widget_artist, artist)
        views.setTextViewText(R.id.widget_chip, chipText)
        views.setTextColor(R.id.widget_title, primaryText)
        views.setTextColor(R.id.widget_artist, secondaryText)
        views.setTextColor(R.id.widget_chip, accentColor)
        views.setTextColor(R.id.widget_shortcut_mood, secondaryText)
        views.setTextColor(R.id.widget_shortcut_lab, secondaryText)

        if (artwork != null) {
            views.setImageViewBitmap(R.id.widget_artwork, artwork)
        } else {
            views.setImageViewResource(R.id.widget_artwork, R.mipmap.ic_launcher)
        }

        views.setImageViewResource(
            R.id.widget_btn_play_pause,
            if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        )
        views.setImageViewResource(
            R.id.widget_btn_fav,
            if (isFavorite) R.drawable.ic_widget_fav else R.drawable.ic_widget_fav_outline
        )

        views.setInt(R.id.widget_btn_prev, "setColorFilter", primaryText)
        views.setInt(R.id.widget_btn_next, "setColorFilter", primaryText)
        views.setInt(R.id.widget_btn_play_pause, "setColorFilter", accentColor)
        views.setInt(R.id.widget_btn_fav, "setColorFilter", if (isFavorite) accentColor else inactiveIcon)
        views.setInt(R.id.widget_btn_shuffle, "setColorFilter", if (isShuffle) accentColor else inactiveIcon)

        val openPlayer = createOpenAppPendingIntent(context, WidgetContracts.DEST_PLAYER, 301)
        views.setOnClickPendingIntent(R.id.widget_header, openPlayer)
        views.setOnClickPendingIntent(
            R.id.widget_shortcut_mood,
            createOpenAppPendingIntent(context, WidgetContracts.DEST_MOOD, 302)
        )
        views.setOnClickPendingIntent(
            R.id.widget_shortcut_lab,
            createOpenAppPendingIntent(context, WidgetContracts.DEST_LAB, 303)
        )

        views.setOnClickPendingIntent(
            R.id.widget_btn_fav,
            createActionPendingIntent(context, WidgetContracts.ACTION_TOGGLE_FAV, 401)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_prev,
            createActionPendingIntent(context, WidgetContracts.ACTION_PREV, 402)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_play_pause,
            createActionPendingIntent(context, WidgetContracts.ACTION_PLAY_PAUSE, 403)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_next,
            createActionPendingIntent(context, WidgetContracts.ACTION_NEXT, 404)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_shuffle,
            createActionPendingIntent(context, WidgetContracts.ACTION_TOGGLE_SHUFFLE, 405)
        )
        return views
    }

    private fun createOpenAppPendingIntent(
        context: Context,
        destination: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(WidgetContracts.EXTRA_OPEN_DESTINATION, destination)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun createActionPendingIntent(
        context: Context,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MusicWidgetActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun loadDownsampledArtwork(context: Context, trackId: Long, uri: Uri): Bitmap? {
        if (cachedTrackId == trackId && cachedBitmap != null && !cachedBitmap!!.isRecycled) {
            return cachedBitmap
        }
        val decoded = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val thumb = context.contentResolver.loadThumbnail(
                    uri,
                    Size(MAX_ARTWORK_PX, MAX_ARTWORK_PX),
                    null
                )
                scaleDownRgb565(thumb, MAX_ARTWORK_PX)
            } else {
                decodeStreamDownsampled(context, uri, MAX_ARTWORK_PX)
            }
        }.getOrNull() ?: runCatching {
            decodeStreamDownsampled(context, uri, MAX_ARTWORK_PX)
        }.getOrNull()

        cachedTrackId = trackId
        cachedBitmap = decoded
        return decoded
    }

    private fun decodeStreamDownsampled(context: Context, uri: Uri, maxPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxPx * 2 || bounds.outHeight / sampleSize > maxPx * 2) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null
        return scaleDownRgb565(bmp, maxPx)
    }

    private fun scaleDownRgb565(source: Bitmap, maxPx: Int): Bitmap {
        val w = source.width
        val h = source.height
        val targetW: Int
        val targetH: Int
        if (w <= maxPx && h <= maxPx && source.config == Bitmap.Config.RGB_565) {
            return source
        }
        if (w >= h) {
            targetW = minOf(w, maxPx)
            targetH = ((h.toFloat() / w.coerceAtLeast(1)) * targetW).toInt().coerceAtLeast(1)
        } else {
            targetH = minOf(h, maxPx)
            targetW = ((w.toFloat() / h.coerceAtLeast(1)) * targetH).toInt().coerceAtLeast(1)
        }
        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        val rgb565 = if (scaled.config != Bitmap.Config.RGB_565) {
            scaled.copy(Bitmap.Config.RGB_565, false)?.also {
                if (scaled !== source) scaled.recycle()
            } ?: scaled
        } else {
            scaled
        }
        if (source !== rgb565 && source !== scaled) source.recycle()
        return rgb565
    }
}
