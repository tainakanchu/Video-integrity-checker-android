package dev.tainakanchu.vic.domain

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * MediaExtractor / MediaMetadataRetriever ベースで末尾切れ動画を検出する。
 *
 * 1. MediaExtractor.setDataSource(fd) が成功するか
 * 2. MediaMetadataRetriever#extractMetadata(METADATA_KEY_DURATION) が取得できるか
 * 3. duration が 0/null でないか
 * 4. (任意) duration - 1秒地点へ seek してフレームが取れるか
 *
 * 加えて (常時実行):
 *   - ISOBMFF (MP4/MOV/M4V) の `mdat` box 宣言終端が file size を超えていないか
 *   - bitrate × duration とファイルサイズが大きく乖離していないか
 *
 * 1〜3 のいずれかで失敗 → NG (末尾切れ濃厚)
 * 4 のみ失敗 / mdat truncate / size 乖離 → WARN
 * すべて成功 → OK
 */
class Verifier(private val context: Context) {

    suspend fun verify(file: VideoFile, checkLastFrame: Boolean): VerificationResult =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(file.uri)
            val now = System.currentTimeMillis()
            val outcome = runCatching { runChecks(uri, file.sizeBytes, checkLastFrame) }
                .getOrElse { Outcome(VerificationStatus.ERROR, it.message ?: it::class.java.simpleName, null, file.mimeType) }
            VerificationResult(
                uri = file.uri,
                name = file.name,
                sizeBytes = file.sizeBytes,
                lastModifiedMs = file.lastModifiedMs,
                durationMs = outcome.durationMs,
                mimeType = outcome.mimeType ?: file.mimeType,
                status = outcome.status,
                errorMessage = outcome.errorMessage,
                checkedLastFrame = checkLastFrame && outcome.status != VerificationStatus.NG,
                checkedAtMs = now,
            )
        }

    private fun runChecks(uri: Uri, fileSize: Long, checkLastFrame: Boolean): Outcome {
        val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: return Outcome(VerificationStatus.ERROR, "openFileDescriptor returned null", null, null)

        return pfd.use { descriptor ->
            val extractor = MediaExtractor()
            val mimeType = try {
                extractor.setDataSource(descriptor.fileDescriptor)
                (0 until extractor.trackCount)
                    .asSequence()
                    .map { extractor.getTrackFormat(it).getString(android.media.MediaFormat.KEY_MIME) }
                    .firstOrNull { it?.startsWith("video/") == true }
            } catch (t: Throwable) {
                extractor.release()
                return@use Outcome(VerificationStatus.NG, "MediaExtractor failed: ${t.message}", null, null)
            } finally {
                runCatching { extractor.release() }
            }

            val retriever = MediaMetadataRetriever()
            val durationMs: Long?
            val bitrate: Int?
            try {
                retriever.setDataSource(descriptor.fileDescriptor)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
            } catch (t: Throwable) {
                retriever.release()
                return@use Outcome(VerificationStatus.NG, "MediaMetadataRetriever failed: ${t.message}", null, mimeType)
            }

            if (durationMs == null || durationMs <= 0L) {
                retriever.release()
                return@use Outcome(VerificationStatus.NG, "duration is null or zero", durationMs, mimeType)
            }

            val structuralWarning = inspectStructure(uri, fileSize, durationMs, bitrate)

            if (!checkLastFrame) {
                retriever.release()
                return@use applyWarning(durationMs, mimeType, structuralWarning)
            }

            val seekUs = ((durationMs - 1_000L).coerceAtLeast(0L)) * 1_000L
            val frame = try {
                retriever.getFrameAtTime(seekUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } catch (t: Throwable) {
                null
            } finally {
                retriever.release()
            }

            val frameWarning = if (frame == null) "tail frame could not be retrieved" else null
            frame?.recycle()

            val combined = listOfNotNull(structuralWarning, frameWarning).joinToString("; ").ifBlank { null }
            if (combined != null) {
                Outcome(VerificationStatus.WARN, combined, durationMs, mimeType)
            } else {
                Outcome(VerificationStatus.OK, null, durationMs, mimeType)
            }
        }
    }

    private fun applyWarning(durationMs: Long, mimeType: String?, warning: String?): Outcome =
        if (warning == null) Outcome(VerificationStatus.OK, null, durationMs, mimeType)
        else Outcome(VerificationStatus.WARN, warning, durationMs, mimeType)

    private fun inspectStructure(uri: Uri, fileSize: Long, durationMs: Long, bitrate: Int?): String? {
        if (fileSize <= 0L || durationMs <= 0L) return null
        val warnings = mutableListOf<String>()

        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { stream ->
                    val inspection = IsoBmffInspector.inspect(stream, fileSize)
                    if (inspection.isIsoBmff) {
                        if (inspection.mdatTruncated) {
                            warnings += "mdat truncated: declared end ${inspection.mdatDeclaredEnd} > file size $fileSize"
                        }
                        if (!inspection.moovFound) {
                            warnings += "moov box not found in ISOBMFF stream"
                        }
                    }
                }
            }
        }

        if (bitrate != null && bitrate > 0) {
            val expected = bitrate.toLong() / 8L * (durationMs / 1000L)
            if (expected > 0L) {
                val ratio = fileSize.toDouble() / expected.toDouble()
                if (ratio < SIZE_RATIO_THRESHOLD) {
                    val pct = (ratio * 100).toInt()
                    warnings += "size/bitrate mismatch: actual is $pct% of expected ($expected bytes)"
                }
            }
        }

        return warnings.joinToString("; ").ifBlank { null }
    }

    private data class Outcome(
        val status: VerificationStatus,
        val errorMessage: String?,
        val durationMs: Long?,
        val mimeType: String?,
    )

    private companion object {
        const val SIZE_RATIO_THRESHOLD = 0.6
    }
}
