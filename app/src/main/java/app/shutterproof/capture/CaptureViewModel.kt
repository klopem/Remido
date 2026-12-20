package app.shutterproof.capture

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.shutterproof.AppContainer
import app.shutterproof.data.CheckRepository
import app.shutterproof.data.Checkpoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StepStatus(val acceptsInput: Boolean) {
    Idle(true),
    Capturing(false),
    Saving(false),
    Saved(false),
    Failed(true),
}

sealed interface CapturePhase {
    data object Loading : CapturePhase

    /** Nothing to check: the routine is empty, or the checkpoint was deleted. */
    data class Empty(val routine: Boolean) : CapturePhase

    data class Step(
        val checkpoint: Checkpoint,
        val index: Int,
        val total: Int,
        val status: StepStatus = StepStatus.Idle,
    ) : CapturePhase

    data class Done(val checked: Int, val total: Int) : CapturePhase
}

class CaptureViewModel(
    private val repository: CheckRepository,
    private val appScope: CoroutineScope,
) : ViewModel() {
    private val _phase = MutableStateFlow<CapturePhase>(CapturePhase.Loading)
    val phase: StateFlow<CapturePhase> = _phase.asStateFlow()

    private val _finishRequests = Channel<Unit>(Channel.CONFLATED)
    val finishRequests: Flow<Unit> = _finishRequests.receiveAsFlow()

    private var started = false
    private var steps: List<Checkpoint> = emptyList()
    private var checked = 0
    private var job: Job? = null

    /** Starts a capture session. Ignored after a configuration change unless [restart] is set. */
    fun start(request: CaptureRequest?, restart: Boolean = false) {
        if (started && !restart) return
        started = true
        job?.cancel()
        job = viewModelScope.launch {
            _phase.value = CapturePhase.Loading
            steps = when (request) {
                is CaptureRequest.Single -> listOfNotNull(repository.checkpoint(request.checkpointId))
                CaptureRequest.Routine -> repository.routine()
                null -> emptyList()
            }
            checked = 0
            _phase.value = if (steps.isEmpty()) {
                CapturePhase.Empty(routine = request !is CaptureRequest.Single)
            } else {
                stepAt(0)
            }
        }
    }

    /** Marks the current step busy before a photo is taken. False if it can't take one now. */
    fun beginCapture(): Boolean {
        while (true) {
            val current = _phase.value
            if (current !is CapturePhase.Step || !current.status.acceptsInput) return false
            if (_phase.compareAndSet(current, current.copy(status = StepStatus.Capturing))) return true
        }
    }

    fun onCaptureFailed() {
        _phase.update {
            if (it is CapturePhase.Step && it.status == StepStatus.Capturing) it.copy(status = StepStatus.Failed) else it
        }
    }

    fun logWithoutPhoto() {
        if (beginCapture()) onPhoto(null)
    }

    /** Saves the photo taken after [beginCapture]. Called from the camera thread. */
    fun onPhoto(photo: Bitmap?) {
        val current = _phase.value
        if (current !is CapturePhase.Step || current.status != StepStatus.Capturing) {
            photo?.recycle()
            return
        }
        _phase.value = current.copy(status = StepStatus.Saving)
        job = viewModelScope.launch {
            // The save runs in the app scope, so closing the screen can't interrupt it.
            val result = appScope.async {
                try {
                    runCatching { repository.recordProof(current.checkpoint.id, photo) }
                } finally {
                    photo?.recycle()
                }
            }.await()
            if (result.isSuccess) {
                checked++
                _phase.value = current.copy(status = StepStatus.Saved)
                delay(SAVED_FEEDBACK_MS)
                advance(current.index)
            } else {
                Log.w(AppContainer.TAG, "Saving a proof failed", result.exceptionOrNull())
                _phase.value = current.copy(status = StepStatus.Failed)
            }
        }
    }

    fun skip() {
        val current = _phase.value
        if (current !is CapturePhase.Step || !current.status.acceptsInput) return
        job = viewModelScope.launch { advance(current.index) }
    }

    private suspend fun advance(fromIndex: Int) {
        val next = fromIndex + 1
        if (next < steps.size) {
            _phase.value = stepAt(next)
            return
        }
        if (steps.size > 1) {
            _phase.value = CapturePhase.Done(checked, steps.size)
            delay(DONE_FEEDBACK_MS)
        }
        _finishRequests.trySend(Unit)
    }

    private fun stepAt(index: Int) = CapturePhase.Step(steps[index], index, steps.size)

    private companion object {
        const val SAVED_FEEDBACK_MS = 650L
        const val DONE_FEEDBACK_MS = 1_400L
    }
}
