package com.example.player

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionToken
import com.example.ExternalPlayerActivity
import com.example.MainActivity
import com.example.OnyxMediaPlaybackService
import com.google.common.util.concurrent.ListenableFuture
import java.lang.ref.WeakReference

/**
 * Lightweight shared bridge between PlayerEngineManager's direct ExoPlayer instance and
 * OnyxMediaPlaybackService (Media3 MediaSessionService).
 *
 * Guarantees a single conflict-free Media3 MediaSession (`SESSION_ID`) is active whenever
 * video playback is open — either as a lightweight in-process foreground session (no
 * notification / no ForegroundService) or owned by OnyxMediaPlaybackService when Background
 * Play / Background Audio / Music-Only / Custom Popup is engaged — and releases cleanly on
 * exit or pause-on-exit so other media apps regain earbud control immediately.
 */
@OptIn(UnstableApi::class)
object OnyxMediaSessionBridge {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()

    @Volatile
    private var activeOwnerRef: WeakReference<Any>? = null

    @Volatile
    private var activePlayerRef: ExoPlayer? = null

    @Volatile
    private var attachedServiceRef: WeakReference<OnyxMediaPlaybackService>? = null

    @Volatile
    private var controllerFutureRef: ListenableFuture<MediaController>? = null

    @Volatile
    private var foregroundSession: MediaSession? = null

    @Volatile
    var isBackgroundPlayEnabled: Boolean = false
        private set

    @Volatile
    var isAutoBackgroundAudioEnabled: Boolean = false
        private set

    @Volatile
    var isCustomPopupActive: Boolean = false
        private set

    @Volatile
    var isMusicOnlyMode: Boolean = false
        private set

    @Volatile
    var isVaultPlaybackActive: Boolean = false
        private set

    @Volatile
    var isExternalPlayerSession: Boolean = false
        private set

    @Volatile
    private var skipNextHandler: (() -> Unit)? = null

    @Volatile
    private var skipPreviousHandler: (() -> Unit)? = null

    @Volatile
    private var hasNextProvider: (() -> Boolean)? = null

    @Volatile
    private var hasPreviousProvider: (() -> Boolean)? = null

    @Volatile
    private var isServiceSessionRequested: Boolean = false

    val activePlayer: ExoPlayer?
        get() = activePlayerRef

    /**
     * Private Vault videos are strictly barred from continuing playback in background/notification
     * shade so private content never lingers on lockscreens or Recents.
     */
    fun canContinueInBackground(): Boolean {
        return !isVaultPlaybackActive && (
            isBackgroundPlayEnabled ||
                isAutoBackgroundAudioEnabled ||
                isCustomPopupActive ||
                isMusicOnlyMode
            )
    }

    /**
     * True ONLY when an explicit foreground-persistent background mode is toggled ON
     * (manual BG Play ribbon toggle, Music-Only mode, or active Custom Resizable Popup).
     * Plain foreground playback uses a lightweight in-process MediaSession (no notification).
     */
    fun shouldKeepSessionAliveInForeground(): Boolean {
        return !isVaultPlaybackActive && (
            isBackgroundPlayEnabled ||
                isCustomPopupActive ||
                isMusicOnlyMode
            )
    }

    /**
     * Authoritative gate consulted by OnyxMediaPlaybackService before creating or publishing
     * a MediaSession / MediaStyle notification.
     */
    fun isSessionAllowedNow(): Boolean {
        return isServiceSessionRequested &&
            !isVaultPlaybackActive &&
            canContinueInBackground()
    }

    fun setBackgroundPlayEnabled(enabled: Boolean) {
        isBackgroundPlayEnabled = enabled
    }

    fun setAutoBackgroundAudioEnabled(enabled: Boolean) {
        isAutoBackgroundAudioEnabled = enabled
    }

    fun setCustomPopupActive(active: Boolean) {
        isCustomPopupActive = active
    }

    fun setMusicOnlyMode(enabled: Boolean) {
        isMusicOnlyMode = enabled
    }

    fun setPlaybackContext(
        owner: Any,
        isVaultVideo: Boolean,
        isExternalSession: Boolean,
        onSkipNext: () -> Unit,
        onSkipPrevious: () -> Unit,
        hasNext: () -> Boolean,
        hasPrevious: () -> Boolean
    ) {
        synchronized(lock) {
            activeOwnerRef = WeakReference(owner)
            isVaultPlaybackActive = isVaultVideo
            isExternalPlayerSession = isExternalSession
            skipNextHandler = onSkipNext
            skipPreviousHandler = onSkipPrevious
            hasNextProvider = hasNext
            hasPreviousProvider = hasPrevious
        }
    }

