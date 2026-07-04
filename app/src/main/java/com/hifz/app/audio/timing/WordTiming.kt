package com.hifz.app.audio.timing

import android.content.Context
import com.hifz.app.data.AyahRef
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

/** Playback timing for a single word, in milliseconds from the start of the ayah clip. */
data class WordTiming(val startMs: Int, val endMs: Int)

/**
 * Supplies per-word playback timing for an ayah under a given reciter.
 *
 * Real, word-accurate timings are bundled for the reciters that have them
 * (from the CC-BY quran-align dataset); everything else is estimated on-device
 * from the clip duration. Same swappable-service shape as [com.hifz.app.scoring.ScoringEngine].
 */
interface WordTimingProvider {
    /**
     * Timing for each of [words] of [ref] under [reciterId]. Never returns fewer
     * entries than [words]; falls back to length-weighted estimation across
     * [clipDurationMs] when real data is missing or doesn't line up.
     */
    fun timingFor(
        reciterId: String,
        ref: AyahRef,
        words: List<String>,
        clipDurationMs: Int,
    ): List<WordTiming>
}

/**
 * Bundled real timings (assets/timing/<reciterId>.json, keyed "surah:ayah" ->
 * list of [startWord, endWordExclusive, startMs, endMs] segments) with an
 * estimated fallback for uncovered reciters/ayat.
 */
class DefaultWordTimingProvider(private val context: Context) : WordTimingProvider {

    private val json = Json { ignoreUnknownKeys = true }
    private val recitersWithData = setOf(
        "alafasy", "abdulbasit", "abdulsamad", "husary", "minshawi",
        "minshawimujawwad", "shaatree", "hanirifai", "shuraim",
    )

    /** reciterId -> ("surah:ayah" -> segments). Loaded once, lazily. Absent value = no asset. */
    private val tables = ConcurrentHashMap<String, Map<String, List<List<Int>>>>()

    private fun table(reciterId: String): Map<String, List<List<Int>>>? {
        if (reciterId !in recitersWithData) return null
        return tables.getOrPut(reciterId) {
            try {
                val raw = context.assets.open("timing/$reciterId.json")
                    .bufferedReader().use { it.readText() }
                json.decodeFromString<Map<String, List<List<Int>>>>(raw)
            } catch (e: Exception) {
                emptyMap()
            }
        }.takeIf { it.isNotEmpty() }
    }

    override fun timingFor(
        reciterId: String,
        ref: AyahRef,
        words: List<String>,
        clipDurationMs: Int,
    ): List<WordTiming> {
        if (words.isEmpty()) return emptyList()
        val segments = table(reciterId)?.get(ref.key)
        return expandTiming(segments, words, clipDurationMs) ?: estimateTiming(words, clipDurationMs)
    }
}

/**
 * Maps quran-align segments onto our word split. Returns null when the data
 * doesn't line up (missing, or word counts differ by more than one) so callers
 * can estimate instead. Pure — no Android dependency, so it's unit-testable.
 */
internal fun expandTiming(
    segments: List<List<Int>>?,
    words: List<String>,
    clipDurationMs: Int,
): List<WordTiming>? {
    if (segments.isNullOrEmpty()) return null
    val n = words.size
    if (n == 0) return null
    val maxEndWord = segments.maxOf { it.getOrElse(1) { 0 } }
    if (kotlin.math.abs(maxEndWord - n) > 1) return null

    val out = arrayOfNulls<WordTiming>(n)
    for (seg in segments) {
        if (seg.size < 4) continue
        val sw = seg[0].coerceIn(0, n)
        val ew = seg[1].coerceIn(sw, n)
        val start = seg[2]
        val end = seg[3].coerceAtLeast(start)
        val span = ew - sw
        if (span <= 0) continue
        if (span == 1) {
            out[sw] = WordTiming(start, end)
        } else {
            // Split a multi-word segment across its words by character length.
            val group = (sw until ew).map { words[it].length.coerceAtLeast(1) }
            val total = group.sum()
            var acc = 0
            for ((k, idx) in (sw until ew).withIndex()) {
                val s = start + ((end - start).toLong() * acc / total).toInt()
                acc += group[k]
                val e = start + ((end - start).toLong() * acc / total).toInt()
                out[idx] = WordTiming(s, e)
            }
        }
    }
    // Fill any gaps by carrying the previous end forward (rare).
    var lastEnd = 0
    for (i in 0 until n) {
        val w = out[i]
        if (w == null) {
            out[i] = WordTiming(lastEnd, lastEnd)
        } else {
            lastEnd = w.endMs
        }
    }
    @Suppress("UNCHECKED_CAST")
    return (out.toList() as List<WordTiming>)
}

/** Length-weighted split of the clip across words — a stand-in when no real data. Pure. */
internal fun estimateTiming(words: List<String>, clipDurationMs: Int): List<WordTiming> {
    if (words.isEmpty()) return emptyList()
    val duration = clipDurationMs.coerceAtLeast(words.size * 350)
    val weights = words.map { it.length.coerceAtLeast(1) }
    val total = weights.sum()
    var acc = 0
    return words.indices.map { i ->
        val s = (duration.toLong() * acc / total).toInt()
        acc += weights[i]
        val e = (duration.toLong() * acc / total).toInt()
        WordTiming(s, e)
    }
}

/**
 * Index of the word being spoken at [positionMs] — the most-recently-started
 * word, so the highlight moves continuously with no inter-word flicker. Returns
 * -1 before the first word begins.
 */
fun List<WordTiming>.wordIndexAt(positionMs: Int): Int {
    var idx = -1
    for (i in indices) {
        if (this[i].startMs <= positionMs) idx = i else break
    }
    return idx
}
