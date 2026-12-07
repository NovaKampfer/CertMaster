package com.MatthewBaerg.certmaster.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.MatthewBaerg.certmaster.data.Question
import com.MatthewBaerg.certmaster.data.StudyMode
import com.MatthewBaerg.certmaster.data.StudyPlanner
import com.MatthewBaerg.certmaster.data.StudyRules
import com.MatthewBaerg.certmaster.ui.AppViewModel
import com.MatthewBaerg.certmaster.ui.QuizSession
import com.MatthewBaerg.certmaster.ui.components.ProgressRing
import com.MatthewBaerg.certmaster.ui.components.StatTile
import com.MatthewBaerg.certmaster.ui.currentActivity
import com.MatthewBaerg.certmaster.ui.theme.CertTheme

@Composable
fun ResultsScreen(vm: AppViewModel, s: QuizSession) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val activity = currentActivity()
    val answeredIdx = if (s.isExam) s.questions.indices.toList() else s.questions.indices.filter { s.answers[it] != null }
    val total = answeredIdx.size
    val correct = answeredIdx.count { s.answers[it] == s.questions[it].correctIndex }
    val missed = total - correct
    val percent = StudyPlanner.percent(correct, total)
    val passed = StudyPlanner.passed(correct, total)
    val extra = CertTheme.extra

    fun afterAd(action: () -> Unit) {
        if (activity == null) action() else vm.ads.showIfReady(activity, settings.isPro, action)
    }

    val (headline, message) = when {
        s.isExam && s.timedOut -> (if (passed) "Passed" else "Time's up") to "The clock ran out. Unanswered questions count as wrong."
        s.isExam && passed -> "Passed" to "You'd clear the ${StudyRules.PASS_PERCENT}% pass mark. Keep it up."
        s.isExam -> "Not yet" to "The pass mark is ${StudyRules.PASS_PERCENT}%. Review what you missed and try again."
        percent == 100 -> "Perfect score" to "Every answer right."
        passed -> "Nice work" to "Missed questions come back in your next practice."
        else -> "Keep practicing" to "Missed questions come back until you've got them."
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { afterAd { vm.home() } },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp),
                        ) { Text("Done") }
                        val next = when {
                            s.isExam -> StudyMode.Exam
                            missed > 0 -> StudyMode.Review
                            else -> StudyMode.Smart
                        }
                        Button(
                            onClick = { afterAd { vm.startQuiz(next) } },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp),
                        ) {
                            Text(
                                when (next) {
                                    StudyMode.Exam -> "New exam"
                                    StudyMode.Review -> "Review mistakes"
                                    else -> "Practice more"
                                },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.statusBarsPadding(),
        ) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${s.mode.label} · ${s.course.title}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    ProgressRing(
                        progress = if (total == 0) 0f else correct.toFloat() / total,
                        size = 148.dp,
                        stroke = 12.dp,
                        color = if (passed) extra.success else MaterialTheme.colorScheme.primary,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$percent%", style = MaterialTheme.typography.headlineLarge)
                            Text("$correct of $total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(headline, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                    StatTile(Icons.Rounded.CheckCircle, "$correct", "Correct", Modifier.weight(1f), tint = extra.success)
                    StatTile(Icons.Rounded.Cancel, "$missed", "Missed", Modifier.weight(1f), tint = MaterialTheme.colorScheme.error)
                    StatTile(Icons.Rounded.Schedule, formatDuration(s.durationSec), "Time", Modifier.weight(1f))
                }
            }
            if (total > 0) {
                item {
                    Text("Your answers", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                    Text("Tap a question to see the explanation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                itemsIndexed(answeredIdx) { n, i ->
                    AnswerReview(number = n + 1, question = s.questions[i], answer = s.answers[i], startExpanded = false)
                }
            }
        }
    }
}

@Composable
fun AnswerReview(number: Int, question: Question, answer: Int?, startExpanded: Boolean, showResult: Boolean = true) {
    var expanded by rememberSaveable(question.key) { mutableStateOf(startExpanded) }
    val extra = CertTheme.extra
    val scheme = MaterialTheme.colorScheme
    val right = answer == question.correctIndex
    Surface(
        onClick = { expanded = !expanded },
        shape = MaterialTheme.shapes.medium,
        color = scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                if (showResult) {
                    Icon(
                        when {
                            answer == null -> Icons.AutoMirrored.Rounded.HelpOutline
                            right -> Icons.Rounded.CheckCircle
                            else -> Icons.Rounded.Cancel
                        },
                        contentDescription = when {
                            answer == null -> "Not answered"
                            right -> "Correct"
                            else -> "Incorrect"
                        },
                        tint = when {
                            answer == null -> scheme.onSurfaceVariant
                            right -> extra.success
                            else -> scheme.error
                        },
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    "$number. ${question.text}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = scheme.onSurfaceVariant)
            }
            AnimatedVisibility(expanded) {
                Column(Modifier.padding(top = 10.dp, start = if (showResult) 32.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (answer != null && !right) {
                        Text("Your answer: ${question.options[answer]}", style = MaterialTheme.typography.bodyMedium, color = scheme.error)
                    } else if (answer == null && showResult) {
                        Text("Not answered", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    }
                    Text("Correct answer: ${question.correctAnswer}", style = MaterialTheme.typography.bodyMedium, color = extra.success, fontWeight = FontWeight.SemiBold)
                    if (question.explanation.isNotBlank()) {
                        Text(question.explanation, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