    fun updateActivePlayer(owner: Any, player: ExoPlayer) {
        val service: OnyxMediaPlaybackService?
        val hasFgSession: Boolean
        synchronized(lock) {
            activeOwnerRef = WeakReference(owner)
            activePlayerRef = player
            service = attachedServiceRef?.get()
            hasFgSession = foregroundSession != null
        }
        if (service != null && isSessionAllowedNow()) {
            runOnMain {
                releaseForegroundSessionInternal()
                service.attachOrUpdatePlayer(player)
            }
        } else if (hasFgSession) {
            runOnMain {
                val activeService = attachedServiceRef?.get()
                if (activeService != null && isSessionAllowedNow()) {
                    releaseForegroundSessionInternal()
                    activeService.attachOrUpdatePlayer(player)
                } else {
                    attachOrUpdateForegroundSessionInternal(
                        player = player,
                        contextForCreate = null
                    )
                }
            }
        }
    }

    /**
     * Attaches a lightweight in-process Media3 MediaSession for foreground earbud/headset/BT
     * button controls WITHOUT starting a foreground service or publishing a notification.
     * Strictly no-ops if OnyxMediaPlaybackService currently owns the single SESSION_ID.
     */
    fun ensureForegroundSession(context: Context, owner: Any, player: ExoPlayer) {
        val appContext = context.applicationContext
        synchronized(lock) {
            activeOwnerRef = WeakReference(owner)
            activePlayerRef = player
        }
        runOnMain {
            if (activePlayerRef !== player) return@runOnMain
            if (player.mediaItemCount <= 0 || player.playbackState == Player.STATE_IDLE) {
                releaseForegroundSessionInternal()
                return@runOnMain
            }
            val service = attachedServiceRef?.get()
            if (isSessionAllowedNow() && (service?.hasActiveSession() == true || controllerFutureRef != null)) {
                releaseForegroundSessionInternal()
                service?.attachOrUpdatePlayer(player)
                return@runOnMain
            }
            attachOrUpdateForegroundSessionInternal(player = player, contextForCreate = appContext)
        }
    }

    /**
     * Releases only the in-process foreground MediaSession (never touches ExoPlayer).
     */
    fun releaseForegroundSession(owner: Any? = null) {
        synchronized(lock) {
            if (owner != null) {
                val currentOwner = activeOwnerRef?.get()
                if (currentOwner != null && currentOwner !== owner) {
                    return
                }
            }
        }
        runOnMain {
            releaseForegroundSessionInternal()
        }
    }

