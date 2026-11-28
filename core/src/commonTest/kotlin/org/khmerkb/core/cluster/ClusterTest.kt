package org.khmerkb.core.cluster

import org.khmerkb.core.Golden
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClusterSegmenterTest {
    @Test
    fun goldenClusters() {
        for ((text, expected) in Golden.clusters) {
            assertEquals(expected, ClusterSegmenter.clusters(text), text)
        }
    }

    @Test
    fun mixedScriptAndEmoji() {
        assertEquals(listOf("A", "b", " ", "ក", "😀", "ស្តី"), ClusterSegmenter.clusters("Ab ក😀ស្តី"))
    }

    @Test
    fun orphanMarksFormOneCluster() {
        assertEquals(listOf("ាំ", "ក"), ClusterSegmenter.clusters("ាំក"))
    }

    @Test
    fun zwspSeparatesWords() {
        assertEquals(listOf("សួ", "ស្តី", "​", "ឆ្នាំ"), ClusterSegmenter.clusters("សួស្តី​ឆ្នាំ"))
    }

    @Test
    fun lastClusterStartWithLongContext() {
        val text = "a".repeat(200) + Golden.STREI
        assertEquals(200, ClusterSegmenter.lastClusterStart(text))
        assertEquals(0, ClusterSegmenter.lastClusterStart(""))
    }

    @Test
    fun khmerClusterDetection() {
        assertTrue(ClusterSegmenter.isKhmerCluster("ក"))
        assertTrue(ClusterSegmenter.isKhmerCluster("ា"))
        assertTrue(ClusterSegmenter.isKhmerCluster("◌ា"))
        assertFalse(ClusterSegmenter.isKhmerCluster("◌"))
        assertFalse(ClusterSegmenter.isKhmerCluster("a"))
        assertFalse(ClusterSegmenter.isKhmerCluster("២"))
    }
}

class ClusterNormalizerTest {
    private val n = ClusterNormalizer()
    private val after = ClusterNormalizer(NormalizerConfig(shifterPosition = ShifterPosition.AFTER_SUBSCRIPT))

    @Test
    fun goldenStringsAreAlreadyCanonical() {
        for (g in Golden.clusters.keys) assertEquals(g, n.normalize(g), g)
    }

    @Test
    fun idempotent() {
        val samples = listOf("ស្ី្ត", "ព្ះរ", "ប្រ៊ូ", "ក៊ុំ", "េាក")
        for (s in samples) {
            val once = n.normalize(s)
            assertEquals(once, n.normalize(once), s)
        }
    }

    @Test
    fun vowelBeforeSubscriptIsMovedAfter() {
        assertEquals("ស្តី", n.normalize("សី្ត"))   // ស ី ្ត
        assertEquals("ព្រះ", n.normalize("ពះ្រ"))   // ព ះ ្រ
        assertEquals("ឆ្នាំ", n.normalize("ឆាំ្ន"))  // ឆ ា ំ ្ន
    }

    @Test
    fun signsAfterVowel() {
        assertEquals("ស្ត្រី", n.normalize("ស្ត្រី"))
        assertEquals("ពាំ", n.normalize("ពំា"))   // ំ typed before ា
        assertEquals("ោះ", n.normalize("ោះ"))      // orphan cluster untouched
        assertEquals("កោះ", n.normalize("កះោ"))
    }

    @Test
    fun shifterPositionIsConfigurable() {
        // ប + ្រ + ៊ + ូ
        assertEquals("ប៊្រូ", n.normalize("ប្រ៊ូ"))
        assertEquals("ប្រ៊ូ", after.normalize("ប៊្រូ"))
        // shifter after vowel is always moved before the vowel
        assertEquals("ប៊ុ", n.normalize("បុ៊"))
        assertEquals("ប៊ុ", after.normalize("បុ៊"))
    }

    @Test
    fun splitVowelsAreComposed() {
        assertEquals("កោ", n.normalize("កេា"))
        assertEquals("កើ", n.normalize("កេី"))
    }

    @Test
    fun duplicateMarksAreRemoved() {
        assertEquals("ក់", n.normalize("ក់់"))
        assertEquals("កា", n.normalize("កាា"))
    }

    @Test
    fun zwnjStaysInFrontOfItsVowel() {
        // ប ៊ ZWNJ ិ : the joiner must remain between shifter and vowel
        assertEquals("ប៊‌ិ", n.normalize("ប៊‌ិ"))
    }

    @Test
    fun deprecatedReplacement() {
        val d = ClusterNormalizer(NormalizerConfig(replaceDeprecated = true))
        assertEquals("អា", d.normalize("ឤ"))
        assertEquals("។ល។", d.normalize("៘"))
        assertEquals("ក", d.normalize("ក឴"))
    }

    @Test
    fun nonKhmerUntouched() {
        assertEquals("Hello 😀 ២០២២", n.normalize("Hello 😀 ២០២២"))
    }
}
