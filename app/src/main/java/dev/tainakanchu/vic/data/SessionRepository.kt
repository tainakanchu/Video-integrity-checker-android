package dev.tainakanchu.vic.data

import dev.tainakanchu.vic.data.db.FileResultDao
import dev.tainakanchu.vic.data.db.FileResultEntity
import dev.tainakanchu.vic.data.db.SessionDao
import dev.tainakanchu.vic.data.db.SessionEntity
import dev.tainakanchu.vic.domain.VerificationResult
import dev.tainakanchu.vic.domain.VerificationStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SessionRepository(
    private val sessionDao: SessionDao,
    private val fileResultDao: FileResultDao,
) {
    fun observeSessions(): Flow<List<SessionEntity>> = sessionDao.observeAll()

    fun observeResults(sessionId: Long): Flow<List<VerificationResult>> =
        fileResultDao.observeBySession(sessionId).map { rows -> rows.map { it.toDomain() } }

    suspend fun listResults(sessionId: Long): List<VerificationResult> =
        fileResultDao.listBySession(sessionId).map { it.toDomain() }

    suspend fun startSession(rootUri: String, rootDisplayName: String?, totalFiles: Int): Long {
        val session = SessionEntity(
            rootUri = rootUri,
            rootDisplayName = rootDisplayName,
            startedAtMs = System.currentTimeMillis(),
            finishedAtMs = null,
            totalFiles = totalFiles,
            okCount = 0,
            warnCount = 0,
            ngCount = 0,
            skipCount = 0,
            errorCount = 0,
        )
        return sessionDao.insert(session)
    }

    suspend fun saveResult(sessionId: Long, result: VerificationResult) {
        fileResultDao.upsert(result.toEntity(sessionId))
    }

    suspend fun saveResults(sessionId: Long, results: List<VerificationResult>) {
        fileResultDao.upsertAll(results.map { it.toEntity(sessionId) })
    }

    suspend fun finishSession(sessionId: Long) {
        val session = sessionDao.getById(sessionId) ?: return
        val rows = fileResultDao.listBySession(sessionId)
        val updated = session.copy(
            finishedAtMs = System.currentTimeMillis(),
            totalFiles = rows.size,
            okCount = rows.count { it.status == VerificationStatus.OK.name },
            warnCount = rows.count { it.status == VerificationStatus.WARN.name },
            ngCount = rows.count { it.status == VerificationStatus.NG.name },
            skipCount = rows.count { it.status == VerificationStatus.SKIP.name },
            errorCount = rows.count { it.status == VerificationStatus.ERROR.name },
        )
        sessionDao.update(updated)
    }

    suspend fun deleteSession(sessionId: Long) {
        sessionDao.delete(sessionId)
    }

    suspend fun findExisting(sessionId: Long, uri: String, size: Long, lastModified: Long): VerificationResult? =
        fileResultDao.findExisting(sessionId, uri, size, lastModified)?.toDomain()
}

private fun FileResultEntity.toDomain(): VerificationResult = VerificationResult(
    uri = uri,
    name = name,
    sizeBytes = sizeBytes,
    lastModifiedMs = lastModifiedMs,
    durationMs = durationMs,
    mimeType = mimeType,
    status = runCatching { VerificationStatus.valueOf(status) }.getOrDefault(VerificationStatus.ERROR),
    errorMessage = errorMessage,
    checkedLastFrame = checkedLastFrame,
    checkedAtMs = checkedAtMs,
)

private fun VerificationResult.toEntity(sessionId: Long): FileResultEntity = FileResultEntity(
    sessionId = sessionId,
    uri = uri,
    name = name,
    sizeBytes = sizeBytes,
    lastModifiedMs = lastModifiedMs,
    durationMs = durationMs,
    mimeType = mimeType,
    status = status.name,
    errorMessage = errorMessage,
    checkedLastFrame = checkedLastFrame,
    checkedAtMs = checkedAtMs,
)
