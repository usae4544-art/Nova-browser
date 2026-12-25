package com.example.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R

/**
 * Full Android MediaSession + MediaStyle Foreground Playback Service.
 * Supports background YouTube & HTML5 video/audio playback with Lock-Screen &
 * Notification-Shade controls: Play/Pause, Seek Back (-10s), Seek Forward (+10s),
 * draggable progress SeekBar, live Track Title / Host metadata, and Stop.
 */
class NovaBackgroundAudioService : Service() {

    private var mediaSession: MediaSession? = null
    private var artworkBitmap: Bitmap? = null
    private var currentTitle: String = "Playing Media"
    private var currentHost: String = "Nova Browser"
    private var currentPlaying: Boolean = true
    private var currentPositionMs: Long = 0L
    private var currentDurationMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        artworkBitmap = runCatching {
            BitmapFactory.decodeResource(resources, R.drawable.img_nova_icon_fg)
        }.getOrNull()

        mediaSession = MediaSession(this, "NovaMediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    currentPlaying = true
                    onTogglePlayPauseRequested?.invoke(true)
                    publishNotification()
                }

                override fun onPause() {
                    currentPlaying = false
                    onTogglePlayPauseRequested?.invoke(false)
                    publishNotification()
                }

                override fun onSkipToNext() {
                    currentPositionMs = (currentPositionMs + SEEK_STEP_MS)
                        .let { if (currentDurationMs > 0L) it.coerceAtMost(currentDurationMs) else it }
                    onSeekByRequested?.invoke(SEEK_STEP_SEC)
                    publishNotification()
                }

                override fun onSkipToPrevious() {
                    currentPositionMs = (currentPositionMs - SEEK_STEP_MS).coerceAtLeast(0L)
                    onSeekByRequested?.invoke(-SEEK_STEP_SEC)
                    publishNotification()
                }

                override fun onFastForward() {
                    currentPositionMs = (currentPositionMs + SEEK_STEP_MS)
                        .let { if (currentDurationMs > 0L) it.coerceAtMost(currentDurationMs) else it }
                    onSeekByRequested?.invoke(SEEK_STEP_SEC)
                    publishNotification()
                }

                override fun onRewind() {
                    currentPositionMs = (currentPositionMs - SEEK_STEP_MS).coerceAtLeast(0L)
                    onSeekByRequested?.invoke(-SEEK_STEP_SEC)
                    publishNotification()
                }

                override fun onSeekTo(pos: Long) {
                    currentPositionMs = pos.coerceAtLeast(0L)
                        .let { if (currentDurationMs > 0L) it.coerceAtMost(currentDurationMs) else it }
                    onSeekToRequested?.invoke(currentPositionMs)
                    publishNotification()
                }

                override fun onStop() {
                    onStopRequested?.invoke()
                    stopSelf()
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> {
                val nextPlay = !currentPlaying
                currentPlaying = nextPlay
                onTogglePlayPauseRequested?.invoke(nextPlay)
                publishNotification()
                return START_NOT_STICKY
            }
            ACTION_SEEK_BACK -> {
                currentPositionMs = (currentPositionMs - SEEK_STEP_MS).coerceAtLeast(0L)
                onSeekByRequested?.invoke(-SEEK_STEP_SEC)
                publishNotification()
                return START_NOT_STICKY
            }
            ACTION_SEEK_FORWARD -> {
                currentPositionMs = (currentPositionMs + SEEK_STEP_MS)
                    .let { if (currentDurationMs > 0L) it.coerceAtMost(currentDurationMs) else it }
                onSeekByRequested?.invoke(SEEK_STEP_SEC)
                publishNotification()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                onStopRequested?.invoke()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() }?.let { currentTitle = it }
        intent?.getStringExtra(EXTRA_HOST)?.takeIf { it.isNotBlank() }?.let { currentHost = it }
        if (intent?.hasExtra(EXTRA_PLAYING) == true) {
            currentPlaying = intent.getBooleanExtra(EXTRA_PLAYING, true)
        }
        if (intent?.hasExtra(EXTRA_POSITION_MS) == true) {
            currentPositionMs = intent.getLongExtra(EXTRA_POSITION_MS, currentPositionMs).coerceAtLeast(0L)
        }
        if (intent?.hasExtra(EXTRA_DURATION_MS) == true) {
            currentDurationMs = intent.getLongExtra(EXTRA_DURATION_MS, currentDurationMs).coerceAtLeast(0L)
        }

        isRunning = true
        publishNotification(startInForeground = true)
        return START_NOT_STICKY
    }

