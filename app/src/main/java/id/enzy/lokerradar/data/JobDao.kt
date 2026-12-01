package id.enzy.lokerradar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JobDao {
    @Query("SELECT * FROM jobs ORDER BY foundAt DESC")
    fun observeAll(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE isSaved = 1 ORDER BY foundAt DESC")
    fun observeSaved(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE applicationStatus != 'Belum dilamar' ORDER BY foundAt DESC")
    fun observeApplications(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): JobEntity?

    @Query("SELECT * FROM jobs WHERE fingerprint = :fingerprint LIMIT 1")
    suspend fun getByFingerprint(fingerprint: String): JobEntity?

    @Query("SELECT * FROM jobs ORDER BY foundAt DESC")
    suspend fun getAllOnce(): List<JobEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfNew(job: JobEntity): Long

    @Update
    suspend fun update(job: JobEntity)

    @Query("UPDATE jobs SET isSaved = :saved WHERE id = :id")
    suspend fun setSaved(id: String, saved: Boolean)

    @Query("UPDATE jobs SET applicationStatus = :status WHERE id = :id")
    suspend fun setApplicationStatus(id: String, status: String)

    @Query("UPDATE jobs SET notes = :notes WHERE id = :id")
    suspend fun setNotes(id: String, notes: String)

    @Query("SELECT COUNT(*) FROM jobs")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM jobs WHERE foundAt >= :since")
    fun observeNewCount(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM jobs WHERE trustLevel = 'Resmi terverifikasi'")
    fun observeVerifiedCount(): Flow<Int>
}

@Dao
interface ScanLogDao {
    @Insert
    suspend fun insert(log: ScanLogEntity)

    @Query("SELECT * FROM scan_logs ORDER BY createdAt DESC LIMIT 100")
    fun observeLatest(): Flow<List<ScanLogEntity>>

    @Query("DELETE FROM scan_logs WHERE createdAt < :before")
    suspend fun deleteOlderThan(before: Long)
}
