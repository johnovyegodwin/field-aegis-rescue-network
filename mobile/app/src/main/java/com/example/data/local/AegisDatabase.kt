package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import android.content.Context
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "patient_cache",
    primaryKeys = ["scope", "patient_id"],
    indices = [
        Index(value = ["scope"]),
        Index(value = ["scope", "pending"]),
    ],
)
data class PatientCacheEntity(
    @ColumnInfo(name = "scope") val scope: String,
    @ColumnInfo(name = "patient_id") val patientId: String,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "revision") val revision: String,
    @ColumnInfo(name = "pending") val pending: Boolean,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Dao
interface PatientCacheDao {

    @Query("SELECT * FROM patient_cache WHERE scope = :scope ORDER BY updated_at ASC")
    fun observeByScope(scope: String): Flow<List<PatientCacheEntity>>

    @Query("SELECT COUNT(*) FROM patient_cache WHERE scope = :scope AND pending = 1")
    fun observePendingCount(scope: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM patient_cache WHERE scope = :scope")
    fun observeRecordCount(scope: String): Flow<Int>

    @Query("SELECT * FROM patient_cache WHERE scope = :scope ORDER BY updated_at ASC")
    suspend fun getByScope(scope: String): List<PatientCacheEntity>

    @Query("SELECT * FROM patient_cache WHERE scope = :scope AND pending = 1 ORDER BY updated_at ASC")
    suspend fun getPendingByScope(scope: String): List<PatientCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PatientCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PatientCacheEntity>)

    /**
     * Clears the pending flag ONLY if the stored revision still matches the acknowledged revision.
     */
    @Query(
        "UPDATE patient_cache SET pending = 0 " +
            "WHERE scope = :scope AND patient_id = :patientId AND revision = :revision"
    )
    suspend fun acknowledgeRevision(scope: String, patientId: String, revision: String): Int

    @Query("DELETE FROM patient_cache WHERE scope = :scope")
    suspend fun deleteByScope(scope: String)
}

@Database(
    entities = [PatientCacheEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AegisDatabase : RoomDatabase() {
    abstract fun patientCacheDao(): PatientCacheDao

    companion object {
        @Volatile
        private var INSTANCE: AegisDatabase? = null

        fun getInstance(context: Context): AegisDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AegisDatabase::class.java,
                    "aegis_triage_local.db",
                ).build().also { INSTANCE = it }
            }
    }
}
