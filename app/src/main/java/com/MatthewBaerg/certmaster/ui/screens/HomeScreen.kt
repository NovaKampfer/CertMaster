package com.MatthewBaerg.certmaster.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.MatthewBaerg.certmaster.data.Days
import com.MatthewBaerg.certmaster.data.ProgressLogic
import com.MatthewBaerg.certmaster.data.StudyMode
import com.MatthewBaerg.certmaster.data.StudyRules
import com.MatthewBaerg.certmaster.ui.AppViewModel
import com.MatthewBaerg.certmaster.ui.Screen
import com.MatthewBaerg.certmaster.ui.components.ProBadge
import com.MatthewBaerg.certmaster.ui.components.ProEmblem
import com.MatthewBaerg.certmaster.ui.components.ProgressRing
import com.MatthewBaerg.certmaster.ui.components.SectionHeader
import com.MatthewBaerg.certmaster.ui.components.SlimBar
import com.MatthewBaerg.certmaster.ui.components.TradeBadge
import com.MatthewBaerg.certmaster.ui.theme.CertTheme
import java.util.Calendar

@Composable
fun HomeScreen(vm: AppViewModel, outer: PaddingValues) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val course = vm.selectedCourse(settings) ?: return
    val questions = vm.catalog?.questions(course.id).orEmpty()
    val summary = remember(progress, course.id) { ProgressLogic.summary(progress, questions) }
    val today = Days.today()
    val streak = ProgressLogic.currentDayStreak(progress, today)
    val doneToday = ProgressLogic.studiedOn(progress, today)

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = outer.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.statusBarsPadding(),
    ) {
        item {
            Column(Modifier.padding(top = 16.dp)) {
                Text(greeting(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Surface(
                        onClick = { vm.open(Screen.TradePicker) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .semantics { contentDescription = "Current trade: ${course.title}. Change trade" },
                    ) {
                        Row(Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            TradeBadge(course.iconKey, size = 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                course.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Icon(Icons.Rounded.KeyboardArrowDown, null)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    StreakPill(streak)
                }
            }
        }

        item { HeroCard(vm, course.title, course.subtitle, summary.mastery, summary.mastered, summary.total, summary.accuracy, doneToday, settings.dailyGoal) }

        item { SectionHeader("Study modes") }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeCard(
                    title = "Review mistakes",
                    subtitle = if (summary.missed == 0) "Nothing to review" else "${summary.missed} to review",
                    icon = Icons.Rounded.Replay,
                    enabled = summary.missed > 0,
                    onClick = { vm.startQuiz(StudyMode.Review) },
                    modifier = Modifier.weight(1f),
                )
                ModeCard(
                    title = "Flashcards",
                    subtitle = "${course.questionCount} cards",
                    icon = Icons.Rounded.Style,
                    onClick = { vm.startFlashcards() },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            ExamCard(isPro = settings.isPro, onClick = { vm.startQuiz(StudyMode.Exam) })
        }

        if (!settings.isPro) {
            item { UpgradeCard(onClick = { vm.open(Screen.Paywall) }) }
        }
    }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

@Composable
private fun StreakPill(days: Int) {
    val active = days > 0
    Surface(
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Study streak: $days days" },
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.LocalFireDepartment,
                null,
                tint = if (active) Color(0xFFE8590C) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text("$days", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun HeroCard(
    vm: AppViewModel,
    title: String,
    subtitle: String,
    mastery: Float,
    mastered: Int,
    total: Int,
    accuracy: Float?,
    doneToday: Int,
    goal: Int,
) {
    val extra = CertTheme.extra
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(extra.heroGradient))
            .padding(20.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(
                    progress = mastery,
                    size = 104.dp,
                    stroke = 10.dp,
                    color = extra.goldGradient.first(),
                    trackColor = Color.White.copy(alpha = 0.18f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${(mastery * 100).toInt()}%", style = MaterialTheme.typography.headlineSmall, color = extra.onHero, fontWeight = FontWeight.Bold)
                        Text("mastery", style = MaterialTheme.typography.labelSmall, color = extra.onHero.copy(alpha = 0.8f))
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, color = extra.onHero, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = extra.onHero.copy(alpha = 0.8f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        buildString {
                            append("$mastered of $total mastered")
                            if (accuracy != null) append(" · ${(accuracy * 100).toInt()}% correct")
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = extra.onHero,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Today", style = MaterialTheme.typography.labelLarge, color = extra.onHero)
                Spacer(Modifier.weight(1f))
                Text(
                    if (doneToday >= goal) "Goal reached · $doneToday" else "$doneToday / $goal questions",
                    style = MaterialTheme.typography.labelLarge,
                    color = extra.onHero.copy(alpha = 0.9f),
                )
            }
            Spacer(Modifier.height(8.dp))
            SlimBar(
                progress = doneToday.toFloat() / goal.coerceAtLeast(1),
                color = if (doneToday >= goal) extra.success else extra.goldGradient.first(),
                trackColor = Color.White.copy(alpha = 0.18f),
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { vm.startQuiz(StudyMode.Smart) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF5A0E1C)),
            ) {
                Text("Practice ${StudyRules.PRACTICE_LENGTH} questions", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Picks your missed and unseen questions first",
                style = MaterialTheme.typography.bodySmall,
                color = extra.onHero.copy(alpha = 0.75f),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(Modifier.padding(16.dp)) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.5f))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ExamCard(isPro: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Timer, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Timed exam", style = MaterialTheme.typography.titleSmall)
                    if (!isPro) {
                        Spacer(Modifier.width(8.dp))
                        ProBadge()
                    }
                }
                Text(
                    "${StudyRules.EXAM_LENGTH} questions · ${StudyRules.EXAM_MINUTES} minutes · pass at ${StudyRules.PASS_PERCENT}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                if (isPro) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UpgradeCard(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ProEmblem(size = 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Get CertMaster Pro", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    "Timed exams, detailed progress and no ads.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                )
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}
