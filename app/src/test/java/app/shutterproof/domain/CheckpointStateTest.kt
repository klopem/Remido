package app.shutterproof.domain

import app.shutterproof.data.Checkpoint
import app.shutterproof.data.Proof
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckpointStateTest {
    private fun checkpoint(id: Long, inRoutine: Boolean = true, lastCheckedAt: Long? = null) = Checkpoint(
        id = id,
        name = "Stove",
        emoji = "🔥",
        statement = "Stove is OFF",
        inRoutine = inRoutine,
        lastCheckedAt = lastCheckedAt,
    )

    private fun proof(checkpointId: Long, takenAt: Long = 1_000, expiresAt: Long? = 5_000) = Proof(
        id = checkpointId,
        checkpointId = checkpointId,
        takenAt = takenAt,
        photo = null,
        expiresAt = expiresAt,
    )

    @Test
    fun withoutProofNothingIsCurrent() {
        val state = CheckpointState(checkpoint(1), proof = null)
        assertFalse(state.isCurrent(2_000))
        assertNull(state.currentProof(2_000))
    }

    @Test
    fun proofIsCurrentUntilTheMomentItExpires() {
        val state = CheckpointState(checkpoint(1), proof(1))
        assertTrue(state.isCurrent(4_999))
        assertFalse(state.isCurrent(5_000))
        assertNull(state.currentProof(5_000))
    }

    @Test
    fun proofKeptUntilClearedStaysCurrent() {
        val state = CheckpointState(checkpoint(1), proof(1, expiresAt = null))
        assertTrue(state.isCurrent(Long.MAX_VALUE))
    }

    @Test
    fun lastCheckedSurvivesTheProof() {
        assertEquals(900L, CheckpointState(checkpoint(1, lastCheckedAt = 900), proof = null).lastCheckedAt)
        assertEquals(1_000L, CheckpointState(checkpoint(1, lastCheckedAt = 900), proof(1)).lastCheckedAt)
        assertNull(CheckpointState(checkpoint(1), proof = null).lastCheckedAt)
    }

    @Test
    fun routineSummaryCountsOnlyRoutineCheckpointsWithCurrentProofs() {
        val states = listOf(
            CheckpointState(checkpoint(1), proof(1)),
            CheckpointState(checkpoint(2), proof = null),
            CheckpointState(checkpoint(3, inRoutine = false), proof(3)),
            CheckpointState(checkpoint(4), proof(4, expiresAt = 1_500)),
        )
        val summary = states.routineSummary(nowMillis = 2_000)
        assertEquals(RoutineSummary(total = 3, checked = 1), summary)
        assertFalse(summary.allChecked)
    }

    @Test
    fun allCheckedNeedsAtLeastOneCheckpoint() {
        assertFalse(emptyList<CheckpointState>().routineSummary(0).allChecked)
        assertTrue(listOf(CheckpointState(checkpoint(1), proof(1))).routineSummary(2_000).allChecked)
    }
}
