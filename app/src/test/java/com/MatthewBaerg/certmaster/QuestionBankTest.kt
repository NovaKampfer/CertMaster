package com.MatthewBaerg.certmaster

import com.MatthewBaerg.certmaster.data.Catalog
import com.MatthewBaerg.certmaster.data.QuestionParser
import com.MatthewBaerg.certmaster.ui.components.tradeIcon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** Checks every bundled question file, so a bad edit to the content fails the build. */
class QuestionBankTest {

    companion object {
        private lateinit var files: List<Pair<String, com.MatthewBaerg.certmaster.data.CourseFile>>
        private lateinit var catalog: Catalog

        @BeforeClass
        @JvmStatic
        fun load() {
            val dir = listOf("src/main/assets", "app/src/main/assets").map(::File).first { it.isDirectory }
            files = dir.listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }
                .map { it.name to QuestionParser.parse(it.readText()) }
            catalog = QuestionParser.buildCatalog(files.map { it.second })
        }
    }

    @Test
    fun `all 31 trades load`() {
        assertEquals(31, files.size)
        assertEquals(31, catalog.courses.size)
        assertEquals("course ids are unique", files.size, files.map { it.second.id }.toSet().size)
    }

    @Test
    fun `every question is well formed`() {
        val problems = mutableListOf<String>()
        for ((name, course) in files) {
            course.questions.forEachIndexed { i, q ->
                val where = "$name #$i"
                if (q.id.isBlank()) problems += "$where has no id"
                if (q.text.isBlank()) problems += "$where has no text"
                if (q.options.size < 2) problems += "$where has ${q.options.size} options"
                if (q.correctIndex !in q.options.indices) problems += "$where correctIndex ${q.correctIndex} out of range"
                if (q.options.any { it.isBlank() }) problems += "$where has a blank option"
                if (q.options.map { it.trim().lowercase() }.toSet().size != q.options.size) problems += "$where repeats an option"
                if (q.reasoning.isBlank()) problems += "$where has no explanation"
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun `question ids are unique within each trade`() {
        for ((name, course) in files) {
            val ids = course.questions.map { it.id }
            assertEquals("duplicate ids in $name", ids.size, ids.toSet().size)
        }
        // Progress keys (trade/id) are unique across the whole app.
        val keys = catalog.questionsByCourse.values.flatten().map { it.key }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun `no question is dropped when building the catalog`() {
        assertEquals(files.sumOf { it.second.questions.size }, catalog.questionsByCourse.values.sumOf { it.size })
    }

    @Test
    fun `every trade has a matching icon`() {
        for ((name, course) in files) {
            assertNotEquals("$name icon '${course.icon}' has no mapping", Icons.Rounded.Build, tradeIcon(course.icon))
        }
    }

    @Test
    fun `catalog looks up questions by key`() {
        val q = catalog.questionsByCourse.getValue("electrician").first()
        assertEquals(q, catalog.question(q.key))
    }
}
