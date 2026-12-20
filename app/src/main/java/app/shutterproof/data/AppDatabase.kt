package app.shutterproof.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Checkpoint::class, Proof::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun checkpointDao(): CheckpointDao
    abstract fun proofDao(): ProofDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "shutterproof.db").build()
    }
}
