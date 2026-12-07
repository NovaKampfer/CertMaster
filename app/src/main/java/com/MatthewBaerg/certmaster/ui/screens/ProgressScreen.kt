package com.MatthewBaerg.certmaster.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.MatthewBaerg.certmaster.data.Days
import com.MatthewBaerg.certmaster.data.ProgressLogic
import com.MatthewBaerg.certmaster.data.StudyMode
import com.MatthewBaerg.certmaster.data.totalAttempts
import com.MatthewBaerg.certmaster.data.totalCorrect
import com.MatthewBaerg.certmaster.ui.AppViewModel
import com.MatthewBaerg.certmaster.ui.Screen
import com.MatthewBaerg.certmaster.ui.components.ProBadge
import com.MatthewBaerg.certmaster.ui.components.SectionHeader
import com.MatthewBaerg.certmaster.ui.components.SlimBar
import com.MatthewBaerg.certmaster.ui.components.StatTile
import com.MatthewBaerg.certmaster.ui.components.TradeBadge
import com.MatthewBaerg.certmaster.ui.components.WeekBars
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProgressScreen(vm: AppViewModel, outer: PaddingValues) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val catalog = vm.catalog ?: return
    val today = Days.today()
    val attempts = progress.totalAttempts
    val accuracy = if (attempts == 0) null else progress.totalCorrect * 100 / attempts

    val week = remember(progress, today) {
        val fmt = SimpleDateFormat("EEEEE", Locale.getDefault())
        (6 downTo 0).map { back ->
            val day = today - back
            ProgressLogic.studiedOn(progress, day) to fmt.format(Date(Days.startMillis(day)))
        }
    }
    val trades = remember(progress, catalog) {
        catalog.courses
            .map { it to ProgressLogic.summary(progress, catalog.questions(it.id)) }
            .filter { it.second.seen > 0 }
            .sortedByDescending { it.second.mastery }
    }
    val selected = vm.selectedCourse(settings)
    val toughest = remember(progress, selected) {
        selected?.let { ProgressLogic.toughest(progress, catalog.questions(it.id), 5) }.orEmpty()
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = outer.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.statusBarsPadding(),
    ) {
        item { Text("Your progress", style = MaterialTheme.typography.headlineMedium) }

        if (attempts == 0 && progress.dailyCounts.isEmpty()) {
            item { EmptyProgress { vm.startQuiz(StudyMode.Smart) } }
            return@LazyColumn
        }

        item {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    Icons.Rounded.LocalFireDepartment,
                    "${ProgressLogic.currentDayStreak(progress, today)}",
                    "Day streak · best ${progress.bestDayStreak}",
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    tint = Color(0xFFE8590C),
                )
                StatTile(
                    Icons.Rounded.Quiz,
                    "$attempts",
                    "Questions answered",
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
        item {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    Icons.Rounded.TrackChanges,
                    accuracy?.let { "$it%" } ?: "–",
                    "Overall accuracy",
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                StatTile(
                    Icons.Rounded.EmojiEvents,
                    "${progress.bestAnswerStreak}",
                    "Most correct in a row",
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        item {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Last 7 days", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text(
                            "${week.sumOf { it.first }} questions · goal ${settings.dailyGoal}/day",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    WeekBars(week.map { it.first }, week.map { it.second }, settings.dailyGoal)
                }
            }
        }

        if (!settings.isPro) {
            item { LockedInsights { vm.open(Screen.Paywall) } }
            return@LazyColumn
        }

        item { SectionHeader("Trades") }
        items(trades, key = { it.first.id }) { (course, s) ->
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    TradeBadge(course.iconKey, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(course.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${(s.mastery * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(6.dp))
                        SlimBar(s.mastery, height = 6.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${s.mastered}/${s.total} mastered · ${s.seen} seen" + (s.accuracy?.let { " · ${(it * 100).toInt()}% correct" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (toughest.isNotEmpty() && selected != null) {
            item {
                SectionHeader("Toughest in ${selected.title}")
            }
            items(toughest.size) { i ->
                val (q, stat) = toughest[i]
                Column {
                    AnswerReview(number = i + 1, question = q, answer = null, startExpanded = false, showResult = false)
                    Text(
                        "Right ${stat.correct} of ${stat.attempts} times",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 14.dp, top = 4.dp),
                    )
                }
            }
        }

        if (progress.sessions.isNotEmpty()) {
            item { SectionHeader("Recent sessions") }
            items(progress.sessions.take(10)) { r ->
                val title = catalog.course(r.courseId)?.title ?: r.courseId
                val mode = StudyMode.entries.firstOrNull { it.name == r.mode }?.label ?: r.mode
                val pct = if (r.total == 0) 0 else r.correct * 100 / r.total
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("$mode · $title", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(r.endedAtMillis)) +
                                    " · " + formatDuration(r.durationSec),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("${r.correct}/${r.total}", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(8.dp))
                        Text("$pct%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyProgress(onStart: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Insights, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text("No progress yet", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Answer a few questions and your streak, accuracy and mastery show up here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onStart) { Text("Start practicing") }
        }
    }
}

@Composable
private fun LockedInsights(onUpgrade: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Detailed insights", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.width(8.dp))
                ProBadge()
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "See mastery for every trade, the questions you miss most, and your session history.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onUpgrade) { Text("See Pro") }
        }
    }
}
