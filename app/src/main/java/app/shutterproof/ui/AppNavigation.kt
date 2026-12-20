package app.shutterproof.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.shutterproof.capture.CaptureActivity
import app.shutterproof.data.Checkpoint
import app.shutterproof.data.Settings
import app.shutterproof.ui.board.BoardScreen
import app.shutterproof.ui.common.rememberNow
import app.shutterproof.ui.manage.EditorScreen
import app.shutterproof.ui.manage.ManageScreen
import app.shutterproof.ui.onboarding.OnboardingScreen
import app.shutterproof.ui.settings.SettingsScreen
import app.shutterproof.ui.viewer.ViewerScreen
import kotlinx.coroutines.flow.StateFlow

private object Routes {
    const val ONBOARDING = "onboarding"
    const val BOARD = "board"
    const val VIEWER = "viewer/{checkpointId}"
    const val MANAGE = "manage"
    const val EDITOR = "editor?checkpointId={checkpointId}"
    const val SETTINGS = "settings"

    fun viewer(checkpointId: Long) = "viewer/$checkpointId"
    fun editor(checkpointId: Long?) = if (checkpointId == null) "editor" else "editor?checkpointId=$checkpointId"
}

private const val ARG_CHECKPOINT_ID = "checkpointId"

@Composable
fun AppNavigation(
    viewModel: AppViewModel,
    startWithOnboarding: Boolean,
    proofToShow: StateFlow<Long?>,
    onProofShown: () -> Unit,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val states by viewModel.states.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val requestedProof by proofToShow.collectAsStateWithLifecycle()
    val now = rememberNow()
    // Fixed for the lifetime of the graph; finishing onboarding navigates away instead.
    val startDestination = remember { if (startWithOnboarding) Routes.ONBOARDING else Routes.BOARD }

    LaunchedEffect(requestedProof) {
        val id = requestedProof ?: return@LaunchedEffect
        if (settings?.onboardingDone == true) {
            navController.navigate(Routes.viewer(id)) { launchSingleTop = true }
        }
        onProofShown()
    }

    val openCapture: (Long) -> Unit = { id -> context.startActivity(CaptureActivity.checkIntent(context, id)) }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onAddCheckpoints = viewModel::addCheckpoints,
                onFinish = {
                    viewModel.finishOnboarding()
                    navController.navigate(Routes.BOARD) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.BOARD) {
            BoardScreen(
                states = states,
                now = now,
                photos = viewModel.photos,
                onOpenProof = { navController.navigate(Routes.viewer(it)) },
                onCheck = openCapture,
                onLeaving = { context.startActivity(CaptureActivity.routineIntent(context)) },
                onManage = { navController.navigate(Routes.MANAGE) },
                onSettings = { navController.navigate(Routes.SETTINGS) },
                onAddCheckpoint = { navController.navigate(Routes.editor(null)) },
            )
        }

        composable(
            Routes.VIEWER,
            arguments = listOf(navArgument(ARG_CHECKPOINT_ID) { type = NavType.LongType }),
        ) { entry ->
            ViewerScreen(
                states = states,
                now = now,
                initialCheckpointId = entry.arguments?.getLong(ARG_CHECKPOINT_ID) ?: -1L,
                photos = viewModel.photos,
                onBack = dropUnlessResumed { navController.popBackStack() },
                onCheck = openCapture,
                onClear = viewModel::clearProof,
            )
        }

        composable(Routes.MANAGE) {
            ManageScreen(
                checkpoints = states?.map { it.checkpoint },
                onBack = dropUnlessResumed { navController.popBackStack() },
                onEdit = { navController.navigate(Routes.editor(it)) },
                onAdd = { navController.navigate(Routes.editor(null)) },
                onMove = viewModel::move,
            )
        }

        composable(
            Routes.EDITOR,
            arguments = listOf(
                navArgument(ARG_CHECKPOINT_ID) {
                    type = NavType.LongType
                    defaultValue = -1L
                },
            ),
        ) { entry ->
            val checkpointId = entry.arguments?.getLong(ARG_CHECKPOINT_ID) ?: -1L
            val list = states
            if (checkpointId <= 0) {
                EditorScreen(
                    existing = null,
                    onBack = dropUnlessResumed { navController.popBackStack() },
                    onSave = viewModel::saveCheckpoint,
                    onDelete = {},
                )
            } else {
                val found = list?.firstOrNull { it.checkpoint.id == checkpointId }?.checkpoint
                // Keeps the form on screen while it animates away after a delete.
                var lastFound by remember { mutableStateOf<Checkpoint?>(null) }
                LaunchedEffect(found) { if (found != null) lastFound = found }
                val existing = found ?: lastFound
                if (existing != null) {
                    EditorScreen(
                        existing = existing,
                        onBack = dropUnlessResumed { navController.popBackStack() },
                        onSave = viewModel::saveCheckpoint,
                        onDelete = viewModel::deleteCheckpoint,
                    )
                }
            }
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                settings = settings ?: Settings(),
                onBack = dropUnlessResumed { navController.popBackStack() },
                onDayStartHour = viewModel::setDayStartHour,
                onTheme = viewModel::setTheme,
                onDeleteAllProofs = viewModel::deleteAllProofs,
            )
        }
    }
}