    /**
     * Synchronous main-thread release invoked by OnyxMediaPlaybackService immediately before
     * creating its service MediaSession so the shared SESSION_ID is never registered twice.
     */
    fun releaseForegroundSessionSync() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            releaseForegroundSessionInternal()
        }
    }

    private fun attachOrUpdateForegroundSessionInternal(
        player: ExoPlayer,
        contextForCreate: Context?
    ) {
        val existing = foregroundSession
        if (existing != null) {
            val currentWrapped = (existing.player as? OnyxSessionForwardingPlayer)?.wrappedExoPlayer
            if (currentWrapped !== player) {
                try {
                    existing.player = OnyxSessionForwardingPlayer(player)
                } catch (_: Exception) {
                    releaseForegroundSessionInternal()
                    if (contextForCreate != null) {
                        createForegroundSessionInternal(contextForCreate, player)
                    }
                }
            }
            return
        }
        if (contextForCreate != null) {
            createForegroundSessionInternal(contextForCreate, player)
        }
    }

    private fun createForegroundSessionInternal(appContext: Context, player: ExoPlayer) {
        // Ensure zero duplicate session ID collisions before constructing.
        releaseForegroundSessionInternal()
        val service = attachedServiceRef?.get()
        if (service?.hasActiveSession() == true) {
            service.attachOrUpdatePlayer(player)
            return
        }
        try {
            val session = MediaSession.Builder(
                appContext,
                OnyxSessionForwardingPlayer(player)
            )
                .setId(OnyxMediaPlaybackService.SESSION_ID)
                .setSessionActivity(buildOpenPlayerPendingIntent(appContext))
                .build()
            foregroundSession = session
        } catch (_: Exception) {
            foregroundSession = null
        }
    }

    private fun releaseForegroundSessionInternal() {
        val session = foregroundSession ?: return
        foregroundSession = null
        try {
            session.release()
        } catch (_: Exception) {
        }
    }

    private fun buildOpenPlayerPendingIntent(appContext: Context): PendingIntent {
        val targetClass = if (isExternalPlayerSession) {
            ExternalPlayerActivity::class.java
        } else {
            MainActivity::class.java
        }
        val intent = Intent(appContext, targetClass).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(OnyxMediaPlaybackService.EXTRA_OPEN_ACTIVE_PLAYER, true)
        }
        return PendingIntent.getActivity(
            appContext,
            FOREGROUND_SESSION_ACTIVITY_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun attachService(service: OnyxMediaPlaybackService) {
        val player: ExoPlayer?
        synchronized(lock) {
            attachedServiceRef = WeakReference(service)
            player = activePlayerRef
        }
        if (player != null && isSessionAllowedNow()) {
            runOnMain {
                releaseForegroundSessionInternal()
                service.attachOrUpdatePlayer(player)
            }
        }
    }

    fun detachService(service: OnyxMediaPlaybackService) {
        synchronized(lock) {
            if (attachedServiceRef?.get() === service) {
                attachedServiceRef = null
            }
        }
    }

    /**
     * Safely binds/starts OnyxMediaPlaybackService via Media3 MediaController ONLY when
     * background playback is genuinely engaged (and never for Private Vault videos).
     * Releases any active foreground MediaSession synchronously first so SESSION_ID never collides.
     * Guarded against ForegroundServiceStartNotAllowedException on Android 12-16.
     */
    fun ensureServiceConnected(context: Context) {
        val appContext = context.applicationContext
        if (isVaultPlaybackActive || !canContinueInBackground()) {
            stopSessionService(appContext, clearActivePlayer = false)
            return
        }
        synchronized(lock) {
            isServiceSessionRequested = true
        }
        runOnMain {
            if (!isSessionAllowedNow()) {
                return@runOnMain
            }
            val currentPlayer = activePlayerRef ?: return@runOnMain
            // Release foreground session BEFORE handing ownership to OnyxMediaPlaybackService.
            releaseForegroundSessionInternal()
            val existingService = attachedServiceRef?.get()
            if (existingService != null) {
                existingService.attachOrUpdatePlayer(currentPlayer)
            }
            val hasFuture = synchronized(lock) { controllerFutureRef != null }
            if (hasFuture) return@runOnMain
            try {
                val sessionToken = SessionToken(
                    appContext,
                    ComponentName(appContext, OnyxMediaPlaybackService::class.java)
                )
                val future = MediaController.Builder(appContext, sessionToken).buildAsync()
                synchronized(lock) {
                    if (isServiceSessionRequested) {
                        controllerFutureRef = future
                    } else {
                        try {
                            MediaController.releaseFuture(future)
                        } catch (_: Exception) {
                        }
                    }
                }
            } catch (_: Exception) {
                // Guard against ForegroundServiceStartNotAllowedException / SecurityException
            }
        }
    }

    /**
     * Disconnects the controller, cancels any playback notification, and asks
     * OnyxMediaPlaybackService to release its MediaSession and stopSelf() cleanly
     * WITHOUT releasing ExoPlayer (PlayerEngineManager retains ownership).
     *
     * When [keepForegroundSession] is true and a non-idle video is still loaded (e.g., returning
     * from Background Audio to the active foreground player), seamlessly hands the single
     * MediaSession back to the lightweight in-process foreground session. Otherwise releases
     * the foreground session too so other media apps regain earbud control immediately.
     */
    fun stopSessionService(
        context: Context,
        owner: Any? = null,
        clearActivePlayer: Boolean = false,
        keepForegroundSession: Boolean = false
    ) {
        val appContext = context.applicationContext
        val futureToRelease: ListenableFuture<MediaController>?
        val serviceToStop: OnyxMediaPlaybackService?
        val wasRequested: Boolean
        val playerForForeground: ExoPlayer?
        synchronized(lock) {
            if (owner != null) {
                val currentOwner = activeOwnerRef?.get()
                if (currentOwner != null && currentOwner !== owner) {
                    return
                }
            }
            wasRequested = isServiceSessionRequested
            isServiceSessionRequested = false
            futureToRelease = controllerFutureRef
            controllerFutureRef = null
            serviceToStop = attachedServiceRef?.get()
            if (clearActivePlayer) {
                activePlayerRef = null
                activeOwnerRef = null
                isVaultPlaybackActive = false
                isExternalPlayerSession = false
                skipNextHandler = null
                skipPreviousHandler = null
                hasNextProvider = null
                hasPreviousProvider = null
            }
            playerForForeground = if (!clearActivePlayer && keepForegroundSession) activePlayerRef else null
        }
        runOnMain {
            futureToRelease?.let { future ->
                try {
                    MediaController.releaseFuture(future)
                } catch (_: Exception) {
                }
            }
            if (serviceToStop != null) {
                serviceToStop.stopAndReleaseSessionOnly()
            }
            if (wasRequested || futureToRelease != null || serviceToStop != null) {
                try {
                    appContext.stopService(
                        Intent(
                            appContext,
                            OnyxMediaPlaybackService::class.java
                        )
                    )
                } catch (_: Exception) {
                }
                try {
                    NotificationManagerCompat.from(appContext)
                        .cancel(DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID)
                } catch (_: Exception) {
                }
                try {
                    appContext.getSystemService(NotificationManager::class.java)
                        ?.cancel(DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID)
                } catch (_: Exception) {
                }
            }
            if (playerForForeground != null &&
                activePlayerRef === playerForForeground &&
                !isSessionAllowedNow() &&
                playerForForeground.mediaItemCount > 0 &&
                playerForForeground.playbackState != Player.STATE_IDLE
            ) {
                attachOrUpdateForegroundSessionInternal(
                    player = playerForForeground,
                    contextForCreate = appContext
                )
            } else {
                releaseForegroundSessionInternal()
            }
        }
    }

    private const val FOREGROUND_SESSION_ACTIVITY_REQUEST_CODE = 4092

    fun hasNextItem(): Boolean {
        return try {
            hasNextProvider?.invoke() == true
        } catch (_: Exception) {
            false
        }
    }

    fun hasPreviousItem(): Boolean {
        return try {
            hasPreviousProvider?.invoke() == true
        } catch (_: Exception) {
            false
        }
    }

    fun skipToNext() {
        runOnMain {
            try {
                skipNextHandler?.invoke()
            } catch (_: Exception) {
            }
        }
    }

    fun skipToPrevious() {
        runOnMain {
            try {
                skipPreviousHandler?.invoke()
            } catch (_: Exception) {
            }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}

/**
 * Wraps the active ExoPlayer for MediaSession so lockscreen and Bluetooth Next/Previous buttons
 * dispatch straight into PlayerEngineManager's folder/playlist queue while preserving full direct
 * ExoPlayer state sync (play/pause, seek, metadata, playback speed, buffering).
 */
@OptIn(UnstableApi::class)
internal class OnyxSessionForwardingPlayer(
    val wrappedExoPlayer: ExoPlayer
) : ForwardingPlayer(wrappedExoPlayer) {

    override fun play() {
        if (wrappedExoPlayer.isScrubbingModeEnabled) {
            wrappedExoPlayer.setScrubbingModeEnabled(false)
        }
        if (wrappedExoPlayer.playbackState == Player.STATE_IDLE) {
            wrappedExoPlayer.prepare()
        } else if (wrappedExoPlayer.playbackState == Player.STATE_ENDED) {
            wrappedExoPlayer.seekTo(0L)
        }
        super.play()
    }

    override fun getAvailableCommands(): Player.Commands {
        val base = super.getAvailableCommands()
        val builder = base.buildUpon()
        if (OnyxMediaSessionBridge.hasNextItem()) {
            builder.add(Player.COMMAND_SEEK_TO_NEXT)
            builder.add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        }
        if (OnyxMediaSessionBridge.hasPreviousItem()) {
            builder.add(Player.COMMAND_SEEK_TO_PREVIOUS)
            builder.add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
        }
        return builder.build()
    }

    override fun isCommandAvailable(command: Int): Boolean {
        return when (command) {
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> OnyxMediaSessionBridge.hasNextItem() || super.isCommandAvailable(command)
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> OnyxMediaSessionBridge.hasPreviousItem() || super.isCommandAvailable(command)
            else -> super.isCommandAvailable(command)
        }
    }

    override fun hasNextMediaItem(): Boolean {
        return OnyxMediaSessionBridge.hasNextItem() || super.hasNextMediaItem()
    }

    override fun hasPreviousMediaItem(): Boolean {
        return OnyxMediaSessionBridge.hasPreviousItem() || super.hasPreviousMediaItem()
    }

    override fun seekToNext() {
        if (OnyxMediaSessionBridge.hasNextItem()) {
            OnyxMediaSessionBridge.skipToNext()
        } else {
            super.seekToNext()
        }
    }

    override fun seekToNextMediaItem() {
        if (OnyxMediaSessionBridge.hasNextItem()) {
            OnyxMediaSessionBridge.skipToNext()
        } else {
            super.seekToNextMediaItem()
        }
    }

    override fun seekToPrevious() {
        if (OnyxMediaSessionBridge.hasPreviousItem()) {
            OnyxMediaSessionBridge.skipToPrevious()
        } else {
            super.seekToPrevious()
        }
    }

    override fun seekToPreviousMediaItem() {
        if (OnyxMediaSessionBridge.hasPreviousItem()) {
            OnyxMediaSessionBridge.skipToPrevious()
        } else {
            super.seekToPreviousMediaItem()
        }
    }
}
