package app.shutterproof.shortcuts

import android.content.Context
import android.util.Log
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import app.shutterproof.AppContainer
import app.shutterproof.R
import app.shutterproof.capture.CaptureActivity
import app.shutterproof.data.Checkpoint

/**
 * Launcher shortcuts (long-press the app icon): the Leaving routine plus the first few
 * checkpoints. Published only when checkpoints change, because background updates are
 * rate-limited.
 */
object Shortcuts {
    private const val ROUTINE_ID = "routine"
    private const val MAX_SHOWN = 4

    private fun checkId(checkpointId: Long) = "check_$checkpointId"

    /** Tells the launcher a shortcut's action was used: a checkpoint, or the routine if null. */
    fun reportUsed(context: Context, checkpointId: Long?) {
        try {
            ShortcutManagerCompat.reportShortcutUsed(context, checkpointId?.let(::checkId) ?: ROUTINE_ID)
        } catch (e: RuntimeException) {
            Log.w(AppContainer.TAG, "Could not report shortcut use", e)
        }
    }

    fun publish(context: Context, checkpoints: List<Checkpoint>) {
        try {
            val routine = ShortcutInfoCompat.Builder(context, ROUTINE_ID)
                .setShortLabel(context.getString(R.string.shortcut_routine_short))
                .setLongLabel(context.getString(R.string.shortcut_routine_long))
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_routine))
                .setIntent(CaptureActivity.routineIntent(context))
                .setRank(0)
                .build()
            val checks = checkpoints.mapIndexed { index, checkpoint ->
                ShortcutInfoCompat.Builder(context, checkId(checkpoint.id))
                    .setShortLabel(checkpoint.name)
                    .setLongLabel(context.getString(R.string.shortcut_check_long, checkpoint.name))
                    .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_camera))
                    .setIntent(CaptureActivity.checkIntent(context, checkpoint.id))
                    .setRank(index + 1)
                    .build()
            }

            val dynamic = (if (checkpoints.any { it.inRoutine }) listOf(routine) else emptyList()) + checks
            val limit = minOf(MAX_SHOWN, ShortcutManagerCompat.getMaxShortcutCountPerActivity(context))
            val shown = dynamic.take(limit)
            ShortcutManagerCompat.setDynamicShortcuts(context, shown)

            // Shortcuts pinned to the home screen outlive the dynamic list: disable the ones
            // whose checkpoint is gone and refresh the names of the rest.
            val live = (checks + routine).associateBy { it.id }
            val shownIds = shown.mapTo(HashSet()) { it.id }
            val pinned = ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED)
            val stale = pinned.map { it.id }.filter { it !in live }
            if (stale.isNotEmpty()) {
                ShortcutManagerCompat.disableShortcuts(context, stale, context.getString(R.string.shortcut_disabled))
            }
            val pinnedToUpdate = pinned.mapNotNull { live[it.id] }.filter { it.id !in shownIds }
            if (pinnedToUpdate.isNotEmpty()) ShortcutManagerCompat.updateShortcuts(context, pinnedToUpdate)
        } catch (e: RuntimeException) {
            Log.w(AppContainer.TAG, "Could not update shortcuts", e)
        }
    }
}
