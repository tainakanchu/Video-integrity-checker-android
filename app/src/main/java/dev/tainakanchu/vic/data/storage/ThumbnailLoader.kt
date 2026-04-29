package dev.tainakanchu.vic.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

data class TimelineThumbnail(
    val timeMs: Long,
    val bitmap: Bitmap,
)

class ThumbnailLoader(private val context: Context) {

    suspend fun load(uri: Uri, durationMs: Long): List<TimelineThumbnail> =
        withContext(Dispatchers.IO) {
            if (durationMs <= 0L) return@withContext emptyList()
            val timestamps = pickTimestamps(durationMs)
            val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@withContext emptyList()
            pfd.use { descriptor ->
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(descriptor.fileDescriptor)
                    timestamps.mapNotNull { tMs ->
                        coroutineContext.ensureActive()
                        val bmp = grabFrame(retriever, tMs)
                        bmp?.let { TimelineThumbnail(tMs, it) }
                    }
                } catch (t: Throwable) {
                    emptyList()
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }

    private fun grabFrame(retriever: MediaMetadataRetriever, timeMs: Long): Bitmap? {
        val timeUs = timeMs * 1_000L
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    THUMB_WIDTH,
                    THUMB_HEIGHT,
                )
            } else {
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                raw?.let { Bitmap.createScaledBitmap(it, THUMB_WIDTH, THUMB_HEIGHT, true).also { _ -> if (it !== raw) raw.recycle() } }
            }
        } catch (t: Throwable) {
            null
        }
    }

    companion object {
        private const val THUMB_WIDTH = 320
        private const val THUMB_HEIGHT = 180
        private const val MAX_THUMBNAILS = 30
        private const val ONE_MINUTE_MS = 60_000L

        fun pickTimestamps(durationMs: Long): List<Long> {
            if (durationMs <= 0L) return emptyList()
            if (durationMs < ONE_MINUTE_MS) {
                return listOf(0L, durationMs / 2L, (durationMs - 500L).coerceAtLeast(0L))
                    .distinct()
            }
            val byMinute = (0L..durationMs step ONE_MINUTE_MS).toList()
            val list = if (byMinute.last() < durationMs - 500L) byMinute + (durationMs - 500L) else byMinute
            if (list.size <= MAX_THUMBNAILS) return list
            val step = (list.size - 1).toDouble() / (MAX_THUMBNAILS - 1)
            return (0 until MAX_THUMBNAILS).map { i -> list[(i * step).toInt()] }.distinct()
        }
    }
}
