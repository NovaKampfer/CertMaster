package com.MatthewBaerg.certmaster.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.OutlinedFlag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.MatthewBaerg.certmaster.ui.AppViewModel
import com.MatthewBaerg.certmaster.ui.QuizSession
import com.MatthewBaerg.certmaster.ui.theme.QuestionTextStyle
import kotlinx.coroutines.delay

/** Timed exam: answers stay hidden until the user submits or time runs out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamScreen(vm: AppViewModel, s: QuizSession) {
    var confirmExit by remember { mutableStateOf(false) }
    var confirmSubmit by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    BackHandler { confirmExit = true }

    // Wall-clock timer: leaving the app doesn't pause the exam.
    LaunchedEffect(s) {
        while (!s.isFinished) {
            now = System.currentTimeMillis()
            if ((s.remainingSec(now) ?: 1) <= 0) {
                vm.finishQuiz(timedOut = true)
                break
            }
            delay(500)
        }
    }

    val remaining = s.remainingSec(now) ?: 0
    val q = s.current
    val scroll = rememberScrollState()
    LaunchedEffect(s.index) { scroll.scrollTo(0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            QuizTopBar(
                title = "Timed exam",
                subtitle = "${s.course.title} · ${s.answeredCount} of ${s.total} answered",
                onClose = { confirmExit = true },
            ) {
                TimerPill(remaining)
                TextButton(onClick = { confirmSubmit = true }, modifier = Modifier.padding(start = 4.dp, end = 8.dp)) { Text("Submit") }
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { vm.goTo(s.index - 1) },
                            enabled = s.index > 0,
                            modifier = Modifier.heightIn(min = 52.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Previous question") }
                        FilledTonalButton(
                            onClick = { showGrid = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp),
                        ) {
                            Icon(Icons.Rounded.GridView, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("${s.index + 1} / ${s.total}")
                        }
                        Button(
                            onClick = { if (s.isLast) confirmSubmit = true else vm.goTo(s.index + 1) },
                            modifier = Modifier.heightIn(min = 52.dp),
                        ) {
                            Text(if (s.isLast) "Finish" else "Next")
                            if (!s.isLast) {
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Question ${s.index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                IconToggleButton(checked = s.flagged[s.index], onCheckedChange = { vm.toggleFlag() }) {
                    Icon(
                        if (s.flagged[s.index]) Icons.Rounded.Flag else Icons.Rounded.OutlinedFlag,
                        contentDescription = if (s.flagged[s.index]) "Unflag question" else "Flag for review",
                        tint = if (s.flagged[s.index]) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(q.text, style = QuestionTextStyle)
            Spacer(Modifier.height(4.dp))
            q.options.forEachIndexed { i, option ->
                OptionCard(
                    index = i,
                    text = option,
                    state = if (s.answers[s.index] == i) OptionState.Selected else OptionState.Idle,
                    enabled = true,
                ) { vm.answer(i) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showGrid) {
        ModalBottomSheet(onDismissRequest = { showGrid = false }) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("Jump to a question", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${s.answeredCount} answered · ${s.flagged.count { it }} flagged",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(52.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    items(s.total) { i ->
                        QuestionDot(
                            number = i + 1,
                            answered = s.answers[i] != null,
                            flagged = s.flagged[i],
                            current = i == s.index,
                        ) {
                            vm.goTo(i)
                            showGrid = false
                        }
                    }
                }
            }
        }
    }

    if (confirmSubmit) {
        val unanswered = s.total - s.answeredCount
        val flagged = s.flagged.count { it }
        AlertDialog(
            onDismissRequest = { confirmSubmit = false },
            title = { Text("Submit exam?") },
            text = {
                Text(
                    buildString {
                        append(if (unanswered == 0) "You've answered every question." else "$unanswered question${if (unanswered == 1) " is" else "s are"} unanswered and will be marked wrong.")
                        if (flagged > 0) append(" $flagged flagged for review.")
                    },
                )
            },
            confirmButton = { TextButton(onClick = { confirmSubmit = false; vm.finishQuiz() }) { Text("Submit") } },
            dismissButton = { TextButton(onClick = { confirmSubmit = false }) { Text("Keep working") } },
        )
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Leave the exam?") },
            text = { Text("This attempt won't be scored or saved.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; vm.home() }) { Text("Leave") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Stay") } },
        )
    }
}

@Composable
private fun TimerPill(seconds: Int) {
    val low = seconds < 5 * 60
    Surface(
        shape = CircleShape,
        color = if (low) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Time left ${seconds / 60} minutes ${seconds % 60} seconds" },
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Timer,
                null,
                tint = if (low) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                formatDuration(seconds),
                style = MaterialTheme.typography.labelLarge,
                color = if (low) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun QuestionDot(number: Int, answered: Boolean, flagged: Boolean, current: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (answered) scheme.primary else scheme.surfaceContainerHigh,
        border = when {
            current -> BorderStroke(2.dp, scheme.onSurface)
            flagged -> BorderStroke(2.dp, scheme.secondary)
            else -> null
        },
        modifier = Modifier
            .aspectRatio(1f)
            .semantics {
                contentDescription = "Question $number" + (if (answered) ", answered" else ", not answered") + (if (flagged) ", flagged" else "")
            },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("$number", style = MaterialTheme.typography.labelLarge, color = if (answered) scheme.onPrimary else scheme.onSurface)
            if (flagged) {
                Icon(
                    Icons.Rounded.Flag,
                    null,
                    tint = if (answered) scheme.onPrimary else scheme.secondary,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}
