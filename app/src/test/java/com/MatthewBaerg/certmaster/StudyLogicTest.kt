package com.MatthewBaerg.certmaster

import com.MatthewBaerg.certmaster.data.Days
import com.MatthewBaerg.certmaster.data.ProgressData
import com.MatthewBaerg.certmaster.data.ProgressLogic
import com.MatthewBaerg.certmaster.data.ProgressSerializer
import com.MatthewBaerg.certmaster.data.Question
import com.MatthewBaerg.certmaster.data.QuestionStat
import com.MatthewBaerg.certmaster.data.SessionRecord
import com.MatthewBaerg.certmaster.data.StudyMode
import com.MatthewBaerg.certmaster.data.StudyPlanner
import com.MatthewBaerg.certmaster.data.StudyRules
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.TimeZone
import kotlin.random.Random

class StudyLogicTest {
    private val day = 20_000L

    private fun q(id: String, correct: Int = 0) =
        Question(id, "trade", "Question $id?", listOf("a$id", "b$id", "c$id", "d$id"), correct, "because")

    // ---- Spaced repetition ----

    @Test
    fun `correct answers climb one box per due review, misses drop to zero`() {
        var d = ProgressData()
        d = ProgressLogic.recordAnswer(d, "t/1", true, day)
        assertEquals(1, d.stats.getValue("t/1").box)

        // Same day again: not due (box 1 waits a day), so no promotion.
        d = ProgressLogic.recordAnswer(d, "t/1", true, day)
        assertEquals(1, d.stats.getValue("t/1").box)

        d = ProgressLogic.recordAnswer(d, "t/1", true, day + 1)
        assertEquals(2, d.stats.getValue("t/1").box)

        d = ProgressLogic.recordAnswer(d, "t/1", false, day + 2)
        val s = d.stats.getValue("t/1")
        assertEquals(0, s.box)
        assertEquals(4, s.attempts)
        assertEquals(3, s.correct)
        assertFalse(s.lastCorrect)
    }

    @Test
    fun `mastery needs three spaced correct answers`() {
        var d = ProgressData()
        val questions = listOf(q("1"))
        d = ProgressLogic.recordAnswer(d, "trade/1", true, day)
        d = ProgressLogic.recordAnswer(d, "trade/1", true, day + 1)
        assertEquals(0, ProgressLogic.summary(d, questions).mastered)
        d = ProgressLogic.recordAnswer(d, "trade/1", true, day + 4)
        val summary = ProgressLogic.summary(d, questions)
        assertEquals(1, summary.mastered)
        assertEquals(1f, summary.mastery, 0.0001f)
    }

    @Test
    fun `flashcards move the box but not accuracy`() {
        var d = ProgressLogic.recordFlashcard(ProgressData(), "t/1", true, day)
        val s = d.stats.getValue("t/1")
        assertEquals(1, s.box)
        assertEquals(0, s.attempts)
        d = ProgressLogic.recordFlashcard(d, "t/1", false, day + 1)
        assertEquals(0, d.stats.getValue("t/1").box)
        assertEquals(2, d.dailyCounts.values.sum())
    }

    // ---- Streaks and daily counts ----

    @Test
    fun `day streak grows on consecutive days and resets after a gap`() {
        var d = ProgressData()
        d = ProgressLogic.recordActivity(d, day)
        d = ProgressLogic.recordActivity(d, day)
        assertEquals(1, d.dayStreak)
        d = ProgressLogic.recordActivity(d, day + 1)
        d = ProgressLogic.recordActivity(d, day + 2)
        assertEquals(3, d.dayStreak)
        assertEquals(3, ProgressLogic.currentDayStreak(d, day + 3)) // still alive the next day
        assertEquals(0, ProgressLogic.currentDayStreak(d, day + 4)) // missed a day
        d = ProgressLogic.recordActivity(d, day + 5)
        assertEquals(1, d.dayStreak)
        assertEquals(3, d.bestDayStreak)
    }

    @Test
    fun `daily counts only keep recent days`() {
        var d = ProgressData()
        d = ProgressLogic.recordActivity(d, day)
        d = ProgressLogic.recordActivity(d, day + ProgressData.DAILY_HISTORY_DAYS + 5)
        assertEquals(setOf(day + ProgressData.DAILY_HISTORY_DAYS + 5), d.dailyCounts.keys)
    }

    @Test
    fun `answer streak tracks the best run`() {
        var d = ProgressData()
        listOf(true, true, true, false, true).forEachIndexed { i, ok -> d = ProgressLogic.recordAnswer(d, "t/$i", ok, day) }
        assertEquals(1, d.answerStreak)
        assertEquals(3, d.bestAnswerStreak)
    }

