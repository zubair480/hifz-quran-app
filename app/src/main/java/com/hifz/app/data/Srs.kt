package com.hifz.app.data

/** Recall grade for a revision, from a recitation score or manual rating. */
enum class RecallGrade { AGAIN, HARD, GOOD, EASY }

object Srs {

    fun gradeFromScore(score: Int): RecallGrade = when {
        score >= 90 -> RecallGrade.EASY
        score >= 75 -> RecallGrade.GOOD
        score >= 60 -> RecallGrade.HARD
        else -> RecallGrade.AGAIN
    }

    /**
     * SM-2 style update. Correct recalls push the ayah further out;
     * failures reset it to tomorrow with reduced ease.
     */
    fun review(entry: SrsEntry, grade: RecallGrade, today: Long): SrsEntry {
        return when (grade) {
            RecallGrade.AGAIN -> entry.copy(
                dueEpochDay = today + 1,
                intervalDays = 1,
                ease = (entry.ease - 0.2).coerceAtLeast(1.3),
                lapses = entry.lapses + 1,
            )
            RecallGrade.HARD -> {
                val interval = (entry.intervalDays * 1.2).toInt().coerceAtLeast(1)
                entry.copy(
                    dueEpochDay = today + interval,
                    intervalDays = interval,
                    ease = (entry.ease - 0.15).coerceAtLeast(1.3),
                )
            }
            RecallGrade.GOOD -> {
                val interval = (entry.intervalDays * entry.ease).toInt().coerceAtLeast(2)
                entry.copy(dueEpochDay = today + interval, intervalDays = interval)
            }
            RecallGrade.EASY -> {
                val interval = (entry.intervalDays * entry.ease * 1.3).toInt().coerceAtLeast(3)
                entry.copy(
                    dueEpochDay = today + interval,
                    intervalDays = interval,
                    ease = entry.ease + 0.05,
                )
            }
        }
    }

    /** First schedule after an ayah is newly memorized: due again tomorrow. */
    fun initial(today: Long): SrsEntry = SrsEntry(dueEpochDay = today + 1)
}
