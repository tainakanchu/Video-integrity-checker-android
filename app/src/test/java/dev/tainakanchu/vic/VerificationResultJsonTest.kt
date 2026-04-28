package dev.tainakanchu.vic

import com.google.common.truth.Truth.assertThat
import dev.tainakanchu.vic.domain.VerificationResult
import dev.tainakanchu.vic.domain.VerificationStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Test

class VerificationResultJsonTest {

    private val json = Json { prettyPrint = false }

    @Test
    fun `roundtrip preserves status and metadata`() {
        val original = VerificationResult(
            uri = "content://tree/1",
            name = "VID_0001.MP4",
            sizeBytes = 4_500_000_000L,
            lastModifiedMs = 1_750_000_000_000L,
            durationMs = 1_234_567L,
            mimeType = "video/mp4",
            status = VerificationStatus.WARN,
            errorMessage = "tail frame could not be retrieved",
            checkedLastFrame = true,
            checkedAtMs = 1_751_000_000_000L,
        )

        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<VerificationResult>(encoded)

        assertThat(decoded).isEqualTo(original)
        assertThat(decoded.status).isEqualTo(VerificationStatus.WARN)
    }
}
