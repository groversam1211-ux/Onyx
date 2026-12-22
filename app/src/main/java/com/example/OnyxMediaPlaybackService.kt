package com.example

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.player.OnyxMediaSessionBridge
import com.example.player.OnyxSessionForwardingPlayer

/**
 * Media3 MediaSessionService powering lockscreen media controls, Bluetooth/headset buttons,
 * and foreground mediaPlayback resilience ONLY when Background Play / Background Audio is engaged.
 *
 * Strictly borrows the active ExoPlayer managed by PlayerEngineManager via OnyxMediaSessionBridge
 * and supports seamless HW <-> SW decoder replacement via `mediaSession.player = ...`.
 */
@OptIn(UnstableApi::class)
class OnyxMediaPlaybackService : MediaSessionService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        OnyxMediaSessionBridge.attachService(this)
        if (!OnyxMediaSessionBridge.isSessionAllowedNow()) {
            clearForegroundAndNotificationsInternal()
            stopSelf()
            return
        }
        OnyxMediaSessionBridge.activePlayer?.let { activePlayer ->
            attachOrUpdatePlayer(activePlayer)
        }
    }

    fun hasActiveSession(): Boolean = mediaSession != null

    fun attachOrUpdatePlayer(newPlayer: ExoPlayer) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { attachOrUpdatePlayer(newPlayer) }
            return
        }
        if (!OnyxMediaSessionBridge.isSessionAllowedNow()) {
            stopAndReleaseSessionOnly()
            return
        }
        val existing = mediaSession
        if (existing != null) {
            val currentWrapped = (existing.player as? OnyxSessionForwardingPlayer)?.wrappedExoPlayer
            if (currentWrapped !== newPlayer) {
                try {
                    existing.player = OnyxSessionForwardingPlayer(newPlayer)
                } catch (_: Exception) {
                    releaseSessionOnlyInternal()
                    createNewMediaSession(newPlayer)
                }
            }
            return
        }
        createNewMediaSession(newPlayer)
    }

    private fun createNewMediaSession(activePlayer: ExoPlayer) {
        if (!OnyxMediaSessionBridge.isSessionAllowedNow()) {
            releaseSessionOnlyInternal()
            clearForegroundAndNotificationsInternal()
            return
        }
        // Always release any prior service or foreground session before creating a new one with
        // the same SESSION_ID so Media3 never throws a duplicate session ID IllegalStateException.
        releaseSessionOnlyInternal()
        OnyxMediaSessionBridge.releaseForegroundSessionSync()
        try {
            val session = MediaSession.Builder(
                this,
                OnyxSessionForwardingPlayer(activePlayer)
            )
                .setId(SESSION_ID)
                .setSessionActivity(buildOpenPlayerPendingIntent())
                .build()
            mediaSession = session
            addSession(session)
        } catch (_: Exception) {
            mediaSession = null
        }
    }

    private fun buildOpenPlayerPendingIntent(): PendingIntent {
        val targetClass = if (OnyxMediaSessionBridge.isExternalPlayerSession) {
            ExternalPlayerActivity::class.java
        } else {
            MainActivity::class.java
        }
        val intent = Intent(this, targetClass).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ACTIVE_PLAYER, true)
        }
        return PendingIntent.getActivity(
            this,
            SESSION_ACTIVITY_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        if (!OnyxMediaSessionBridge.isSessionAllowedNow()) {
            stopAndReleaseSessionOnly()
            return null
        }
        if (mediaSession == null) {
            OnyxMediaSessionBridge.activePlayer?.let { activePlayer ->
                attachOrUpdatePlayer(activePlayer)
            }
        }
        return mediaSession
    }

    override fun onUpdateNotification(
        session: MediaSession,
        startInForegroundRequired: Boolean
    ) {
        if (!OnyxMediaSessionBridge.isSessionAllowedNow()) {
            stopAndReleaseSessionOnly()
            return
        }
        try {
            super.onUpdateNotification(session, startInForegroundRequired)
        } catch (_: Exception) {
            // Guard against Android 12-16 ForegroundServiceStartNotAllowedException / SecurityException
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        val allowContinue = OnyxMediaSessionBridge.isSessionAllowedNow() &&
            player?.playWhenReady == true
        if (!allowContinue) {
            try {
                player?.playWhenReady = false
                player?.stop()
            } catch (_: Exception) {
            }
            releaseSessionOnlyInternal()
            clearForegroundAndNotificationsInternal()
            stopSelf()
        }
    }

    fun stopAndReleaseSessionOnly() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { stopAndReleaseSessionOnly() }
            return
        }
        releaseSessionOnlyInternal()
        clearForegroundAndNotificationsInternal()
        stopSelf()
    }

    private fun releaseSessionOnlyInternal() {
        val session = mediaSession ?: return
        mediaSession = null
        try {
            removeSession(session)
        } catch (_: Exception) {
        }
        try {
            // Releases ONLY the MediaSession; PlayerEngineManager retains ExoPlayer ownership.
            session.release()
        } catch (_: Exception) {
        }
    }

    private fun clearForegroundAndNotificationsInternal() {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        try {
            NotificationManagerCompat.from(this)
                .cancel(DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
        try {
            getSystemService(NotificationManager::class.java)
                ?.cancel(DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        OnyxMediaSessionBridge.detachService(this)
        releaseSessionOnlyInternal()
        clearForegroundAndNotificationsInternal()
        super.onDestroy()
    }

    companion object {
        const val SESSION_ID = "onyx_playback_session"
        const val EXTRA_OPEN_ACTIVE_PLAYER = "onyx_extra_open_active_player"
        private const val SESSION_ACTIVITY_REQUEST_CODE = 4091
    }
}
