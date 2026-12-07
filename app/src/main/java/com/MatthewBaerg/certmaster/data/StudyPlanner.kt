package com.MatthewBaerg.certmaster.data

import kotlin.random.Random

/** Chooses which questions a session uses. Pure, so it's unit-tested. */
object StudyPlanner {

    /**
     * Lower number = asked sooner. Missed questions come first, then ones the
     * user has never seen, then ones due for review (weakest box first), and
     * finally ones that aren't due yet.
     */
    fun priority(stat: QuestionStat?, today: Long): Int = when {
        stat == null -> 1
        stat.attempts > 0 && !stat.lastCorrect -> 0
        stat.attempts == 0 && stat.box == 0 -> 1
        ProgressLogic.isDue(stat, today) -> 2 + stat.box
        else -> 10 + stat.box
    }

    /** Orders [questions] by [priority], shuffling within each priority level. */
    fun prioritized(questions: List<Question>, progress: ProgressData, today: Long, random: Random): List<Question> =
        questions
            .map { it to priority(progress.stats[it.key], today) + random.nextDouble() }
            .sortedBy { it.second }
            .map { it.first }

    fun missed(questions: List<Question>, progress: ProgressData): List<Question> =
        questions.filter { q -> progress.stats[q.key]?.let { it.attempts > 0 && !it.lastCorrect } == true }

    fun pick(
        questions: List<Question>,
        progress: ProgressData,
        mode: StudyMode,
        today: Long,
        random: Random = Random.Default,
    ): List<Question> = when (mode) {
        StudyMode.Smart -> prioritized(questions, progress, today, random).take(StudyRules.PRACTICE_LENGTH).shuffled(random)
        StudyMode.Review -> missed(questions, progress).shuffled(random).take(StudyRules.REVIEW_LENGTH)
        StudyMode.Exam -> questions.shuffled(random).take(StudyRules.EXAM_LENGTH)
        StudyMode.Flashcards -> prioritized(questions, progress, today, random)
    }

    /**
     * Shuffles the answer options. 49% of the bundled questions have the
     * answer in position B and only 2% in D, so a fixed order would let
     * people score well by guessing the position.
     */
    fun shuffleOptions(question: Question, random: Random = Random.Default): Question {
        val order = question.options.indices.shuffled(random)
        return question.copy(
            options = order.map { question.options[it] },
            correctIndex = order.indexOf(question.correctIndex),
        )
    }

    /** Practice and exam results: how many answers match. */
    fun score(questions: List<Question>, answers: List<Int?>): Int =
        questions.indices.count { i -> answers.getOrNull(i) == questions[i].correctIndex }

    fun percent(correct: Int, total: Int): Int = if (total == 0) 0 else (correct * 100 + total / 2) / total

    /** Exact comparison, so 69.5% is a fail rather than rounding up to a pass. */
    fun passed(correct: Int, total: Int): Boolean = total > 0 && correct * 100 >= StudyRules.PASS_PERCENT * total
}
