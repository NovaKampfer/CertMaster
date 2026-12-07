package com.MatthewBaerg.certmaster.data

/** One trade (certification) the app has a question bank for. */
data class Course(
    val id: String,
    val title: String,
    val subtitle: String,
    val iconKey: String,
    val questionCount: Int,
)

/**
 * One multiple-choice question.
 *
 * Question ids are only unique inside a course (several trades reuse ids such
 * as "new_001"), so progress is stored under [key] = "courseId/questionId".
 */
data class Question(
    val id: String,
    val courseId: String,
    val text: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
) {
    val key: String get() = "$courseId/$id"
    val correctAnswer: String get() = options[correctIndex]
}

/** The ways a user can study. */
enum class StudyMode(val label: String, val recordsAnswers: Boolean) {
    Smart("Smart practice", true),
    Review("Review mistakes", true),
    Exam("Timed exam", true),
    Flashcards("Flashcards", false),
}

/** The numbers behind the study modes, in one place so they're easy to tune. */
object StudyRules {
    const val PRACTICE_LENGTH = 10
    const val REVIEW_LENGTH = 20
    const val EXAM_LENGTH = 25
    const val EXAM_MINUTES = 30
    const val PASS_PERCENT = 70

    /** A question counts as mastered once it reaches this box (3 spaced correct answers). */
    const val MASTERED_BOX = 3
    const val MAX_BOX = 5

    /** Days to wait before a question in box N is due again. */
    val BOX_INTERVAL_DAYS = intArrayOf(0, 1, 3, 7, 14, 30)

    val DAILY_GOAL_CHOICES = listOf(10, 20, 30, 50)
    const val DEFAULT_DAILY_GOAL = 20

    /** Free users see an interstitial ad after this many flashcards. */
    const val FLASHCARDS_PER_AD = 20
}
