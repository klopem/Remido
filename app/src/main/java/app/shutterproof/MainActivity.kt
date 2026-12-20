package app.shutterproof

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shutterproof.ui.AppNavigation
import app.shutterproof.ui.AppViewModel
import app.shutterproof.ui.AppViewModels
import app.shutterproof.ui.theme.ShutterproofTheme
import app.shutterproof.ui.theme.isDark
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels { AppViewModels.Factory }

    /** A checkpoint whose proof a widget asked to show. */
    private val proofToShow = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Keep proof photos out of the Recents screenshot.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val loaded = settings ?: return@setContent
            val dark = loaded.theme.isDark()
            // Match the system bar icons to the app's own light or dark choice.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose {}
            }
            ShutterproofTheme(darkTheme = dark) {
                AppNavigation(
                    viewModel = viewModel,
                    startWithOnboarding = !loaded.onboardingDone,
                    proofToShow = proofToShow,
                    onProofShown = { proofToShow.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == ACTION_VIEW_PROOF) {
            proofToShow.value = intent.getLongExtra(EXTRA_CHECKPOINT_ID, -1L).takeIf { it > 0 }
        }
    }

    companion object {
        private const val ACTION_VIEW_PROOF = "app.shutterproof.action.VIEW_PROOF"
        private const val EXTRA_CHECKPOINT_ID = "checkpoint_id"
        private val LIGHT_SCRIM = android.graphics.Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
        private val DARK_SCRIM = android.graphics.Color.argb(0x80, 0x1B, 0x1B, 0x1B)

        /** Opens the proof viewer for a checkpoint (used by the status widget). */
        fun viewerIntent(context: Context, checkpointId: Long): Intent =
            Intent(context, MainActivity::class.java)
                .setAction(ACTION_VIEW_PROOF)
                .setData("shutterproof://proof/$checkpointId".toUri())
                .putExtra(EXTRA_CHECKPOINT_ID, checkpointId)
    }
}
