package com.MatthewBaerg.certmaster.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.MatthewBaerg.certmaster.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

/** Same file name as version 1.x, so upgrading keeps the saved trade and Pro status. */
val Context.appPrefs: DataStore<Preferences> by preferencesDataStore(name = "certmaster_user_prefs")

enum class ThemeMode(val label: String) { System("System"), Light("Light"), Dark("Dark") }

data class Settings(
    val loaded: Boolean = false,
    /** Last known Pro status from Google Play, cached so it works offline. */
    val premium: Boolean = false,
    val planName: String = "Free",
    /** Debug builds only: pretend to be Pro without buying. Ignored in release builds. */
    val debugPremium: Boolean = false,
    val selectedCourseId: String? = null,
    val hasOnboarded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.System,
    val dailyGoal: Int = StudyRules.DEFAULT_DAILY_GOAL,
) {
    val isPro: Boolean get() = premium || (BuildConfig.DEBUG && debugPremium)
}

class SettingsRepository(private val prefs: DataStore<Preferences>) {
    private companion object {
        const val LEGACY_DEV_PLAN = "Developer Plan"
    }

    private object Keys {
        val PREMIUM = booleanPreferencesKey("is_premium")
        val PLAN_NAME = stringPreferencesKey("active_plan_name")
        val DEBUG_PREMIUM = booleanPreferencesKey("debug_premium")
        val SELECTED_COURSE = stringPreferencesKey("selected_course_id")
        val HAS_ONBOARDED = booleanPreferencesKey("has_onboarded")
        val THEME = stringPreferencesKey("theme_mode")
        val DAILY_GOAL = intPreferencesKey("daily_goal")

        // Written by version 1.x; read once to carry the counters over.
        val LEGACY_LONGEST_STREAK = intPreferencesKey("longest_streak_correct_answers")
        val LEGACY_PERFECT_QUIZZES = intPreferencesKey("perfect_quizzes_count")
    }

    val settings: Flow<Settings> = prefs.data.map { p ->
        Settings(
            loaded = true,
            // Version 1.x had an "Activate Premium (Dev)" button in release builds that saved
            // "Developer Plan". That was never a purchase, so it doesn't count as Pro.
            premium = (p[Keys.PREMIUM] ?: false) && p[Keys.PLAN_NAME] != LEGACY_DEV_PLAN,
            planName = p[Keys.PLAN_NAME]?.takeUnless { it == "Free Tier" } ?: "Free",
            debugPremium = p[Keys.DEBUG_PREMIUM] ?: false,
            selectedCourseId = p[Keys.SELECTED_COURSE],
            hasOnboarded = p[Keys.HAS_ONBOARDED] ?: false,
            themeMode = ThemeMode.entries.firstOrNull { it.name == p[Keys.THEME] } ?: ThemeMode.System,
            dailyGoal = p[Keys.DAILY_GOAL] ?: StudyRules.DEFAULT_DAILY_GOAL,
        )
    }

    suspend fun setPremium(active: Boolean, planName: String) = prefs.edit {
        it[Keys.PREMIUM] = active
        it[Keys.PLAN_NAME] = if (active) planName else "Free"
    }

    suspend fun setDebugPremium(on: Boolean) = prefs.edit { it[Keys.DEBUG_PREMIUM] = on }

    suspend fun selectCourse(courseId: String) = prefs.edit {
        it[Keys.SELECTED_COURSE] = courseId
        it[Keys.HAS_ONBOARDED] = true
    }

    suspend fun setTheme(mode: ThemeMode) = prefs.edit { it[Keys.THEME] = mode.name }

    suspend fun setDailyGoal(goal: Int) = prefs.edit { it[Keys.DAILY_GOAL] = goal }

    suspend fun legacyCounters(): Pair<Int, Int> {
        val p = prefs.data.first()
        return (p[Keys.LEGACY_LONGEST_STREAK] ?: 0) to (p[Keys.LEGACY_PERFECT_QUIZZES] ?: 0)
    }
}

/** Stores [ProgressData] as JSON in the app's private files (included in Android backup). */
class ProgressRepository(context: Context, scope: CoroutineScope, private val settings: SettingsRepository) {
    private val store: DataStore<ProgressData> = DataStoreFactory.create(
        serializer = ProgressSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { ProgressData() },
        scope = scope,
        produceFile = { context.dataStoreFile("progress.json") },
    )

    val data: Flow<ProgressData> = store.data

    suspend fun update(transform: (ProgressData) -> ProgressData) {
        store.updateData(transform)
    }

    /** Copies the best answer streak and perfect-quiz count from version 1.x, once. */
    suspend fun importLegacyIfNeeded() {
        if (store.data.first().legacyImported) return
        val (longestStreak, perfectQuizzes) = settings.legacyCounters()
        store.updateData {
            if (it.legacyImported) it else it.copy(
                bestAnswerStreak = maxOf(it.bestAnswerStreak, longestStreak),
                perfectQuizzes = it.perfectQuizzes + perfectQuizzes,
                legacyImported = true,
            )
        }
    }

    suspend fun reset() {
        store.updateData { ProgressData(legacyImported = true) }
    }
}

object ProgressSerializer : Serializer<ProgressData> {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    override val defaultValue = ProgressData()

    override suspend fun readFrom(input: InputStream): ProgressData = try {
        json.decodeFromString(ProgressData.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Progress file is unreadable", e)
    } catch (e: IllegalArgumentException) {
        throw CorruptionException("Progress file is unreadable", e)
    }

    override suspend fun writeTo(t: ProgressData, output: OutputStream) {
        output.write(json.encodeToString(ProgressData.serializer(), t).encodeToByteArray())
    }
}
