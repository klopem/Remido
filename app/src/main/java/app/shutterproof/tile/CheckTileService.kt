package app.shutterproof.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import app.shutterproof.AppContainer
import app.shutterproof.R
import app.shutterproof.capture.CaptureActivity
import app.shutterproof.container
import app.shutterproof.domain.RoutineSummary
import app.shutterproof.domain.routineSummary
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** "Leaving check" Quick Settings tile: shows routine progress and starts the routine. */
class CheckTileService : TileService() {
    private val scope = MainScope()
    private var listening: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        listening?.cancel()
        listening = scope.launch {
            container.repository.states.collect { states ->
                render(states.routineSummary(System.currentTimeMillis()))
            }
        }
    }

    override fun onStopListening() {
        listening?.cancel()
        listening = null
        super.onStopListening()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { openRoutine() } else openRoutine()
    }

    private fun render(summary: RoutineSummary) {
        val tile = qsTile ?: return
        val subtitle = when {
            summary.total == 0 -> getString(R.string.tile_subtitle_setup)
            summary.allChecked -> getString(R.string.tile_subtitle_all)
            else -> resources.getQuantityString(R.plurals.progress_checked, summary.total, summary.checked, summary.total)
        }
        tile.label = getString(R.string.tile_label)
        tile.state = if (summary.allChecked) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = subtitle
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) tile.stateDescription = subtitle
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openRoutine() {
        val intent = CaptureActivity.routineIntent(this).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}

object QuickTile {
    private fun component(context: Context) = ComponentName(context, CheckTileService::class.java)

    /** Asks the system to refresh the tile if the user has added it. */
    fun requestUpdate(context: Context) {
        try {
            TileService.requestListeningState(context, component(context))
        } catch (e: RuntimeException) {
            Log.w(AppContainer.TAG, "Could not refresh the tile", e)
        }
    }

    fun canRequestAdd(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** Shows the system prompt to add the tile (Android 13 and later). */
    fun requestAdd(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val statusBar = context.getSystemService(StatusBarManager::class.java) ?: return
        statusBar.requestAddTileService(
            component(context),
            context.getString(R.string.tile_label),
            Icon.createWithResource(context, R.drawable.ic_tile),
            context.mainExecutor,
        ) { }
    }
}
