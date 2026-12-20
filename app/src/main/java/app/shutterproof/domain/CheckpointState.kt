package app.shutterproof.domain

import app.shutterproof.data.Checkpoint
import app.shutterproof.data.Proof

/** A checkpoint together with its latest proof, if any. */
data class CheckpointState(val checkpoint: Checkpoint, val proof: Proof?) {

    /**
     * True only for a proof that has not expired. Screens and widgets must use this rather
     * than rely on deletion, because the cleanup can run a little late.
     */
    fun isCurrent(nowMillis: Long): Boolean =
        proof != null && (proof.expiresAt == null || nowMillis < proof.expiresAt)

    fun currentProof(nowMillis: Long): Proof? = proof?.takeIf { isCurrent(nowMillis) }

    /** When this checkpoint was last checked, even after its photo has been deleted. */
    val lastCheckedAt: Long? get() = proof?.takenAt ?: checkpoint.lastCheckedAt
}

data class RoutineSummary(val total: Int, val checked: Int) {
    val allChecked: Boolean get() = total > 0 && checked == total
}

fun List<CheckpointState>.routineSummary(nowMillis: Long): RoutineSummary {
    val routine = filter { it.checkpoint.inRoutine }
    return RoutineSummary(total = routine.size, checked = routine.count { it.isCurrent(nowMillis) })
}
