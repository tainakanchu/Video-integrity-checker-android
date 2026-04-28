package dev.tainakanchu.vic.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Update
    suspend fun update(session: SessionEntity)

    @Query("SELECT * FROM sessions ORDER BY startedAtMs DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getById(id: Long): SessionEntity?

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface FileResultDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(result: FileResultEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(results: List<FileResultEntity>)

    @Query("SELECT * FROM file_results WHERE sessionId = :sessionId ORDER BY name COLLATE NOCASE")
    fun observeBySession(sessionId: Long): Flow<List<FileResultEntity>>

    @Query("SELECT * FROM file_results WHERE sessionId = :sessionId AND uri = :uri AND sizeBytes = :size AND lastModifiedMs = :lastModified LIMIT 1")
    suspend fun findExisting(sessionId: Long, uri: String, size: Long, lastModified: Long): FileResultEntity?

    @Query("SELECT * FROM file_results WHERE sessionId = :sessionId")
    suspend fun listBySession(sessionId: Long): List<FileResultEntity>

    @Query("DELETE FROM file_results WHERE sessionId = :sessionId")
    suspend fun deleteBySession(sessionId: Long)
}