    @Test
    fun `sessions count perfect quizzes and keep a capped history`() {
        var d = ProgressData()
        repeat(ProgressData.MAX_SESSIONS + 5) { i ->
            d = ProgressLogic.recordSession(d, SessionRecord("trade", "Smart", correct = if (i % 2 == 0) 10 else 7, total = 10, endedAtMillis = i.toLong(), durationSec = 60))
        }
        assertEquals(ProgressData.MAX_SESSIONS, d.sessions.size)
        assertEquals(28, d.perfectQuizzes)
        assertEquals((ProgressData.MAX_SESSIONS + 4).toLong(), d.sessions.first().endedAtMillis)
    }

    @Test
    fun `local days follow the time zone`() {
        val pst = TimeZone.getTimeZone("America/Los_Angeles")
        // 2026-01-01T07:30Z is 23:30 on Dec 31 in Los Angeles.
        val millis = 1_767_252_600_000L
        assertEquals(Days.epochDay(millis, TimeZone.getTimeZone("UTC")) - 1, Days.epochDay(millis, pst))
    }

    // ---- Choosing questions ----

    @Test
    fun `smart practice asks missed questions first, then unseen ones`() {
        val questions = (1..30).map { q("$it") }
        var d = ProgressData()
        // 1-20 answered correctly (not due again today), 21-25 missed, 26-30 never seen.
        (1..20).forEach { d = ProgressLogic.recordAnswer(d, "trade/$it", true, day) }
        (21..25).forEach { d = ProgressLogic.recordAnswer(d, "trade/$it", false, day) }
        val picked = StudyPlanner.pick(questions, d, StudyMode.Smart, day, Random(1)).map { it.id.toInt() }.toSet()
        assertEquals(StudyRules.PRACTICE_LENGTH, picked.size)
        assertEquals((21..30).toSet(), picked)
    }

    @Test
    fun `review only uses questions whose last answer was wrong`() {
        val questions = (1..5).map { q("$it") }
        var d = ProgressData()
        d = ProgressLogic.recordAnswer(d, "trade/1", false, day)
        d = ProgressLogic.recordAnswer(d, "trade/2", false, day)
        d = ProgressLogic.recordAnswer(d, "trade/2", true, day)
        d = ProgressLogic.recordAnswer(d, "trade/3", true, day)
        assertEquals(listOf("1"), StudyPlanner.pick(questions, d, StudyMode.Review, day).map { it.id })
        assertEquals(1, ProgressLogic.summary(d, questions).missed)
    }

    @Test
    fun `exam takes a fixed number of distinct questions`() {
        val questions = (1..100).map { q("$it") }
        val picked = StudyPlanner.pick(questions, ProgressData(), StudyMode.Exam, day, Random(3))
        assertEquals(StudyRules.EXAM_LENGTH, picked.size)
        assertEquals(StudyRules.EXAM_LENGTH, picked.map { it.id }.toSet().size)
    }

    @Test
    fun `shuffling options keeps the same correct answer`() {
        val random = Random(42)
        val positions = IntArray(4)
        repeat(400) {
            val original = q("x", correct = 1)
            val shuffled = StudyPlanner.shuffleOptions(original, random)
            assertEquals(original.correctAnswer, shuffled.correctAnswer)
            assertEquals(original.options.toSet(), shuffled.options.toSet())
            positions[shuffled.correctIndex]++
        }
        // The correct answer lands in every position, not always in B.
        assertTrue(positions.joinToString(), positions.all { it > 60 })
    }

    @Test
    fun `scoring and the pass mark`() {
        val questions = listOf(q("1", 0), q("2", 1), q("3", 2), q("4", 3))
        assertEquals(2, StudyPlanner.score(questions, listOf(0, 1, null, 0)))
        assertTrue(StudyPlanner.passed(7, 10))
        assertFalse(StudyPlanner.passed(139, 200)) // 69.5% is not a pass
        assertFalse(StudyPlanner.passed(0, 0))
        assertEquals(70, StudyPlanner.percent(7, 10))
    }

    @Test
    fun `due dates follow the box intervals`() {
        assertTrue(ProgressLogic.isDue(QuestionStat(), day))
        assertFalse(ProgressLogic.isDue(QuestionStat(box = 2, lastDay = day), day + 2))
        assertTrue(ProgressLogic.isDue(QuestionStat(box = 2, lastDay = day), day + 3))
    }

    // ---- Saving ----

    @Test
    fun `progress survives a save and load`() = runBlocking {
        var d = ProgressData()
        d = ProgressLogic.recordAnswer(d, "electrician/abc", true, day)
        d = ProgressLogic.recordSession(d, SessionRecord("electrician", "Exam", 20, 25, 123L, 900))
        val out = ByteArrayOutputStream()
        ProgressSerializer.writeTo(d, out)
        val back = ProgressSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
        assertEquals(d, back)
    }

    @Test(expected = androidx.datastore.core.CorruptionException::class)
    fun `a damaged progress file is reported as corrupt`() {
        runBlocking { ProgressSerializer.readFrom(ByteArrayInputStream("{not json".toByteArray())) }
    }
}
