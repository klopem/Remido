package app.shutterproof.data

import android.graphics.Bitmap
import androidx.room.withTransaction
import app.shutterproof.domain.CheckpointState
import app.shutterproof.domain.Expiry
import app.shutterproof.domain.TimeSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant

/**
 * The single place that changes checkpoints and proofs. After every change it calls
 * [onChanged] so widgets, the tile, shortcuts and the deletion alarm stay in step.
 */
class CheckRepository(
    private val db: AppDatabase,
    private val photos: PhotoStore,
    private val settings: SettingsRepository,
    private val time: TimeSource,
    private val onChanged: (checkpointsChanged: Boolean) -> Unit,
) {
    private val checkpointDao = db.checkpointDao()
    private val proofDao = db.proofDao()

    val checkpoints: Flow<List<Checkpoint>> = checkpointDao.observeAll()

    val states: Flow<List<CheckpointState>> =
        combine(checkpointDao.observeAll(), proofDao.observeAll(), ::join)

    suspend fun snapshot(): List<CheckpointState> = join(checkpointDao.getAll(), proofDao.getAll())

    suspend fun state(checkpointId: Long): CheckpointState? {
        val checkpoint = checkpointDao.get(checkpointId) ?: return null
        return CheckpointState(checkpoint, proofDao.forCheckpoint(checkpointId).maxByOrNull { it.takenAt })
    }

    suspend fun checkpoint(id: Long): Checkpoint? = checkpointDao.get(id)
    suspend fun routine(): List<Checkpoint> = checkpointDao.getRoutine()
    suspend fun allCheckpoints(): List<Checkpoint> = checkpointDao.getAll()
    suspend fun hasCheckpoints(): Boolean = checkpointDao.count() > 0
    suspend fun nextExpiry(): Long? = proofDao.nextExpiry()

    // ---- Proofs ------------------------------------------------------------------

    /** Saves a proof (the photo is optional) and replaces any earlier proof for the checkpoint. */
    suspend fun recordProof(checkpointId: Long, photo: Bitmap?) {
        val checkpoint = checkpointDao.get(checkpointId) ?: return
        val photoName = photo?.let { photos.save(it) }
        val now = time.now()
        val expiresAt = Expiry.expiresAt(checkpoint.expiry, now, time.zone(), settings.current().dayStartHour)
        val replaced = db.withTransaction {
            val old = proofDao.forCheckpoint(checkpointId)
            if (old.isNotEmpty()) proofDao.deleteIds(old.map { it.id })
            proofDao.insert(
                Proof(
                    checkpointId = checkpointId,
                    takenAt = now.toEpochMilli(),
                    photo = photoName,
                    expiresAt = expiresAt?.toEpochMilli(),
                ),
            )
            checkpointDao.setLastChecked(checkpointId, now.toEpochMilli())
            old
        }
        replaced.deletePhotos()
        onChanged(false)
    }

    suspend fun clearProof(checkpointId: Long) {
        val old = proofDao.forCheckpoint(checkpointId)
        if (old.isEmpty()) return
        proofDao.deleteIds(old.map { it.id })
        old.deletePhotos()
        onChanged(false)
    }

    /** Deletes every proof and check time but keeps the checkpoints. */
    suspend fun deleteAllProofs() {
        db.withTransaction {
            proofDao.deleteAll()
            checkpointDao.clearLastChecked()
        }
        photos.deleteAll()
        onChanged(false)
    }

    /** Deletes expired proofs and their photos. Returns how many were deleted. */
    suspend fun purgeExpired(): Int {
        val expired = proofDao.expired(time.now().toEpochMilli())
        if (expired.isNotEmpty()) {
            proofDao.deleteIds(expired.map { it.id })
            expired.deletePhotos()
        }
        return expired.size
    }

    /** Recomputes "until the day ends" expiries after the new-day hour or the time zone changes. */
    suspend fun recomputeExpiries() {
        val dayStartHour = settings.current().dayStartHour
        val zone = time.zone()
        val rules = checkpointDao.getAll().associate { it.id to it.expiry }
        db.withTransaction {
            proofDao.getAll().forEach { proof ->
                val rule = rules[proof.checkpointId] ?: return@forEach
                val expiresAt = Expiry.expiresAt(rule, Instant.ofEpochMilli(proof.takenAt), zone, dayStartHour)
                    ?.toEpochMilli()
                if (expiresAt != proof.expiresAt) proofDao.setExpiry(proof.id, expiresAt)
            }
        }
        onChanged(false)
    }

    suspend fun deleteUnreferencedPhotos() {
        val keep = proofDao.getAll().mapNotNullTo(HashSet()) { it.photo }
        photos.deleteUnreferenced(keep, olderThanMillis = 10 * 60_000L)
    }

    // ---- Checkpoints -------------------------------------------------------------

    suspend fun addCheckpoints(newCheckpoints: List<Checkpoint>) {
        if (newCheckpoints.isEmpty()) return
        var position = checkpointDao.maxPosition()
        checkpointDao.insertAll(newCheckpoints.map { it.copy(id = 0, position = ++position) })
        onChanged(true)
    }

    suspend fun saveCheckpoint(checkpoint: Checkpoint) {
        if (checkpoint.id == 0L) {
            addCheckpoints(listOf(checkpoint))
            return
        }
        val before = checkpointDao.get(checkpoint.id) ?: return
        checkpointDao.update(checkpoint)
        if (before.expiry != checkpoint.expiry) recomputeExpiries()
        onChanged(true)
    }

    suspend fun deleteCheckpoint(id: Long) {
        val proofs = proofDao.forCheckpoint(id)
        db.withTransaction {
            if (proofs.isNotEmpty()) proofDao.deleteIds(proofs.map { it.id })
            checkpointDao.deleteById(id)
        }
        proofs.deletePhotos()
        onChanged(true)
    }

    /** Moves a checkpoint up (negative [offset]) or down in the list. */
    suspend fun move(id: Long, offset: Int) {
        val list = checkpointDao.getAll().toMutableList()
        val from = list.indexOfFirst { it.id == id }
        val to = from + offset
        if (from < 0 || to !in list.indices) return
        list.add(to, list.removeAt(from))
        checkpointDao.updateAll(list.mapIndexed { index, checkpoint -> checkpoint.copy(position = index) })
        onChanged(true)
    }

    private fun List<Proof>.deletePhotos() = forEach { proof -> proof.photo?.let(photos::delete) }

    private fun join(checkpoints: List<Checkpoint>, proofs: List<Proof>): List<CheckpointState> {
        val latest = proofs.groupBy { it.checkpointId }.mapValues { (_, list) -> list.maxBy { it.takenAt } }
        return checkpoints.map { CheckpointState(it, latest[it.id]) }
    }
}
