package dev.tainakanchu.vic.domain

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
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
 * 1〜3 のいずれかで失敗 → NG (末尾切れ濃厚)
 * 4 のみ失敗 → WARN (moov はあるが末尾フレームが怪しい)
 * すべて成功 → OK
 */
class Verifier(private val context: Context) {

    suspend fun verify(file: VideoFile, checkLastFrame: Boolean): VerificationResult =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(file.uri)
            val now = System.currentTimeMillis()
            val outcome = runCatching { runChecks(uri, checkLastFrame) }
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

    private fun runChecks(uri: Uri, checkLastFrame: Boolean): Outcome {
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
            val durationMs: Long? = try {
                retriever.setDataSource(descriptor.fileDescriptor)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            } catch (t: Throwable) {
                retriever.release()
                return@use Outcome(VerificationStatus.NG, "MediaMetadataRetriever failed: ${t.message}", null, mimeType)
            }

            if (durationMs == null || durationMs <= 0L) {
                retriever.release()
                return@use Outcome(VerificationStatus.NG, "duration is null or zero", durationMs, mimeType)
            }

            if (!checkLastFrame) {
                retriever.release()
                return@use Outcome(VerificationStatus.OK, null, durationMs, mimeType)
            }

            val seekUs = ((durationMs - 1_000L).coerceAtLeast(0L)) * 1_000L
            val frame = try {
                retriever.getFrameAtTime(seekUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } catch (t: Throwable) {
                null
            } finally {
                retriever.release()
            }

            if (frame == null) {
                Outcome(VerificationStatus.WARN, "tail frame could not be retrieved", durationMs, mimeType)
            } else {
                frame.recycle()
                Outcome(VerificationStatus.OK, null, durationMs, mimeType)
            }
        }
    }

    private data class Outcome(
        val status: VerificationStatus,
        val errorMessage: String?,
        val durationMs: Long?,
        val mimeType: String?,
    )
}
