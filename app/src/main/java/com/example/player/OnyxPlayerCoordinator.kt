package com.example.player

import android.app.Activity
import android.os.Handler
import android.os.Looper
import java.lang.ref.WeakReference

/**
 * Coordinates hardware MediaCodec / ExoPlayer ownership between MainActivity (in Recents)
 * and ExternalPlayerActivity (cold-start ACTION_VIEW player) so two Activities never contend
 * for a 4K hardware video decoder or stack duplicate external player windows.
 */
object OnyxPlayerCoordinator {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()

    private var activePlayerOwnerRef: WeakReference<Any>? = null
    private var activeReleaseAction: (() -> Unit)? = null
    private var activeExternalActivityRef: WeakReference<Activity>? = null
    private var activeMainActivityRef: WeakReference<Activity>? = null
    @Volatile
    var activeMainActivityTaskId: Int = -1
        private set

    fun registerMainActivity(activity: Activity) {
        synchronized(lock) {
            activeMainActivityRef = WeakReference(activity)
            activeMainActivityTaskId = activity.taskId
        }
    }

    fun unregisterMainActivity(activity: Activity) {
        synchronized(lock) {
            if (activeMainActivityRef?.get() === activity) {
                activeMainActivityRef = null
                activeMainActivityTaskId = -1
            }
        }
    }

    fun isMainActivityAliveInTask(taskId: Int): Boolean {
        synchronized(lock) {
            if (taskId == -1 || activeMainActivityTaskId != taskId) return false
            val mainActivity = activeMainActivityRef?.get() ?: return false
            return !mainActivity.isFinishing && !mainActivity.isDestroyed
        }
    }

    fun registerActivePlayer(owner: Any? = null, releaseAction: () -> Unit) {
        synchronized(lock) {
            activePlayerOwnerRef = owner?.let { WeakReference(it) }
            activeReleaseAction = releaseAction
        }
    }

    fun unregisterActivePlayer(owner: Any) {
        synchronized(lock) {
            if (activePlayerOwnerRef?.get() === owner) {
                activePlayerOwnerRef = null
                activeReleaseAction = null
            }
        }
    }

    /**
     * Safely invokes any previously registered release lambda on the Main thread so a backgrounded
     * 4K MediaCodec handle (e.g. from MainActivity in Recents) is freed immediately before
     * ExternalPlayerActivity prepares its video.
     */
    fun releaseActivePlayer() {
        OnyxPipSessionHolder.closeActivePip(suppressDismissCallback = true)
        val action: (() -> Unit)?
        synchronized(lock) {
            action = activeReleaseAction
            activeReleaseAction = null
            activePlayerOwnerRef = null
        }
        if (action == null) return
        val runSafely = {
            try {
                action.invoke()
            } catch (_: Exception) {
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runSafely()
        } else {
            mainHandler.post(runSafely)
        }
    }

    /**
     * Finishes any stale previous ExternalPlayerActivity instance before tracking the new one
     * so stacked external player windows never pile up.
     */
    fun registerExternalActivity(activity: Activity) {
        val previous: Activity?
        synchronized(lock) {
            previous = activeExternalActivityRef?.get()
            activeExternalActivityRef = WeakReference(activity)
        }
        if (previous != null && previous !== activity && !previous.isFinishing && !previous.isDestroyed) {
            val finishPrev = {
                try {
                    if (!previous.isFinishing && !previous.isDestroyed) {
                        previous.finish()
                    }
                } catch (_: Exception) {
                }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                finishPrev()
            } else {
                mainHandler.post(finishPrev)
            }
        }
    }

    fun unregisterExternalActivity(activity: Activity) {
        synchronized(lock) {
            if (activeExternalActivityRef?.get() === activity) {
                activeExternalActivityRef = null
            }
        }
    }
}