    private fun publishNotification(startInForeground: Boolean = false) {
        val session = mediaSession ?: return

        val metaBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, currentTitle)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, currentHost)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, if (currentPlaying) "Playing in background" else "Paused")
        if (currentDurationMs > 0L) {
            metaBuilder.putLong(MediaMetadata.METADATA_KEY_DURATION, currentDurationMs)
        }
        artworkBitmap?.let {
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it)
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, it)
        }
        session.setMetadata(metaBuilder.build())

        val stateActions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_REWIND or
            PlaybackState.ACTION_FAST_FORWARD or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_STOP

        val playbackState = PlaybackState.Builder()
            .setActions(stateActions)
            .setState(
                if (currentPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                currentPositionMs,
                if (currentPlaying) 1.0f else 0.0f
            )
            .build()
        session.setPlaybackState(playbackState)

        val openIntent = PendingIntent.getActivity(
            this,
            301,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val seekBackIntent = PendingIntent.getService(
            this,
            304,
            Intent(this, NovaBackgroundAudioService::class.java).apply { action = ACTION_SEEK_BACK },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            302,
            Intent(this, NovaBackgroundAudioService::class.java).apply { action = ACTION_TOGGLE_PLAY_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val seekFwdIntent = PendingIntent.getService(
            this,
            305,
            Intent(this, NovaBackgroundAudioService::class.java).apply { action = ACTION_SEEK_FORWARD },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            303,
            Intent(this, NovaBackgroundAudioService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusSuffix = if (currentPlaying) "Playing" else "Paused"
        val timeText = if (currentDurationMs > 0L) {
            " · ${formatTime(currentPositionMs)} / ${formatTime(currentDurationMs)}"
        } else ""

        val style = Notification.MediaStyle()
            .setMediaSession(session.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)

        val playPauseIcon = if (currentPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseLabel = if (currentPlaying) "Pause" else "Play"

        @Suppress("DEPRECATION")
        val notificationBuilder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }

        val notification = notificationBuilder
            .setSmallIcon(R.mipmap.ic_launcher)
            .setLargeIcon(artworkBitmap)
            .setContentTitle(currentTitle)
            .setContentText("$currentHost · $statusSuffix$timeText")
            .setContentIntent(openIntent)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(currentPlaying)
            .setStyle(style)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_rew, "-10s", seekBackIntent).build())
            .addAction(Notification.Action.Builder(playPauseIcon, playPauseLabel, toggleIntent).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_ff, "+10s", seekFwdIntent).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent).build())
            .build()

        if (startInForeground) {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            runCatching {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            }.onFailure {
                stopSelf()
            }
        } else {
            runCatching {
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    override fun onDestroy() {
        isRunning = false
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Background Media Controls",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Play, pause, seek (-10s / +10s), and monitor background videos & audio"
            setSound(null, null)
            setShowBadge(false)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    private fun formatTime(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) String.format("%d:%02d:%02d", h, m, s)
        else String.format("%d:%02d", m, s)
    }

    companion object {
        private const val CHANNEL_ID = "nova_bg_media"
        private const val NOTIFICATION_ID = 4401
        private const val SEEK_STEP_SEC = 10
        private const val SEEK_STEP_MS = SEEK_STEP_SEC * 1000L

        const val ACTION_START = "com.example.media.ACTION_START"
        const val ACTION_UPDATE = "com.example.media.ACTION_UPDATE"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.media.ACTION_TOGGLE_PLAY_PAUSE"
        const val ACTION_SEEK_BACK = "com.example.media.ACTION_SEEK_BACK"
        const val ACTION_SEEK_FORWARD = "com.example.media.ACTION_SEEK_FORWARD"
        const val ACTION_STOP = "com.example.media.ACTION_STOP"

        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_HOST = "extra_host"
        const val EXTRA_PLAYING = "extra_playing"
        const val EXTRA_POSITION_MS = "extra_position_ms"
        const val EXTRA_DURATION_MS = "extra_duration_ms"

        @Volatile
        var isRunning: Boolean = false

        @Volatile
        var onTogglePlayPauseRequested: ((play: Boolean) -> Unit)? = null

        @Volatile
        var onSeekByRequested: ((deltaSeconds: Int) -> Unit)? = null

        @Volatile
        var onSeekToRequested: ((positionMs: Long) -> Unit)? = null

        @Volatile
        var onStopRequested: (() -> Unit)? = null

        fun start(
            context: Context,
            title: String,
            host: String,
            playing: Boolean = true,
            positionMs: Long = 0L,
            durationMs: Long = 0L
        ) {
            val intent = Intent(context, NovaBackgroundAudioService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_HOST, host)
                putExtra(EXTRA_PLAYING, playing)
                putExtra(EXTRA_POSITION_MS, positionMs)
                putExtra(EXTRA_DURATION_MS, durationMs)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun updateIfRunning(
            context: Context,
            title: String,
            host: String,
            playing: Boolean,
            positionMs: Long,
            durationMs: Long
        ) {
            if (!isRunning) return
            val intent = Intent(context, NovaBackgroundAudioService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_HOST, host)
                putExtra(EXTRA_PLAYING, playing)
                putExtra(EXTRA_POSITION_MS, positionMs)
                putExtra(EXTRA_DURATION_MS, durationMs)
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            isRunning = false
            runCatching {
                context.stopService(Intent(context, NovaBackgroundAudioService::class.java))
            }
        }
    }
}
