package com.hifz.app.audio.timing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the pure word-timing math that drives the playback highlight. */
class WordTimingTest {

    private val words2 = listOf("عَمَّ", "يَتَسَآءَلُونَ")

    @Test
    fun expand_realSegments_mapsEachWord() {
        // 78:1 from the bundled Alafasy dataset.
        val segments = listOf(listOf(0, 1, 30, 1240), listOf(1, 2, 1250, 4030))
        val timing = expandTiming(segments, words2, clipDurationMs = 4100)!!
        assertEquals(2, timing.size)
        assertEquals(WordTiming(30, 1240), timing[0])
        assertEquals(WordTiming(1250, 4030), timing[1])
    }

    @Test
    fun expand_multiWordSegment_splitsByLength() {
        // One segment spanning two words gets divided proportionally to char length.
        val words = listOf("aa", "bbbb") // weights 2 and 4 over [0..600]
        val segments = listOf(listOf(0, 2, 0, 600))
        val timing = expandTiming(segments, words, clipDurationMs = 600)!!
        assertEquals(0, timing[0].startMs)
        assertEquals(200, timing[0].endMs)   // 2/6 of 600
        assertEquals(200, timing[1].startMs)
        assertEquals(600, timing[1].endMs)
    }

    @Test
    fun expand_wordCountMismatch_returnsNull() {
        // Segments cover 5 words but our split has 2 -> not usable, caller estimates.
        val segments = listOf(listOf(0, 5, 0, 5000))
        assertNull(expandTiming(segments, words2, clipDurationMs = 5000))
    }

    @Test
    fun expand_nullOrEmpty_returnsNull() {
        assertNull(expandTiming(null, words2, 1000))
        assertNull(expandTiming(emptyList(), words2, 1000))
    }

    @Test
    fun estimate_coversWholeClip_inOrder() {
        val words = listOf("a", "bb", "ccc")
        val timing = estimateTiming(words, clipDurationMs = 6000)
        assertEquals(3, timing.size)
        assertEquals(0, timing.first().startMs)
        assertEquals(6000, timing.last().endMs)
        // Monotonic, non-overlapping.
        for (i in 1 until timing.size) {
            assertTrue(timing[i].startMs >= timing[i - 1].startMs)
        }
    }

    @Test
    fun wordIndexAt_tracksMostRecentlyStartedWord() {
        val timing = listOf(WordTiming(30, 1240), WordTiming(1250, 4030))
        assertEquals(-1, timing.wordIndexAt(0))      // before first word
        assertEquals(0, timing.wordIndexAt(500))     // in first word
        assertEquals(0, timing.wordIndexAt(1245))    // gap -> stays on first
        assertEquals(1, timing.wordIndexAt(2000))    // in second word
        assertEquals(1, timing.wordIndexAt(9999))    // past end -> last word
    }
}
