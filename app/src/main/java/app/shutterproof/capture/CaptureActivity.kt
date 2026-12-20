package app.shutterproof.capture

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.shutterproof.MainActivity
import app.shutterproof.shortcuts.Shortcuts
import app.shutterproof.ui.AppViewModels
import app.shutterproof.ui.theme.ShutterproofTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

/**
 * The camera screen opened by widgets, the Quick Settings tile and shortcuts: either one
 * checkpoint or the whole Leaving routine. It runs in its own task, so closing it returns
 * you to wherever you started.
 */
class CaptureActivity : ComponentActivity() {
    private val viewModel: CaptureViewModel by viewModels { AppViewModels.Factory }
    private val volumeShutter = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    @Volatile
    private var volumeShutterEnabled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Keep proof photos out of the Recents screenshot.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        // After a configuration change the view model keeps its session and ignores this.
        viewModel.start(CaptureRequest.from(intent))
        if (savedInstanceState == null) reportShortcutUse(intent)

        setContent {
            ShutterproofTheme(darkTheme = true) {
                CaptureScreen(
                    viewModel = viewModel,
                    volumeShutter = volumeShutter,
                    onVolumeShutterEnabled = { volumeShutterEnabled = it },
                    onClose = ::finish,
                    onOpenApp = {
                        startActivity(
                            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                        finish()
                    },
                )
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.finishRequests.collect { finish() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.start(CaptureRequest.from(intent), restart = true)
        reportShortcutUse(intent)
    }

    private fun reportShortcutUse(intent: Intent?) {
        when (val request = CaptureRequest.from(intent)) {
            is CaptureRequest.Single -> Shortcuts.reportUsed(this, request.checkpointId)
            CaptureRequest.Routine -> Shortcuts.reportUsed(this, null)
            null -> Unit
        }
    }

    // The volume keys work as a shutter, like in the system camera.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (isVolumeKey(keyCode) && volumeShutterEnabled) {
            if (event.repeatCount == 0) volumeShutter.tryEmit(Unit)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (isVolumeKey(keyCode) && volumeShutterEnabled) return true
        return super.onKeyUp(keyCode, event)
    }

    private fun isVolumeKey(keyCode: Int) =
        keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN

    companion object {
        const val ACTION_CHECK = "app.shutterproof.action.CHECK"
        const val ACTION_ROUTINE = "app.shutterproof.action.ROUTINE"
        const val EXTRA_CHECKPOINT_ID = "checkpoint_id"

        // Each intent gets its own data URI so widget PendingIntents never overwrite each other.
        fun checkIntent(context: Context, checkpointId: Long): Intent =
            Intent(context, CaptureActivity::class.java)
                .setAction(ACTION_CHECK)
                .setData("shutterproof://check/$checkpointId".toUri())
                .putExtra(EXTRA_CHECKPOINT_ID, checkpointId)

        fun routineIntent(context: Context): Intent =
            Intent(context, CaptureActivity::class.java)
                .setAction(ACTION_ROUTINE)
                .setData("shutterproof://routine".toUri())
    }
}

sealed interface CaptureRequest {
    data class Single(val checkpointId: Long) : CaptureRequest
    data object Routine : CaptureRequest

    companion object {
        fun from(intent: Intent?): CaptureRequest? = when (intent?.action) {
            CaptureActivity.ACTION_ROUTINE -> Routine
            CaptureActivity.ACTION_CHECK -> {
                val id = intent.getLongExtra(CaptureActivity.EXTRA_CHECKPOINT_ID, -1L)
                    .takeIf { it > 0 }
                    ?: intent.data?.lastPathSegment?.toLongOrNull()
                id?.let(::Single)
            }
            else -> null
        }
    }
}
