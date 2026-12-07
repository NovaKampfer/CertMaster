package com.MatthewBaerg.certmaster.data

import kotlinx.serialization.Serializable
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min

/** How one question has gone for this user. */
@Serializable
data class QuestionStat(
    /** Tested answers (practice, review, exam). Flashcards don't count here. */
    val attempts: Int = 0,
    val correct: Int = 0,
    /** Spaced-repetition box: 0 = new or just missed, up to [StudyRules.MAX_BOX]. */
    val box: Int = 0,
    /** Local epoch day this question was last studied in any mode; -1 = never. */
    val lastDay: Long = -1,
    val lastCorrect: Boolean = false,
)

/** One finished quiz or exam, for the history list. */
@Serializable
data class SessionRecord(
    val courseId: String,
    val mode: String,
    val correct: Int,
    val total: Int,
    val endedAtMillis: Long,
    val durationSec: Int,
)

/** Everything the app remembers about the user's studying. Stored on the device only. */
@Serializable
data class ProgressData(
    /** Keyed by [Question.key]. */
    val stats: Map<String, QuestionStat> = emptyMap(),
    /** Questions studied per local epoch day, kept for the last [DAILY_HISTORY_DAYS] days. */
    val dailyCounts: Map<Long, Int> = emptyMap(),
    val lastStudyDay: Long = -1,
    val dayStreak: Int = 0,
    val bestDayStreak: Int = 0,
    val answerStreak: Int = 0,
    val bestAnswerStreak: Int = 0,
    val perfectQuizzes: Int = 0,
    val sessions: List<SessionRecord> = emptyList(),
    /** True once the counters from version 1.x have been copied over. */
    val legacyImported: Boolean = false,
) {
    companion object {
        const val DAILY_HISTORY_DAYS = 60
        const val MAX_SESSIONS = 50
    }
}

/** Summary of one trade, for the home screen and progress tab. */
data class CourseSummary(
    val total: Int,
    val seen: Int,
    val mastered: Int,
    val attempts: Int,
    val correct: Int,
    val missed: Int,
    /** 0..1, counts partial credit for questions on their way to mastered. */
    val mastery: Float,
) {
    val accuracy: Float? get() = if (attempts == 0) null else correct.toFloat() / attempts
}

/** Calendar days in the device's time zone, without java.time (minSdk 24). */
object Days {
    private const val MILLIS_PER_DAY = 86_400_000L

    fun epochDay(millis: Long, zone: TimeZone = TimeZone.getDefault()): Long =
        Math.floorDiv(millis + zone.getOffset(millis), MILLIS_PER_DAY)

    fun today(): Long = epochDay(System.currentTimeMillis())

    /** Millis at local midnight of [day], for formatting. */
    fun startMillis(day: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val utc = day * MILLIS_PER_DAY
        return utc - zone.getOffset(utc)
    }
}

/** Pure functions that update [ProgressData]. Kept free of Android so they're unit-tested. */
object ProgressLogic {

    fun isDue(stat: QuestionStat, today: Long): Boolean {
        if (stat.lastDay < 0) return true
        val wait = StudyRules.BOX_INTERVAL_DAYS[stat.box.coerceIn(0, StudyRules.MAX_BOX)]
        return today - stat.lastDay >= wait
    }

    /**
     * A correct answer moves a question up one box, but only when it was due:
     * answering the same question right three times in one sitting doesn't
     * make it "mastered". A miss sends it back to box 0.
     */
    fun nextBox(stat: QuestionStat, correct: Boolean, today: Long): Int = when {
        !correct -> 0
        isDue(stat, today) -> min(stat.box + 1, StudyRules.MAX_BOX)
        else -> stat.box
    }

    fun recordAnswer(data: ProgressData, key: String, correct: Boolean, today: Long): ProgressData {
        val old = data.stats[key] ?: QuestionStat()
        val updated = old.copy(
            attempts = old.attempts + 1,
            correct = old.correct + if (correct) 1 else 0,
            box = nextBox(old, correct, today),
            lastDay = today,
            lastCorrect = correct,
        )
        val streak = if (correct) data.answerStreak + 1 else 0
        return recordActivity(
            data.copy(
                stats = data.stats + (key to updated),
                answerStreak = streak,
                bestAnswerStreak = max(data.bestAnswerStreak, streak),
            ),
            today,
        )
    }

    /** Flashcards move the spaced-repetition box but don't change accuracy. */
    fun recordFlashcard(data: ProgressData, key: String, knewIt: Boolean, today: Long): ProgressData {
        val old = data.stats[key] ?: QuestionStat()
        val updated = old.copy(box = nextBox(old, knewIt, today), lastDay = today)
        return recordActivity(data.copy(stats = data.stats + (key to updated)), today)
    }

    /** Counts one studied question toward today's goal and the day streak. */
    fun recordActivity(data: ProgressData, today: Long): ProgressData {
        val streak = when (data.lastStudyDay) {
            today -> max(data.dayStreak, 1)
            today - 1 -> data.dayStreak + 1
            else -> 1
        }
        val counts = (data.dailyCounts + (today to (data.dailyCounts[today] ?: 0) + 1))
            .filterKeys { it > today - ProgressData.DAILY_HISTORY_DAYS }
        return data.copy(
            dailyCounts = counts,
            lastStudyDay = today,
            dayStreak = streak,
            bestDayStreak = max(data.bestDayStreak, streak),
        )
    }

    fun recordSession(data: ProgressData, session: SessionRecord): ProgressData {
        val perfect = session.total > 0 && session.correct == session.total
        return data.copy(
            sessions = (listOf(session) + data.sessions).take(ProgressData.MAX_SESSIONS),
            perfectQuizzes = data.perfectQuizzes + if (perfect) 1 else 0,
        )
    }

    /** The streak still counts if the user studied today or yesterday. */
    fun currentDayStreak(data: ProgressData, today: Long): Int =
        if (data.lastStudyDay >= today - 1) data.dayStreak else 0

    fun studiedOn(data: ProgressData, day: Long): Int = data.dailyCounts[day] ?: 0

    fun summary(data: ProgressData, questions: List<Question>): CourseSummary {
        var seen = 0
        var mastered = 0
        var attempts = 0
        var correct = 0
        var missed = 0
        var boxPoints = 0
        for (q in questions) {
            val s = data.stats[q.key] ?: continue
            if (s.attempts > 0 || s.box > 0) seen++
            if (s.box >= StudyRules.MASTERED_BOX) mastered++
            if (s.attempts > 0 && !s.lastCorrect) missed++
            attempts += s.attempts
            correct += s.correct
            boxPoints += min(s.box, StudyRules.MASTERED_BOX)
        }
        val mastery = if (questions.isEmpty()) 0f else boxPoints.toFloat() / (questions.size * StudyRules.MASTERED_BOX)
        return CourseSummary(questions.size, seen, mastered, attempts, correct, missed, mastery)
    }

    /** Questions answered at least twice, worst accuracy first. */
    fun toughest(data: ProgressData, questions: List<Question>, limit: Int): List<Pair<Question, QuestionStat>> =
        questions.mapNotNull { q -> data.stats[q.key]?.takeIf { it.attempts >= 2 && it.correct < it.attempts }?.let { q to it } }
            .sortedWith(compareBy({ it.second.correct.toFloat() / it.second.attempts }, { -it.second.attempts }))
            .take(limit)
}

val ProgressData.totalAttempts: Int get() = stats.values.sumOf { it.attempts }
val ProgressData.totalCorrect: Int get() = stats.values.sumOf { it.correct }
