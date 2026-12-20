package app.shutterproof.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CheckpointDao {
    @Query("SELECT * FROM checkpoints ORDER BY position, id")
    fun observeAll(): Flow<List<Checkpoint>>

    @Query("SELECT * FROM checkpoints ORDER BY position, id")
    suspend fun getAll(): List<Checkpoint>

    @Query("SELECT * FROM checkpoints WHERE inRoutine = 1 ORDER BY position, id")
    suspend fun getRoutine(): List<Checkpoint>

    @Query("SELECT * FROM checkpoints WHERE id = :id")
    suspend fun get(id: Long): Checkpoint?

    @Query("SELECT COUNT(*) FROM checkpoints")
    suspend fun count(): Int

    @Query("SELECT COALESCE(MAX(position), -1) FROM checkpoints")
    suspend fun maxPosition(): Int

    @Insert
    suspend fun insertAll(checkpoints: List<Checkpoint>)

    @Update
    suspend fun update(checkpoint: Checkpoint)

    @Update
    suspend fun updateAll(checkpoints: List<Checkpoint>)

    @Query("DELETE FROM checkpoints WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE checkpoints SET lastCheckedAt = :at WHERE id = :id")
    suspend fun setLastChecked(id: Long, at: Long)

    @Query("UPDATE checkpoints SET lastCheckedAt = NULL")
    suspend fun clearLastChecked()
}

@Dao
interface ProofDao {
    @Query("SELECT * FROM proofs")
    fun observeAll(): Flow<List<Proof>>

    @Query("SELECT * FROM proofs")
    suspend fun getAll(): List<Proof>

    @Query("SELECT * FROM proofs WHERE checkpointId = :checkpointId")
    suspend fun forCheckpoint(checkpointId: Long): List<Proof>

    @Query("SELECT * FROM proofs WHERE expiresAt IS NOT NULL AND expiresAt <= :now")
    suspend fun expired(now: Long): List<Proof>

    @Query("SELECT MIN(expiresAt) FROM proofs WHERE expiresAt IS NOT NULL")
    suspend fun nextExpiry(): Long?

    @Insert
    suspend fun insert(proof: Proof): Long

    @Query("UPDATE proofs SET expiresAt = :expiresAt WHERE id = :id")
    suspend fun setExpiry(id: Long, expiresAt: Long?)

    @Query("DELETE FROM proofs WHERE id IN (:ids)")
    suspend fun deleteIds(ids: List<Long>)

    @Query("DELETE FROM proofs")
    suspend fun deleteAll()
}
