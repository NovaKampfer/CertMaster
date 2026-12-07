package com.MatthewBaerg.certmaster.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.MatthewBaerg.certmaster.ui.AppViewModel
import com.MatthewBaerg.certmaster.ui.QuizSession
import com.MatthewBaerg.certmaster.ui.theme.CertTheme
import com.MatthewBaerg.certmaster.ui.theme.QuestionTextStyle

/** Practice and review: tap an answer, see right away whether it was right and why. */
@Composable
fun QuizScreen(vm: AppViewModel, s: QuizSession) {
    var confirmExit by remember { mutableStateOf(false) }
    BackHandler { if (s.answeredCount == 0) vm.home() else confirmExit = true }
    val haptics = LocalHapticFeedback.current
    val q = s.current
    val chosen = s.answers[s.index]
    val scroll = rememberScrollState()

    LaunchedEffect(s.index) { scroll.scrollTo(0) }
    LaunchedEffect(s.isRevealed) { if (s.isRevealed) scroll.animateScrollTo(scroll.maxValue) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            QuizTopBar(
                title = s.mode.label,
                subtitle = "${s.course.title} · ${s.index + 1} of ${s.total}",
                onClose = { if (s.answeredCount == 0) vm.home() else confirmExit = true },
            ) {
                Text(
                    "${s.correctCount} correct",
                    style = MaterialTheme.typography.labelLarge,
                    color = CertTheme.extra.success,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Button(
                        onClick = { vm.next() },
                        enabled = s.isRevealed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .heightIn(min = 52.dp),
                    ) {
                        Text(
                            when {
                                !s.isRevealed -> "Choose an answer"
                                s.isLast -> "See results"
                                else -> "Next question"
                            },
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (s.isRevealed) {
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null)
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
            val scheme = MaterialTheme.colorScheme
            val extra = CertTheme.extra
            SegmentedProgress(
                s.questions.indices.map { i ->
                    val a = s.answers[i]
                    when {
                        a == null && i == s.index -> scheme.primary.copy(alpha = 0.45f)
                        a == null -> scheme.surfaceContainerHighest
                        a == s.questions[i].correctIndex -> extra.success
                        else -> scheme.error
                    }
                },
                Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(q.text, style = QuestionTextStyle, color = scheme.onSurface)
            Spacer(Modifier.height(4.dp))
            q.options.forEachIndexed { i, option ->
                val state = when {
                    chosen == null -> OptionState.Idle
                    i == q.correctIndex -> OptionState.Correct
                    i == chosen -> OptionState.Wrong
                    else -> OptionState.Muted
                }
                OptionCard(i, option, state, enabled = chosen == null) {
                    haptics.performHapticFeedback(if (i == q.correctIndex) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
                    vm.answer(i)
                }
            }
            AnimatedVisibility(visible = s.isRevealed, enter = fadeIn() + expandVertically()) {
                ExplanationCard(correct = chosen == q.correctIndex, correctAnswer = q.correctAnswer, explanation = q.explanation)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("End this practice?") },
            text = {
                Text(
                    if (s.answeredCount == 1) "Your answer so far is saved to your progress."
                    else "Your ${s.answeredCount} answers so far are saved to your progress.",
                )
            },
            confirmButton = { TextButton(onClick = { confirmExit = false; vm.abandonQuiz() }) { Text("End practice") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Keep going") } },
        )
    }
}

@Composable
fun QuizTopBar(title: String, subtitle: String, onClose: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 4.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close") }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            trailing()
        }
    }
}
