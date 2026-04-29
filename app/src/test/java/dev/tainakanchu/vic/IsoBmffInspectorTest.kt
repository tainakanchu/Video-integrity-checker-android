package dev.tainakanchu.vic

import com.google.common.truth.Truth.assertThat
import dev.tainakanchu.vic.domain.IsoBmffInspector
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import org.junit.Test

class IsoBmffInspectorTest {

    private fun box(type: String, payload: ByteArray): ByteArray {
        val total = 8 + payload.size
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { dos ->
            dos.writeInt(total)
            dos.writeBytes(type)
            dos.write(payload)
        }
        return out.toByteArray()
    }

    private fun joined(vararg parts: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        parts.forEach { out.write(it) }
        return out.toByteArray()
    }

    @Test
    fun `recognises ftyp moov mdat as healthy`() {
        val ftyp = box("ftyp", "isom".toByteArray() + ByteArray(8))
        val moov = box("moov", ByteArray(16))
        val mdat = box("mdat", ByteArray(64))
        val full = joined(ftyp, moov, mdat)
        val r = IsoBmffInspector.inspect(ByteArrayInputStream(full), full.size.toLong())
        assertThat(r.isIsoBmff).isTrue()
        assertThat(r.moovFound).isTrue()
        assertThat(r.mdatTruncated).isFalse()
        assertThat(r.mdatDeclaredEnd).isEqualTo(full.size.toLong())
    }

    @Test
    fun `flags mdat as truncated when declared end exceeds file size`() {
        val ftyp = box("ftyp", "isom".toByteArray() + ByteArray(8))
        val moov = box("moov", ByteArray(16))
        val mdat = box("mdat", ByteArray(200))
        val full = joined(ftyp, moov, mdat)
        // simulate truncation: feed only the first half of the file
        val truncated = full.copyOf(full.size - 100)
        val claimedFileSize = truncated.size.toLong()
        val r = IsoBmffInspector.inspect(ByteArrayInputStream(truncated), claimedFileSize)
        assertThat(r.isIsoBmff).isTrue()
        assertThat(r.moovFound).isTrue()
        assertThat(r.mdatTruncated).isTrue()
    }

    @Test
    fun `returns non-isobmff when first box is not ftyp`() {
        val random = ByteArray(64).also { it[4] = 'X'.code.toByte(); it[5] = 'X'.code.toByte(); it[6] = 'X'.code.toByte(); it[7] = 'X'.code.toByte() }
        random[0] = 0; random[1] = 0; random[2] = 0; random[3] = 64
        val r = IsoBmffInspector.inspect(ByteArrayInputStream(random), random.size.toLong())
        assertThat(r.isIsoBmff).isFalse()
    }
}
