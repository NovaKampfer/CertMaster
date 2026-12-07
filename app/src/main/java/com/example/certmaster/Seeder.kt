package com.MatthewBaerg.certmaster

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicInteger

class Seeder(private val db: FirebaseFirestore, private val context: Context) {

    suspend fun exportCoursesToSeparateJsonFiles(onResult: (String) -> Unit) {
        withContext(Dispatchers.IO) {
            try {
                val coursesSnapshot = db.collection("courses").get().await()
                if (coursesSnapshot.isEmpty) {
                    withContext(Dispatchers.Main) { onResult("No courses found to export.") }
                    return@withContext
                }

                val totalCourses = coursesSnapshot.size()
                val successCounter = AtomicInteger(0)
                val errorCounter = AtomicInteger(0)
                val exportDir = File(context.getExternalFilesDir(null), "exports")
                if (!exportDir.exists()) {
                    exportDir.mkdirs()
                }

                coursesSnapshot.documents.forEach { courseDoc ->
                    val courseId = courseDoc.id
                    val courseData = courseDoc.data ?: emptyMap()
                    val courseJson = JSONObject(courseData)
                    courseJson.put("id", courseId)

                    try {
                        val questionsSnapshot = db.collection("courses").document(courseId).collection("questions").get().await()
                        val questionsArray = JSONArray()
                        questionsSnapshot.documents.forEach { questionDoc ->
                            val questionData = questionDoc.data ?: emptyMap()
                            val questionJson = JSONObject(questionData)
                            questionJson.put("id", questionDoc.id)
                            questionsArray.put(questionJson)
                        }
                        courseJson.put("questions", questionsArray)

                        val courseTitle = courseDoc.getString("title")?.replace(Regex("[^a-zA-Z0-9]"), "_") ?: courseId
                        val fileName = "${courseTitle}.json"
                        val file = File(exportDir, fileName)
                        file.writeText(courseJson.toString(2))
                        Log.d("Export", "Successfully exported to ${file.absolutePath}")
                        successCounter.incrementAndGet()

                    } catch (e: Exception) {
                        Log.e("Export", "Failed to get questions for $courseId", e)
                        errorCounter.incrementAndGet()
                    }
                }
                val message = "Export complete to '${exportDir.absolutePath}'. Success: ${successCounter.get()}, Failed: ${errorCounter.get()}."
                withContext(Dispatchers.Main) { onResult(message) }
            } catch (e: Exception) {
                Log.e("Export", "Failed to fetch courses", e)
                withContext(Dispatchers.Main) { onResult("Failed to fetch courses: ${e.message}") }
            }
        }
    }

    suspend fun clearDatabase(onResult: (String) -> Unit) {
        withContext(Dispatchers.IO) {
            try {
                val coursesSnapshot = db.collection("courses").get().await()
                if (coursesSnapshot.isEmpty) {
                    withContext(Dispatchers.Main) { onResult("Database is already empty.") }
                    return@withContext
                }
                val batch = db.batch()
                coursesSnapshot.documents.forEach { courseDoc ->
                    val questionsSnapshot = db.collection("courses").document(courseDoc.id).collection("questions").get().await()
                    questionsSnapshot.documents.forEach { questionDoc ->
                        batch.delete(questionDoc.reference)
                    }
                    batch.delete(courseDoc.reference)
                }
                batch.commit().await()
                withContext(Dispatchers.Main) { onResult("Database cleared successfully.") }
            } catch (e: Exception) {
                Log.e("Seeder", "Error clearing database", e)
                withContext(Dispatchers.Main) { onResult("Error clearing database: ${e.message}") }
            }
        }
    }

