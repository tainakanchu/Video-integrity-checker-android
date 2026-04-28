package dev.tainakanchu.vic

import com.google.common.truth.Truth.assertThat
import dev.tainakanchu.vic.domain.SequenceGapDetector
import org.junit.Test

class SequenceGapDetectorTest {

    @Test
    fun `detects gaps in single sequence`() {
        val groups = SequenceGapDetector.detect(
            listOf("VCAM_0000.MP4", "VCAM_0001.MP4", "VCAM_0003.MP4", "VCAM_0005.MP4"),
        )
        assertThat(groups).hasSize(1)
        val g = groups.single()
        assertThat(g.prefix).isEqualTo("VCAM_")
        assertThat(g.extension).isEqualTo("mp4")
        assertThat(g.digits).isEqualTo(4)
        assertThat(g.missing).containsExactly(2, 4).inOrder()
    }

    @Test
    fun `groups by prefix and extension separately`() {
        val groups = SequenceGapDetector.detect(
            listOf(
                "DJI_001.MOV", "DJI_002.MOV", "DJI_004.MOV",
                "GOPR0010.MP4", "GOPR0011.MP4", "GOPR0013.MP4",
            ),
        )
        val prefixes = groups.map { it.prefix }.sorted()
        assertThat(prefixes).containsExactly("DJI_", "GOPR").inOrder()
        val dji = groups.first { it.prefix == "DJI_" }
        assertThat(dji.missing).containsExactly(3)
        val gopr = groups.first { it.prefix == "GOPR" }
        assertThat(gopr.missing).containsExactly(12)
    }

    @Test
    fun `returns empty when no gaps`() {
        val groups = SequenceGapDetector.detect(listOf("A_01.mp4", "A_02.mp4", "A_03.mp4"))
        assertThat(groups).isEmpty()
    }

    @Test
    fun `ignores singletons`() {
        val groups = SequenceGapDetector.detect(listOf("solo_001.mp4", "other_42.mp4"))
        assertThat(groups).isEmpty()
    }

    @Test
    fun `formats numbers with detected digit width`() {
        val groups = SequenceGapDetector.detect(listOf("VCAM_0001.MP4", "VCAM_0005.MP4"))
        val g = groups.single()
        assertThat(g.formatNumber(g.missing.first())).isEqualTo("0002")
    }
}
