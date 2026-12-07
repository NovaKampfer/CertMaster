package com.MatthewBaerg.certmaster.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.MatthewBaerg.certmaster.data.Course
import com.MatthewBaerg.certmaster.data.Question
import com.MatthewBaerg.certmaster.data.StudyMode
import com.MatthewBaerg.certmaster.data.StudyPlanner

/**
 * One quiz or exam in progress. In practice modes each answer is revealed at
 * once; in an exam nothing is revealed until the user submits.
 */
class QuizSession(
    val course: Course,
    val mode: StudyMode,
    val questions: List<Question>,
    val startedAtMillis: Long,
    /** Exams only. */
    val timeLimitSec: Int? = null,
) {
    val answers = mutableStateListOf<Int?>().apply { repeat(questions.size) { add(null) } }
    val flagged = mutableStateListOf<Boolean>().apply { repeat(questions.size) { add(false) } }
    var index by mutableIntStateOf(0)
    var finishedAtMillis by mutableStateOf<Long?>(null)
    var timedOut by mutableStateOf(false)

    val isExam: Boolean get() = mode == StudyMode.Exam
    val current: Question get() = questions[index]
    val total: Int get() = questions.size
    val isLast: Boolean get() = index == questions.lastIndex
    val answeredCount: Int get() = answers.count { it != null }
    val correctCount: Int get() = StudyPlanner.score(questions, answers)
    val isRevealed: Boolean get() = !isExam && answers[index] != null
    val isFinished: Boolean get() = finishedAtMillis != null

    val durationSec: Int
        get() = (((finishedAtMillis ?: System.currentTimeMillis()) - startedAtMillis) / 1000).toInt()

    fun remainingSec(now: Long = System.currentTimeMillis()): Int? =
        timeLimitSec?.let { (it - ((now - startedAtMillis) / 1000).toInt()).coerceAtLeast(0) }
}

/** A run through the flashcards for one trade. */
class FlashcardSession(val course: Course, val cards: List<Question>) {
    var index by mutableIntStateOf(0)
    var flipped by mutableStateOf(false)
    var knew by mutableIntStateOf(0)
    var reviewed by mutableIntStateOf(0)
    var done by mutableStateOf(false)

    val current: Question get() = cards[index]
}