    suspend fun importCoursesFromUris(uris: List<Uri>, onResult: (String) -> Unit) {
        withContext(Dispatchers.IO) {
            val successCount = AtomicInteger(0)
            val errorCount = AtomicInteger(0)

            uris.forEach { uri ->
                try {
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        BufferedReader(InputStreamReader(inputStream)).use { reader ->
                            val jsonString = reader.readText()
                            importCourseFromJson(jsonString)
                            successCount.incrementAndGet()
                        }
                    }
                } catch (e: Exception) {
                    Log.e("Import", "Error importing file: $uri", e)
                    errorCount.incrementAndGet()
                }
            }
            withContext(Dispatchers.Main) {
                onResult("Import complete. Success: ${successCount.get()}, Failed: ${errorCount.get()}.")
            }
        }
    }

    suspend fun seedDatabaseFromAssets(onResult: (String) -> Unit) {
        withContext(Dispatchers.IO) {
            try {
                val assetManager = context.assets
                // List files in the root asset folder
                val allFiles = assetManager.list("") ?: emptyArray()
                
                // Filter for JSON files
                val jsonFiles = allFiles.filter { it.endsWith(".json") }

                if (jsonFiles.isEmpty()) {
                    val allFilesString = if (allFiles.isNotEmpty()) allFiles.joinToString(", ") else "Empty"
                    withContext(Dispatchers.Main) { 
                        onResult("No .json files found in root assets folder. Files found: [$allFilesString]") 
                    }
                    return@withContext
                }

                val successCount = AtomicInteger(0)
                val errorCount = AtomicInteger(0)

                jsonFiles.forEach { fileName ->
                    try {
                        val jsonString = assetManager.open(fileName).bufferedReader().use { it.readText() }
                        importCourseFromJson(jsonString)
                        successCount.incrementAndGet()
                    } catch (e: Exception) {
                        Log.e("Seeder", "Error seeding file: $fileName", e)
                        errorCount.incrementAndGet()
                    }
                }
                withContext(Dispatchers.Main) {
                    onResult("Seeding complete. Uploaded: ${successCount.get()}, Errors: ${errorCount.get()}.")
                }

            } catch (e: IOException) {
                withContext(Dispatchers.Main) { onResult("Error accessing assets: ${e.message}") }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { onResult("An unexpected error occurred: ${e.message}") }
            }
        }
    }

    private suspend fun importCourseFromJson(jsonString: String) {
        val courseJson = JSONObject(jsonString)
        val courseId = courseJson.optString("id").takeIf { it.isNotEmpty() } ?: courseJson.optString("title").replace(" ", "_")

        val courseData = courseJson.toMap()
        val questions = courseJson.optJSONArray("questions")
        courseData.remove("questions") // Don't store questions array in the main course doc
        courseData.remove("id") // Don't store the id in the doc body

        val batch = db.batch()
        val courseRef = db.collection("courses").document(courseId)
        batch.set(courseRef, courseData)

        questions?.let {
            for (i in 0 until it.length()) {
                val questionJson = it.getJSONObject(i)
                val questionId = questionJson.optString("id").takeIf { id -> id.isNotEmpty() } ?: db.collection("courses").document().id
                val questionData = questionJson.toMap()
                questionData.remove("id")

                val questionRef = courseRef.collection("questions").document(questionId)
                batch.set(questionRef, questionData)
            }
        }
        batch.commit().await()
    }
}

fun JSONObject.toMap(): MutableMap<String, Any> {
    val map = mutableMapOf<String, Any>()
    val keysItr = keys()
    while (keysItr.hasNext()) {
        val key = keysItr.next()
        var value = get(key)
        when (value) {
            is JSONArray -> value = value.toList()
            is JSONObject -> value = value.toMap()
            JSONObject.NULL -> continue
        }
        map[key] = value
    }
    return map
}

fun JSONArray.toList(): List<Any> {
    val list = mutableListOf<Any>()
    for (i in 0 until length()) {
        var value = get(i)
        when (value) {
            is JSONArray -> value = value.toList()
            is JSONObject -> value = value.toMap()
        }
        list.add(value)
    }
    return list
}