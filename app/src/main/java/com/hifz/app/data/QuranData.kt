package com.hifz.app.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class SurahJson(
    val id: Int,
    val name: String,
    val transliteration: String,
    val type: String,
    val total_verses: Int,
    val verses: List<VerseJson>,
)

@Serializable
data class VerseJson(val id: Int, val text: String)

/** Stable key for one ayah: "surah:ayah". */
data class AyahRef(val surah: Int, val ayah: Int) {
    val key: String get() = "$surah:$ayah"

    companion object {
        fun fromKey(key: String): AyahRef {
            val (s, a) = key.split(":")
            return AyahRef(s.toInt(), a.toInt())
        }
    }
}

class Surah(
    val number: Int,
    val arabicName: String,
    val englishName: String,
    val revelationType: String,
    val ayahCount: Int,
    val ayahTexts: List<String>,
)

/**
 * Loads and indexes the bundled Qur'an text: 114 surahs, 6236 ayat,
 * juz boundaries, and the global ayah numbering used by the audio CDN.
 */
class QuranData private constructor(
    val surahs: List<Surah>,
    private val juzStarts: List<AyahRef>,
) {
    /** Cumulative ayah count before each surah; global number = offset + ayah. */
    private val surahOffsets: IntArray = IntArray(surahs.size + 1).also { offsets ->
        var acc = 0
        surahs.forEach { s ->
            offsets[s.number - 1] = acc
            acc += s.ayahCount
        }
        offsets[surahs.size] = acc
    }

    val totalAyahCount: Int get() = surahOffsets.last()

    /** Global ayah index of the first ayah of each juz (1-based, ascending). */
    private val juzStartGlobals: IntArray =
        juzStarts.map { globalNumber(it) }.toIntArray()

    fun surah(number: Int): Surah = surahs[number - 1]

    fun ayahText(ref: AyahRef): String = surah(ref.surah).ayahTexts[ref.ayah - 1]

    fun ayahWords(ref: AyahRef): List<String> =
        ayahText(ref).split(' ').filter { it.isNotBlank() }

    /** 1..6236 numbering used by cdn.islamic.network audio files. */
    fun globalNumber(ref: AyahRef): Int = surahOffsets[ref.surah - 1] + ref.ayah

    fun juzOf(ref: AyahRef): Int {
        val g = globalNumber(ref)
        var juz = 1
        for (i in juzStartGlobals.indices) {
            if (g >= juzStartGlobals[i]) juz = i + 1 else break
        }
        return juz
    }

    /** All ayah refs of one juz, in mushaf order. */
    fun ayatInJuz(juz: Int): List<AyahRef> {
        val startG = juzStartGlobals[juz - 1]
        val endG = if (juz < 30) juzStartGlobals[juz] - 1 else totalAyahCount
        return (startG..endG).map { refFromGlobal(it) }
    }

    fun refFromGlobal(global: Int): AyahRef {
        var lo = 0
        var hi = surahs.size - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (surahOffsets[mid] < global) lo = mid else hi = mid - 1
        }
        return AyahRef(lo + 1, global - surahOffsets[lo])
    }

    /** Surah numbers that have at least one ayah inside the given juz. */
    fun surahsInJuz(juz: Int): List<Int> =
        ayatInJuz(juz).map { it.surah }.distinct()

    /** The ayah after [ref] in mushaf order, or null at the very end. */
    fun nextAyah(ref: AyahRef): AyahRef? {
        val g = globalNumber(ref)
        return if (g >= totalAyahCount) null else refFromGlobal(g + 1)
    }

    companion object {
        @Volatile
        private var instance: QuranData? = null

        fun get(context: Context): QuranData =
            instance ?: synchronized(this) {
                instance ?: load(context.applicationContext).also { instance = it }
            }

        private fun load(context: Context): QuranData {
            val json = Json { ignoreUnknownKeys = true }
            val quranRaw = context.assets.open("quran/quran.json")
                .bufferedReader().use { it.readText() }
            val surahJson = json.decodeFromString<List<SurahJson>>(quranRaw)
            val surahs = surahJson.map { s ->
                Surah(
                    number = s.id,
                    arabicName = s.name,
                    englishName = s.transliteration,
                    revelationType = s.type,
                    ayahCount = s.total_verses,
                    ayahTexts = s.verses.map { it.text },
                )
            }
            val juzRaw = context.assets.open("quran/juz.json")
                .bufferedReader().use { it.readText() }
            val juzStarts = json.decodeFromString<List<List<Int>>>(juzRaw)
                .map { AyahRef(it[0], it[1]) }
            return QuranData(surahs, juzStarts)
        }
    }
}
