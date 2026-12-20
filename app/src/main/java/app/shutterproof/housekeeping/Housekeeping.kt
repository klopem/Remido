package app.shutterproof.housekeeping

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.shutterproof.data.CheckRepository
import app.shutterproof.shortcuts.Shortcuts
import app.shutterproof.tile.QuickTile
import app.shutterproof.widget.Widgets
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

/**
 * Keeps everything outside the app's own screens in step with the data: the deletion
 * alarm, home-screen widgets, the Quick Settings tile and launcher shortcuts.
 */
class Housekeeping(
    private val context: Context,
    private val repository: () -> CheckRepository,
) {
    // Serializes refreshes so the alarm always ends up set for the latest next expiry.
    private val mutex = Mutex()

    /** Called after every data change. */
    suspend fun refresh(checkpointsChanged: Boolean) {
        mutex.withLock {
            val repository = repository()
            ExpiryAlarm.schedule(context, repository.nextExpiry())
            Widgets.updateAll(context)
            QuickTile.requestUpdate(context)
            if (checkpointsChanged) Shortcuts.publish(context, repository.allCheckpoints())
        }
    }

    /**
     * Deletes expired proofs and stray photo files, then re-arms the alarm. Widgets are only
     * redrawn if something was deleted, or when [forceRefresh] is set (after a reboot or a
     * clock change).
     */
    suspend fun runCleanup(forceRefresh: Boolean = false) {
        val repository = repository()
        val deleted = repository.purgeExpired()
        repository.deleteUnreferencedPhotos()
        if (deleted > 0 || forceRefresh) {
            refresh(checkpointsChanged = false)
        } else {
            mutex.withLock { ExpiryAlarm.schedule(context, repository.nextExpiry()) }
        }
    }

    /** A periodic cleanup in case an alarm is ever missed. */
    fun ensureSafetyNetScheduled() {
        val request = PeriodicWorkRequestBuilder<CleanupWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(CleanupWorker.NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
