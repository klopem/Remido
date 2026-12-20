package app.shutterproof.housekeeping

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.shutterproof.AppContainer
import app.shutterproof.container
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Fired by [ExpiryAlarm] when a proof expires. */
class ExpiryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runAsync(context) { it.housekeeping.runCleanup(forceRefresh = true) }
    }
}

/** Re-arms deletion after a reboot or an app update, and follows clock and time-zone changes. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED ->
                runAsync(context) { it.housekeeping.runCleanup(forceRefresh = true) }

            Intent.ACTION_MY_PACKAGE_REPLACED -> runAsync(context) {
                it.housekeeping.runCleanup()
                it.housekeeping.refresh(checkpointsChanged = true)
            }

            // "Until the day ends" means the local day, so expiry times move with the zone.
            Intent.ACTION_TIMEZONE_CHANGED -> runAsync(context) {
                it.repository.recomputeExpiries()
                it.housekeeping.runCleanup(forceRefresh = true)
            }
        }
    }
}

/** Runs [block] off the main thread and keeps the process alive until it finishes. */
private fun BroadcastReceiver.runAsync(context: Context, block: suspend (AppContainer) -> Unit) {
    val pending = goAsync()
    val container = context.container
    container.appScope.launch {
        try {
            block(container)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AppContainer.TAG, "Housekeeping failed", e)
        } finally {
            pending.finish()
        }
    }
}
