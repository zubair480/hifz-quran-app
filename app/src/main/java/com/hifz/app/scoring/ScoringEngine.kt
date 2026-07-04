package com.hifz.app.scoring

import com.hifz.app.data.TajweedSensitivity
import java.io.File
import kotlin.math.roundToInt
import kotlin.random.Random

enum class TajweedIssue(val label: String) {
    ELONGATION("Elongation (madd) too short"),
    NASALIZATION("Missed nasalization (ghunnah)"),
    STOP("Incorrect stop (waqf)"),
    PRONUNCIATION("Pronunciation slip"),
}

data class WordResult(
    val word: String,
    val score: Int,
    val issue: TajweedIssue?,
) {
    val isMistake: Boolean get() = issue != null
}

data class AttemptScore(
    val overall: Int,
    val words: List<WordResult>,
)

/**
 * Scores one recorded recitation attempt against the reference ayah text.
 *
 * The production implementation aligns an ASR transcript (Qur'an-tuned Arabic
 * model) word-by-word against the reference and applies a tajweed rule engine.
 * [MockScoringEngine] simulates that contract so the whole UX works end-to-end.
 */
interface ScoringEngine {
    fun score(
        ayahKey: String,
        words: List<String>,
        attemptNumber: Int,
        sensitivity: TajweedSensitivity,
        recording: File?,
    ): AttemptScore
}

/**
 * Deterministic-per-ayah simulation: scores start rough and climb with each
 * repeat, mistakes shrink toward the ayah's few "hard words", and higher
 * tajweed sensitivity flags more issues — mirroring how the real engine
 * should feel, encouraging rather than punitive.
 */
class MockScoringEngine : ScoringEngine {

    override fun score(
        ayahKey: String,
        words: List<String>,
        attemptNumber: Int,
        sensitivity: TajweedSensitivity,
        recording: File?,
    ): AttemptScore {
        // Same ayah + attempt always yields the same result, so the history strip is stable.
        val rng = Random(ayahKey.hashCode() * 31L + attemptNumber)

        val sensitivityPenalty = when (sensitivity) {
            TajweedSensitivity.LOW -> -4
            TajweedSensitivity.MEDIUM -> 0
            TajweedSensitivity.HIGH -> 5
        }

        // Base climbs with repeats: ~60 on the 1st attempt, ~90+ by the 5th.
        val base = (52 + attemptNumber * 9 + rng.nextInt(-5, 6) - sensitivityPenalty)
            .coerceIn(35, 98)

        // A few stable "hard words" per ayah that take longest to clean up.
        val hardWords = words.indices.shuffled(Random(ayahKey.hashCode()))
            .take((words.size / 3).coerceIn(1, 4))

        val mistakeChanceHard = (0.85 - attemptNumber * 0.16).coerceAtLeast(0.08)
        val mistakeChanceEasy = (0.30 - attemptNumber * 0.07).coerceAtLeast(0.02)

        val issues = TajweedIssue.entries
        val results = words.mapIndexed { i, w ->
            val chance = if (i in hardWords) mistakeChanceHard else mistakeChanceEasy
            val mistaken = rng.nextDouble() < chance
            if (mistaken) {
                WordResult(
                    word = w,
                    score = (base - rng.nextInt(15, 35)).coerceIn(20, 65),
                    issue = issues[rng.nextInt(issues.size)],
                )
            } else {
                WordResult(
                    word = w,
                    score = (base + rng.nextInt(0, 10)).coerceAtMost(100),
                    issue = null,
                )
            }
        }

        val overall = results.map { it.score }.average().roundToInt().coerceIn(0, 100)
        return AttemptScore(overall = overall, words = results)
    }
}
