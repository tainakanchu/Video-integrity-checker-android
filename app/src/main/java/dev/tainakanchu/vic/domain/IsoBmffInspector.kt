package dev.tainakanchu.vic.domain

import java.io.InputStream

/**
 * ISO Base Media File Format (MP4 / MOV / M4V) の box 構造を直接読んで
 * `mdat` の宣言終端と実ファイルサイズを突き合わせる軽量パーサ。
 *
 * Android の MediaMetadataRetriever は `moov` の duration を信用するため、
 * 録画中の電源断で末尾だけ欠落したファイル (moov.duration > 実 mdat 長) を
 * すり抜けることがある。box 単位で末尾オフセットを比較してそれを検出する。
 */
object IsoBmffInspector {

    data class Inspection(
        val isIsoBmff: Boolean,
        val moovFound: Boolean,
        val mdatDeclaredEnd: Long?,
        val mdatTruncated: Boolean,
        val mdatExtendsToEof: Boolean,
    )

    private val NOT_ISOBMFF = Inspection(
        isIsoBmff = false,
        moovFound = false,
        mdatDeclaredEnd = null,
        mdatTruncated = false,
        mdatExtendsToEof = false,
    )

    fun inspect(input: InputStream, fileSize: Long): Inspection {
        if (fileSize < 16L) return NOT_ISOBMFF
        val header = ByteArray(8)
        val large = ByteArray(8)

        if (readFully(input, header, 8) < 8) return NOT_ISOBMFF
        if (typeOf(header) != "ftyp") return NOT_ISOBMFF
        val firstSize = sizeOf(header)

        var pos = 0L
        var moovFound = false
        var mdatDeclaredEnd: Long? = null
        var mdatExtendsToEof = false

        var firstBoxSize = firstSize
        var firstBoxHeaderLen = 8L
        if (firstSize == 1L) {
            if (readFully(input, large, 8) < 8) return NOT_ISOBMFF
            firstBoxSize = bytesToLong(large)
            firstBoxHeaderLen = 16L
        } else if (firstSize == 0L) {
            firstBoxSize = fileSize
        }
        if (skipFully(input, firstBoxSize - firstBoxHeaderLen) < firstBoxSize - firstBoxHeaderLen) {
            return Inspection(isIsoBmff = true, moovFound = false, mdatDeclaredEnd = null, mdatTruncated = false, mdatExtendsToEof = false)
        }
        pos = firstBoxSize

        while (pos + 8 <= fileSize) {
            val read = readFully(input, header, 8)
            if (read < 8) break
            val raw = sizeOf(header)
            val type = typeOf(header)
            val boxStart = pos
            var headerLen = 8L
            val boxSize = when (raw) {
                0L -> fileSize - boxStart
                1L -> {
                    if (readFully(input, large, 8) < 8) break
                    headerLen = 16L
                    bytesToLong(large)
                }
                else -> raw
            }

            when (type) {
                "moov" -> moovFound = true
                "mdat" -> when (raw) {
                    0L -> {
                        mdatExtendsToEof = true
                        mdatDeclaredEnd = fileSize
                    }
                    else -> mdatDeclaredEnd = boxStart + boxSize
                }
            }

            val payload = boxSize - headerLen
            if (payload < 0L) break
            val skipped = skipFully(input, payload)
            pos = boxStart + headerLen + skipped
            if (skipped < payload) break
        }

        val mdatTruncated = mdatDeclaredEnd != null && mdatDeclaredEnd > fileSize
        return Inspection(
            isIsoBmff = true,
            moovFound = moovFound,
            mdatDeclaredEnd = mdatDeclaredEnd,
            mdatTruncated = mdatTruncated,
            mdatExtendsToEof = mdatExtendsToEof,
        )
    }

    private fun typeOf(header: ByteArray): String =
        String(header, 4, 4, Charsets.US_ASCII)

    private fun sizeOf(header: ByteArray): Long =
        ((header[0].toLong() and 0xff) shl 24) or
            ((header[1].toLong() and 0xff) shl 16) or
            ((header[2].toLong() and 0xff) shl 8) or
            (header[3].toLong() and 0xff)

    private fun bytesToLong(b: ByteArray): Long {
        var v = 0L
        for (i in 0 until 8) v = (v shl 8) or (b[i].toLong() and 0xff)
        return v
    }

    private fun readFully(input: InputStream, buf: ByteArray, n: Int): Int {
        var read = 0
        while (read < n) {
            val r = input.read(buf, read, n - read)
            if (r == -1) return read
            read += r
        }
        return read
    }

    private fun skipFully(input: InputStream, n: Long): Long {
        if (n <= 0L) return 0L
        var skipped = 0L
        val drain = ByteArray(8 * 1024)
        while (skipped < n) {
            val want = n - skipped
            val r = input.skip(want)
            if (r > 0) {
                skipped += r
            } else {
                val toRead = if (want < drain.size) want.toInt() else drain.size
                val read = input.read(drain, 0, toRead)
                if (read == -1) return skipped
                skipped += read
            }
        }
        return skipped
    }
}
