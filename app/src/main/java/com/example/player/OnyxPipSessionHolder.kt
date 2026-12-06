package com.example.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.example.MainActivity
import java.lang.ref.WeakReference

/**
 * Shared in-memory handoff controller connecting MainActivity's live PlayerEngineManager
 * to the dedicated OnyxPipActivity (separate .pip taskAffinity) so System PiP can float
 * cleanly above Onyx's Homepage and stay in PiP when reopening Onyx from the launcher.
 */
object OnyxPipSessionHolder {

    data class Session(
        val playerEngine: PlayerEngineManager,
        val isVaultVideo: () -> Boolean,
        val onEnteredPip: () -> Unit,
        val onExpandToFullscreen: () -> Unit,
        val onPipFailedRestoreFullscreen: () -> Unit,
        val onDismissed: () -> Unit,
        val onPlayPause: () -> Unit,
        val onPrevious: () -> Unit,
        val onNext: () -> Unit
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()

    @Volatile
    private var activeSession: Session? = null

    @Volatile
    var isPipSessionActive: Boolean = false
        private set

    private var activePipActivityRef: WeakReference<Activity>? = null
    private var closePipActivityAction: ((suppressDismiss: Boolean) -> Unit)? = null

    fun beginSession(session: Session) {
        synchronized(lock) {
            activeSession = session
            isPipSessionActive = true
        }
    }

    fun currentSession(): Session? = activeSession

    fun hasActiveSession(): Boolean = isPipSessionActive && activeSession != null

    fun isVaultVideo(): Boolean {
        val session = activeSession ?: return false
        return try {
            session.isVaultVideo()
        } catch (_: Exception) {
            true
        }
    }

    fun registerPipActivity(
        activity: Activity,
        detachAndCloseAction: (suppressDismiss: Boolean) -> Unit
    ) {
        synchronized(lock) {
            activePipActivityRef = WeakReference(activity)
            closePipActivityAction = detachAndCloseAction
        }
    }

    fun unregisterPipActivity(activity: Activity) {
        synchronized(lock) {
            if (activePipActivityRef?.get() === activity) {
                activePipActivityRef = null
                closePipActivityAction = null
            }
        }
    }

    fun notifyEnteredPip() {
        val session = activeSession ?: return
        runOnMain {
            try {
                session.onEnteredPip()
            } catch (_: Exception) {
            }
        }
    }

    fun notifyExpandedToFullscreen(context: Context) {
        val session: Session?
        synchronized(lock) {
            session = activeSession
            activeSession = null
            isPipSessionActive = false
        }
        val appContext = context.applicationContext
        runOnMain {
            try {
                session?.onExpandToFullscreen()
            } catch (_: Exception) {
            }
            try {
                val reopenIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    putExtra(MainActivity.EXTRA_RESTORE_FROM_PIP, true)
                }
                appContext.startActivity(reopenIntent)
            } catch (_: Exception) {
            }
        }
    }

    fun notifyPipFailedRestoreFullscreen(context: Context) {
        val session: Session?
        synchronized(lock) {
            session = activeSession
            activeSession = null
            isPipSessionActive = false
        }
        val appContext = context.applicationContext
        runOnMain {
            try {
                session?.onPipFailedRestoreFullscreen()
            } catch (_: Exception) {
            }
            try {
                val reopenIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    putExtra(MainActivity.EXTRA_RESTORE_FROM_PIP, true)
                }
                appContext.startActivity(reopenIntent)
            } catch (_: Exception) {
            }
        }
    }

    fun notifyDismissed() {
        val session: Session?
        synchronized(lock) {
            session = activeSession
            activeSession = null
            isPipSessionActive = false
        }
        if (session == null) return
        runOnMain {
            try {
                session.onDismissed()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Cleanly closes any active OnyxPipActivity (detaching its PlayerView without pausing ExoPlayer
     * when suppressDismissCallback = true) — e.g. when the user taps a new video on Onyx Homepage
     * or opens an external video while System PiP is playing.
     */
    fun closeActivePip(suppressDismissCallback: Boolean = true) {
        val closeAction: ((Boolean) -> Unit)?
        synchronized(lock) {
            closeAction = closePipActivityAction
            activePipActivityRef = null
            closePipActivityAction = null
            activeSession = null
            isPipSessionActive = false
        }
        if (closeAction == null) return
        runOnMain {
            try {
                closeAction.invoke(suppressDismissCallback)
            } catch (_: Exception) {
            }
        }
    }

    fun dispatchPlayPause() {
        val session = activeSession ?: return
        runOnMain {
            try {
                session.onPlayPause()
            } catch (_: Exception) {
            }
        }
    }

    fun dispatchPrevious() {
        val session = activeSession ?: return
        runOnMain {
            try {
                session.onPrevious()
            } catch (_: Exception) {
            }
        }
    }

    fun dispatchNext() {
        val session = activeSession ?: return
        runOnMain {
            try {
                session.onNext()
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
