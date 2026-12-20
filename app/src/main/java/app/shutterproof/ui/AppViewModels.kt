package app.shutterproof.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.shutterproof.AppContainer
import app.shutterproof.ShutterproofApp
import app.shutterproof.capture.CaptureViewModel
import app.shutterproof.data.Checkpoint
import app.shutterproof.data.PhotoStore
import app.shutterproof.data.Settings
import app.shutterproof.data.ThemeMode
import app.shutterproof.domain.CheckpointState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

object AppViewModels {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer { AppViewModel(container()) }
        initializer { CaptureViewModel(container().repository, container().appScope) }
    }

    private fun CreationExtras.container(): AppContainer =
        (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ShutterproofApp).container
}

/** State and actions for the main app screens. */
class AppViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.repository
    val photos: PhotoStore = container.photos

    /** Null until loaded, so the first frame already has the right theme and start screen. */
    val settings: StateFlow<Settings?> =
        container.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Null until loaded. */
    val states: StateFlow<List<CheckpointState>?> =
        repository.states.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun clearProof(checkpointId: Long) = write { repository.clearProof(checkpointId) }
    fun move(checkpointId: Long, offset: Int) = write { repository.move(checkpointId, offset) }
    fun saveCheckpoint(checkpoint: Checkpoint) = write { repository.saveCheckpoint(checkpoint) }
    fun deleteCheckpoint(checkpointId: Long) = write { repository.deleteCheckpoint(checkpointId) }
    fun addCheckpoints(checkpoints: List<Checkpoint>) = write { repository.addCheckpoints(checkpoints) }
    fun deleteAllProofs() = write { repository.deleteAllProofs() }
    fun finishOnboarding() = write { container.settings.setOnboardingDone() }
    fun setTheme(mode: ThemeMode) = write { container.settings.setTheme(mode) }

    fun setDayStartHour(hour: Int) = write {
        container.settings.setDayStartHour(hour)
        repository.recomputeExpiries()
    }

    // Writes run in the app scope so they finish even if the screen closes straight away.
    private fun write(block: suspend () -> Unit) {
        container.appScope.launch { block() }
    }
}
