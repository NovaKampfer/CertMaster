package com.MatthewBaerg.certmaster.ui

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.MatthewBaerg.certmaster.BuildConfig
import com.MatthewBaerg.certmaster.CertMasterApplication
import com.MatthewBaerg.certmaster.data.Catalog
import com.MatthewBaerg.certmaster.data.Course
import com.MatthewBaerg.certmaster.data.Days
import com.MatthewBaerg.certmaster.data.ProgressData
import com.MatthewBaerg.certmaster.data.ProgressLogic
import com.MatthewBaerg.certmaster.data.SessionRecord
import com.MatthewBaerg.certmaster.data.Settings
import com.MatthewBaerg.certmaster.data.StudyMode
import com.MatthewBaerg.certmaster.data.StudyPlanner
import com.MatthewBaerg.certmaster.data.StudyRules
import com.MatthewBaerg.certmaster.data.ThemeMode
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Tab { Study, Progress, Settings }

sealed interface Screen {
    data object Main : Screen
    data object TradePicker : Screen
    data object Quiz : Screen
    data object Exam : Screen
    data object Results : Screen
    data object Flashcards : Screen
    data object Paywall : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as CertMasterApplication).container
    val billing = container.billing
    val ads = container.ads

    val settings: StateFlow<Settings> =
        container.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val progress: StateFlow<ProgressData> =
        container.progress.data.stateIn(viewModelScope, SharingStarted.Eagerly, ProgressData())

    var catalog by mutableStateOf<Catalog?>(null)
        private set

    /** Navigation: a simple back stack of screens. */
    val backStack = mutableStateListOf<Screen>()
    val screen: Screen? get() = backStack.lastOrNull()
    var tab by mutableStateOf(Tab.Study)

    var quiz by mutableStateOf<QuizSession?>(null)
        private set
    var flashcards by mutableStateOf<FlashcardSession?>(null)
        private set

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            val started = SystemClock.elapsedRealtime()
            // Load the questions while the saved progress and settings are read.
            val loading = async { container.questionBank.catalog() }
            container.progress.importLegacyIfNeeded()
            val s = container.settings.settings.first()
            val loaded = loading.await()
            if (BuildConfig.DEBUG) Log.i("CertMaster", "Startup data ready in ${SystemClock.elapsedRealtime() - started} ms")
            catalog = loaded
            backStack.clear()
            backStack += if (s.hasOnboarded && loaded.course(s.selectedCourseId) != null) Screen.Main else Screen.TradePicker
        }
    }

    // ---- Navigation ----

    fun open(screen: Screen) {
        backStack += screen
    }

    /** Returns false when there's nothing to go back to (the system then closes the app). */
    fun back(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    private fun replaceTop(screen: Screen) {
        if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex)
        backStack += screen
    }

    fun home() {
        backStack.clear()
        backStack += Screen.Main
        tab = Tab.Study
        quiz = null
        flashcards = null
    }

    // ---- Trades ----

    fun selectedCourse(s: Settings = settings.value): Course? {
        val c = catalog ?: return null
        return c.course(s.selectedCourseId) ?: c.courses.firstOrNull()
    }

    fun chooseCourse(course: Course) {
        viewModelScope.launch { container.settings.selectCourse(course.id) }
        backStack.clear()
        backStack += Screen.Main
        tab = Tab.Study
    }

    // ---- Quizzes ----

    fun startQuiz(mode: StudyMode) {
        val c = catalog ?: return
        val course = selectedCourse() ?: return
        if (mode == StudyMode.Exam && !settings.value.isPro) {
            open(Screen.Paywall)
            return
        }
        val picked = StudyPlanner.pick(c.questions(course.id), progress.value, mode, Days.today())
        if (picked.isEmpty()) {
            _messages.tryEmit(if (mode == StudyMode.Review) "No missed questions to review. Nice work!" else "No questions available.")
            return
        }
        quiz = QuizSession(
            course = course,
            mode = mode,
            questions = picked.map { StudyPlanner.shuffleOptions(it) },
            startedAtMillis = System.currentTimeMillis(),
            timeLimitSec = if (mode == StudyMode.Exam) StudyRules.EXAM_MINUTES * 60 else null,
        )
        val target = if (mode == StudyMode.Exam) Screen.Exam else Screen.Quiz
        if (screen == Screen.Results) replaceTop(target) else open(target)
    }

    /** Practice: records the answer straight away. Exam: just remembers the choice. */
    fun answer(option: Int) {
        val s = quiz ?: return
        if (s.isFinished) return
        if (!s.isExam && s.answers[s.index] != null) return
        s.answers[s.index] = option
        if (!s.isExam) {
            val q = s.current
            val correct = option == q.correctIndex
            viewModelScope.launch { container.progress.update { ProgressLogic.recordAnswer(it, q.key, correct, Days.today()) } }
        }
    }

    fun goTo(index: Int) {
        val s = quiz ?: return
        s.index = index.coerceIn(0, s.questions.lastIndex)
    }

    fun next() {
        val s = quiz ?: return
        if (s.isLast) finishQuiz() else s.index++
    }

    fun toggleFlag() {
        val s = quiz ?: return
        s.flagged[s.index] = !s.flagged[s.index]
    }

    fun finishQuiz(timedOut: Boolean = false) {
        val s = quiz ?: return
        if (s.isFinished) return
        s.timedOut = timedOut
        s.finishedAtMillis = System.currentTimeMillis()
        val today = Days.today()
        // Practice answers were saved as they happened; a quiz ended early only keeps the answered part.
        val answered = s.questions.indices.filter { s.answers[it] != null || s.isExam }
        viewModelScope.launch {
            container.progress.update { data ->
                var d = data
                if (s.isExam) {
                    s.questions.forEachIndexed { i, q ->
                        d = ProgressLogic.recordAnswer(d, q.key, s.answers[i] == q.correctIndex, today)
                    }
                }
                if (answered.isNotEmpty()) {
                    d = ProgressLogic.recordSession(
                        d,
                        SessionRecord(
                            courseId = s.course.id,
                            mode = s.mode.name,
                            correct = answered.count { s.answers[it] == s.questions[it].correctIndex },
                            total = answered.size,
                            endedAtMillis = s.finishedAtMillis ?: System.currentTimeMillis(),
                            durationSec = s.durationSec,
                        ),
                    )
                }
                d
            }
        }
        if (screen == Screen.Quiz || screen == Screen.Exam) replaceTop(Screen.Results)
    }

    /** Leaving a practice quiz part-way: keep what was answered and go home. */
    fun abandonQuiz() {
        val s = quiz
        if (s != null && !s.isExam && s.answeredCount > 0) finishQuiz()
        home()
    }

    // ---- Flashcards ----

    fun startFlashcards() {
        val c = catalog ?: return
        val course = selectedCourse() ?: return
        val cards = StudyPlanner.pick(c.questions(course.id), progress.value, StudyMode.Flashcards, Days.today())
        if (cards.isEmpty()) return
        flashcards = FlashcardSession(course, cards)
        open(Screen.Flashcards)
    }

    /** Returns true when an ad break is due (free users, every N cards). */
    fun gradeFlashcard(knewIt: Boolean): Boolean {
        val f = flashcards ?: return false
        val q = f.current
        viewModelScope.launch { container.progress.update { ProgressLogic.recordFlashcard(it, q.key, knewIt, Days.today()) } }
        f.reviewed++
        if (knewIt) f.knew++
        if (f.index < f.cards.lastIndex) {
            f.index++
            f.flipped = false
        } else {
            f.done = true
        }
        return !settings.value.isPro && f.reviewed % StudyRules.FLASHCARDS_PER_AD == 0
    }

    // ---- Settings ----

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { container.settings.setTheme(mode) }
    fun setDailyGoal(goal: Int) = viewModelScope.launch { container.settings.setDailyGoal(goal) }
    fun setDebugPremium(on: Boolean) = viewModelScope.launch { container.settings.setDebugPremium(on) }
    fun resetProgress() = viewModelScope.launch {
        container.progress.reset()
        _messages.tryEmit("Progress reset.")
    }
}
