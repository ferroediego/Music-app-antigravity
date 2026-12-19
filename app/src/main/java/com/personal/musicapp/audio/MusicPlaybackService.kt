package com.personal.musicapp.audio

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.personal.musicapp.MainActivity
import com.personal.musicapp.MusicApplication
import com.personal.musicapp.R
import com.personal.musicapp.ui.lockscreen.LockScreenPlayerActivity
import com.personal.musicapp.widget.MusicWidgetUpdater
import com.personal.musicapp.widget.WidgetContracts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground MediaSessionService backed by ExoPlayer.
 * - Injects Audio8DProcessor into the AudioSink and binds AudioLabEngine for real-time DSP.
 * - Uses C.WAKE_MODE_LOCAL (with WAKE_LOCK permission) for uninterrupted background playback.
 * - Publishes VISIBILITY_PUBLIC media notification with custom actions (Favoritar, Aleatório, Trocar música).
 * - Uses direct Activity PendingIntents on notification/sessionActivity to open LockScreenPlayerActivity
 *   safely without Android 14 Background Activity Launch (BAL) blocks.
 */
class MusicPlaybackService : MediaSessionService() {

    companion object {
        private const val ACTION_TOGGLE_FAVORITE = "com.personal.musicapp.session.TOGGLE_FAVORITE"
        private const val ACTION_TOGGLE_SHUFFLE = "com.personal.musicapp.session.TOGGLE_SHUFFLE"
        private const val ACTION_SWITCH_MUSIC = "com.personal.musicapp.session.SWITCH_MUSIC"
        private const val LABEL_SWITCH_MUSIC = "Trocar música"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    @Volatile
    private var lockScreenPickerEnabled: Boolean = false

    @Volatile
    private var lockScreenAutoOpenOnScreenOn: Boolean = false

    @Volatile
    private var favoriteTrackIds: Set<Long> = emptySet()

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF, Intent.ACTION_USER_PRESENT -> {
                    refreshSessionActivityPendingIntent()
                }
                Intent.ACTION_SCREEN_ON -> {
                    refreshSessionActivityPendingIntent()
                    val player = exoPlayer
                    if (lockScreenPickerEnabled &&
                        lockScreenAutoOpenOnScreenOn &&
                        isDeviceLocked() &&
                        player != null &&
                        player.isPlaying
                    ) {
                        runCatching {
                            val pickerIntent = Intent(this@MusicPlaybackService, LockScreenPlayerActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                            startActivity(pickerIntent)
                        }
                    }
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        ensurePublicNotificationChannel()

        val app = application as MusicApplication
        val audioLabEngine = app.audioLabEngine

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(audioLabEngine.audio8DProcessor))
                    .build()
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        exoPlayer = player

        audioLabEngine.attachPlayer(player)

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val base = super.onConnect(session, controller)
                val sessionCommands = base.availableSessionCommands.buildUpon()
                    .add(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SWITCH_MUSIC, Bundle.EMPTY))
                    .build()
                val playerCommands = base.availablePlayerCommands.buildUpon()
                    .add(Player.COMMAND_SEEK_TO_MEDIA_ITEM)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .setAvailablePlayerCommands(playerCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    ACTION_TOGGLE_FAVORITE -> {
                        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
                        if (currentId != null) {
                            serviceScope.launch(Dispatchers.IO) {
                                app.database.musicDao().toggleFavorite(currentId)
                                MusicWidgetUpdater.updateAllWidgetsNow(this@MusicPlaybackService)
                            }
                        }
                    }
                    ACTION_TOGGLE_SHUFFLE -> {
                        player.shuffleModeEnabled = !player.shuffleModeEnabled
                        updateCustomLayout()
                        MusicWidgetUpdater.updateAllWidgets(this@MusicPlaybackService)
                    }
                    ACTION_SWITCH_MUSIC -> {
                        launchMusicSwitcherFallback()
                    }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }

        val session = MediaSession.Builder(this, player)
            .setCallback(callback)
            .setSessionActivity(buildSessionActivityPendingIntent())
            .build()
        mediaSession = session

        // Wrap DefaultMediaNotificationProvider so the notification always uses VISIBILITY_PUBLIC
        // and the "Trocar música" action uses a direct Activity PendingIntent (Android 14 BAL-safe).
        val defaultProvider = DefaultMediaNotificationProvider.Builder(this).build()
        setMediaNotificationProvider(object : MediaNotification.Provider {
            override fun createNotification(
                mediaSession: MediaSession,
                customLayout: ImmutableList<CommandButton>,
                actionFactory: MediaNotification.ActionFactory,
                onNotificationChangedCallback: MediaNotification.Provider.Callback
            ): MediaNotification {
                val baseNotification = defaultProvider.createNotification(
                    mediaSession,
                    customLayout,
                    actionFactory,
                    onNotificationChangedCallback
                )
                val notification = baseNotification.notification
                notification.visibility = Notification.VISIBILITY_PUBLIC

                // Replace the "Trocar música" action's PendingIntent with a direct Activity PendingIntent
                // so Android 14 grants BAL exemption when tapped from the Lock Screen or notification shade.
                val actions = notification.actions
                if (actions != null) {
                    val switchPendingIntent = buildSwitchMusicActivityPendingIntent()
                    for (i in actions.indices) {
                        val act = actions[i]
                        if (act.title?.toString() == LABEL_SWITCH_MUSIC) {
                            actions[i] = Notification.Action.Builder(
                                act.getIcon(),
                                act.title,
                                switchPendingIntent
                            ).build()
                        }
                    }
                }
                return baseNotification
            }

            override fun handleCustomCommand(
                session: MediaSession,
                action: String,
                extras: Bundle
            ): Boolean {
                return defaultProvider.handleCustomCommand(session, action, extras)
            }
        })

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                updateCustomLayout()
                MusicWidgetUpdater.updateAllWidgets(this@MusicPlaybackService)
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                updateCustomLayout()
                MusicWidgetUpdater.updateAllWidgets(this@MusicPlaybackService)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                MusicWidgetUpdater.updateAllWidgets(this@MusicPlaybackService)
            }
        })

        serviceScope.launch {
            app.preferencesRepository.preferencesFlow.collectLatest { prefs ->
                lockScreenPickerEnabled = prefs.lockScreenPickerEnabled
                lockScreenAutoOpenOnScreenOn = prefs.lockScreenAutoOpenOnScreenOn
                refreshSessionActivityPendingIntent()
                updateCustomLayout()
            }
        }

        serviceScope.launch {
            app.database.musicDao().observeFavoriteTrackIds().collectLatest { ids ->
                favoriteTrackIds = ids.toSet()
                updateCustomLayout()
            }
        }

        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            screenFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        updateCustomLayout()
    }

    @OptIn(UnstableApi::class)
    private fun ensurePublicNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val channelId = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
            val channel = NotificationChannel(
                channelId,
                "Reprodução de Música",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controles de reprodução na notificação e tela de bloqueio"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    @OptIn(UnstableApi::class)
    private fun updateCustomLayout() {
        val session = mediaSession ?: return
        val player = exoPlayer ?: return
        val currentTrackId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val isFav = currentTrackId != null && currentTrackId in favoriteTrackIds
        val isShuffle = player.shuffleModeEnabled

        val favButton = CommandButton.Builder()
            .setDisplayName(if (isFav) "Desfavoritar" else "Favoritar")
            .setIconResId(if (isFav) R.drawable.ic_widget_fav else R.drawable.ic_widget_fav_outline)
            .setSessionCommand(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
            .build()

        val shuffleButton = CommandButton.Builder()
            .setDisplayName(if (isShuffle) "Aleatório ativo" else "Aleatório")
            .setIconResId(R.drawable.ic_widget_shuffle)
            .setSessionCommand(SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY))
            .build()

        val switchButton = CommandButton.Builder()
            .setDisplayName(LABEL_SWITCH_MUSIC)
            .setIconResId(R.drawable.ic_widget_queue)
            .setSessionCommand(SessionCommand(ACTION_SWITCH_MUSIC, Bundle.EMPTY))
            .build()

        session.setCustomLayout(listOf(favButton, shuffleButton, switchButton))
    }

    private fun isDeviceLocked(): Boolean {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isKeyguardLocked == true
    }

    private fun refreshSessionActivityPendingIntent() {
        mediaSession?.setSessionActivity(buildSessionActivityPendingIntent())
    }

    private fun buildSessionActivityPendingIntent(): PendingIntent {
        val openLockPicker = lockScreenPickerEnabled && isDeviceLocked()
        val targetIntent = if (openLockPicker) {
            Intent(this, LockScreenPlayerActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        } else {
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(WidgetContracts.EXTRA_OPEN_DESTINATION, WidgetContracts.DEST_PLAYER)
            }
        }
        return PendingIntent.getActivity(
            this,
            if (openLockPicker) 501 else 500,
            targetIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun buildSwitchMusicActivityPendingIntent(): PendingIntent {
        val targetIntent = if (lockScreenPickerEnabled) {
            Intent(this, LockScreenPlayerActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        } else {
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(WidgetContracts.EXTRA_OPEN_DESTINATION, WidgetContracts.DEST_PLAYER)
            }
        }
        return PendingIntent.getActivity(
            this,
            502,
            targetIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun launchMusicSwitcherFallback() {
        runCatching {
            val intent = if (lockScreenPickerEnabled && isDeviceLocked()) {
                Intent(this, LockScreenPlayerActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            } else {
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(WidgetContracts.EXTRA_OPEN_DESTINATION, WidgetContracts.DEST_PLAYER)
                }
            }
            startActivity(intent)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        serviceScope.cancel()
        (application as? MusicApplication)?.audioLabEngine?.detachPlayer()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        exoPlayer = null
        super.onDestroy()
    }
}
