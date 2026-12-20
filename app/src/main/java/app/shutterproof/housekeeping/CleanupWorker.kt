package app.shutterproof.housekeeping

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.shutterproof.container

/** Safety net behind [ExpiryAlarm]: deletes anything overdue every few hours. */
class CleanupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        applicationContext.container.housekeeping.runCleanup()
        return Result.success()
    }

    companion object {
        const val NAME = "proof-cleanup"
    }
}
