package com.MatthewBaerg.certmaster.data

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Shape of each file in app/src/main/assets (one file per trade). */
data class CourseFile(
    val id: String,
    val title: String,
    val desc: String = "",
    val icon: String = "",
    val questions: List<QuestionFile> = emptyList(),
)

data class QuestionFile(
    val id: String = "",
    val text: String,
    val options: List<String>,
    val correctIndex: Int,
    val reasoning: String = "",
)

/** Everything the app can study, loaded once from the bundled files. */
data class Catalog(
    val courses: List<Course>,
    val questionsByCourse: Map<String, List<Question>>,
) {
    fun course(id: String?): Course? = courses.firstOrNull { it.id == id }
    fun questions(courseId: String): List<Question> = questionsByCourse[courseId].orEmpty()
    fun question(key: String): Question? {
        val courseId = key.substringBefore('/')
        val id = key.substringAfter('/')
        return questionsByCourse[courseId]?.firstOrNull { it.id == id }
    }
}

object QuestionParser {

    /**
     * Uses Android's built-in org.json: it's compiled into the system image, so
     * it parses the 1.6 MB of questions several times faster than library code
     * on an app's first launch (and in debug builds).
     */
    fun parse(text: String): CourseFile {
        val o = JSONObject(text)
        val questions = o.optJSONArray("questions")
        return CourseFile(
            id = o.getString("id"),
            title = o.getString("title"),
            desc = o.optString("desc"),
            icon = o.optString("icon"),
            questions = if (questions == null) emptyList() else List(questions.length()) { i ->
                val q = questions.getJSONObject(i)
                val opts = q.getJSONArray("options")
                QuestionFile(
                    id = q.optString("id"),
                    text = q.getString("text"),
                    options = List(opts.length()) { opts.getString(it) },
                    correctIndex = q.getInt("correctIndex"),
                    reasoning = q.optString("reasoning"),
                )
            },
        )
    }

    /** Turns parsed files into the app's models, dropping malformed questions. */
    fun buildCatalog(files: List<CourseFile>): Catalog {
        val byCourse = LinkedHashMap<String, List<Question>>()
        val courses = files.map { file ->
            val questions = file.questions.mapIndexedNotNull { index, q ->
                val valid = q.text.isNotBlank() && q.options.size >= 2 && q.correctIndex in q.options.indices
                if (!valid) return@mapIndexedNotNull null
                Question(
                    id = q.id.ifBlank { "q$index" },
                    courseId = file.id,
                    text = q.text.trim(),
                    options = q.options.map { it.trim() },
                    correctIndex = q.correctIndex,
                    explanation = q.reasoning.trim(),
                )
            }.distinctBy { it.id }
            byCourse[file.id] = questions
            Course(file.id, file.title, file.desc, file.icon, questions.size)
        }.sortedBy { it.title.lowercase() }
        return Catalog(courses, byCourse)
    }
}

/** Loads the bundled question files the first time they're needed. */
class QuestionBank(private val assets: AssetManager) {
    private val mutex = Mutex()
    @Volatile private var cached: Catalog? = null

    suspend fun catalog(): Catalog = cached ?: mutex.withLock {
        cached ?: withContext(Dispatchers.Default) {
            val names = assets.list("").orEmpty().filter { it.endsWith(".json") }
            val files = coroutineScope {
                names.map { name ->
                    async {
                        // Libraries can ship their own JSON assets; skip anything that isn't a trade file.
                        runCatching { assets.open(name).bufferedReader().use { QuestionParser.parse(it.readText()) } }
                            .getOrNull()
                            ?.takeIf { it.questions.isNotEmpty() }
                    }
                }.awaitAll().filterNotNull()
            }
            QuestionParser.buildCatalog(files)
        }.also { cached = it }
    }
}
