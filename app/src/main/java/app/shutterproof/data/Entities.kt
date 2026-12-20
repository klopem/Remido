package app.shutterproof.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.shutterproof.domain.ExpiryRule

@Entity(tableName = "checkpoints")
data class Checkpoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    /** What the shutter button says, for example "Stove is OFF". */
    val statement: String,
    val expiry: ExpiryRule = ExpiryRule.END_OF_DAY,
    val inRoutine: Boolean = true,
    val position: Int = 0,
    /** Time of the most recent check. Kept after the photo itself is deleted. */
    val lastCheckedAt: Long? = null,
)

@Entity(
    tableName = "proofs",
    foreignKeys = [
        ForeignKey(
            entity = Checkpoint::class,
            parentColumns = ["id"],
            childColumns = ["checkpointId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("checkpointId"), Index("expiresAt")],
)
data class Proof(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val checkpointId: Long,
    val takenAt: Long,
    /** File name inside the private proofs folder, or null when logged without a photo. */
    val photo: String?,
    /** When the proof is deleted, or null to keep it until the user clears it. */
    val expiresAt: Long?,
)
