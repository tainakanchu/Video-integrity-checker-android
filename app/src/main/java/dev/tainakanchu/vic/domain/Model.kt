package dev.tainakanchu.vic.domain

import kotlinx.serialization.Serializable

enum class VerificationStatus { OK, WARN, NG, SKIP, ERROR }

@Serializable
data class VerificationResult(
    val uri: String,
    val name: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val durationMs: Long?,
    val mimeType: String?,
    val status: VerificationStatus,
    val errorMessage: String?,
    val checkedLastFrame: Boolean,
    val checkedAtMs: Long,
)

data class VerificationProgress(
    val total: Int,
    val completed: Int,
    val currentName: String?,
)

data class VideoFile(
    val uri: String,
    val name: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val mimeType: String?,
)
