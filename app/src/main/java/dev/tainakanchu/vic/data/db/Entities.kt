package dev.tainakanchu.vic.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val rootUri: String,
    val rootDisplayName: String?,
    val startedAtMs: Long,
    val finishedAtMs: Long?,
    val totalFiles: Int,
    val okCount: Int,
    val warnCount: Int,
    val ngCount: Int,
    val skipCount: Int,
    val errorCount: Int,
)

@Entity(
    tableName = "file_results",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("sessionId"),
        Index(value = ["sessionId", "uri", "sizeBytes", "lastModifiedMs"], unique = true),
    ],
)
data class FileResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val uri: String,
    val name: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val durationMs: Long?,
    val mimeType: String?,
    val status: String,
    val errorMessage: String?,
    val checkedLastFrame: Boolean,
    val checkedAtMs: Long,
)
