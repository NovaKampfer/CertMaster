package com.MatthewBaerg.certmaster.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.MatthewBaerg.certmaster.ui.theme.CertTheme

enum class OptionState { Idle, Selected, Correct, Wrong, Muted }

private val LETTERS = listOf("A", "B", "C", "D", "E", "F")

/** One answer choice, with a letter badge and a colour that shows the result. */
@Composable
fun OptionCard(
    index: Int,
    text: String,
    state: OptionState,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extra = CertTheme.extra
    val container by animateColorAsState(
        when (state) {
            OptionState.Idle, OptionState.Muted -> scheme.surfaceContainerLow
            OptionState.Selected -> scheme.primaryContainer
            OptionState.Correct -> extra.successContainer
            OptionState.Wrong -> scheme.errorContainer
        },
        label = "optionBg",
    )
    val border = when (state) {
        OptionState.Idle, OptionState.Muted -> scheme.outlineVariant
        OptionState.Selected -> scheme.primary
        OptionState.Correct -> extra.success
        OptionState.Wrong -> scheme.error
    }
    val content = when (state) {
        OptionState.Correct -> extra.onSuccessContainer
        OptionState.Wrong -> scheme.onErrorContainer
        OptionState.Selected -> scheme.onPrimaryContainer
        OptionState.Muted -> scheme.onSurface.copy(alpha = 0.6f)
        OptionState.Idle -> scheme.onSurface
    }
    val badgeBg = when (state) {
        OptionState.Correct -> extra.success
        OptionState.Wrong -> scheme.error
        OptionState.Selected -> scheme.primary
        else -> scheme.surfaceContainerHighest
    }
    val badgeFg = when (state) {
        OptionState.Correct -> extra.onSuccess
        OptionState.Wrong -> scheme.onError
        OptionState.Selected -> scheme.onPrimary
        else -> scheme.onSurfaceVariant
    }
    val stateText = when (state) {
        OptionState.Correct -> "correct answer"
        OptionState.Wrong -> "your answer, incorrect"
        OptionState.Selected -> "selected"
        else -> ""
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = container,
        border = BorderStroke(if (state == OptionState.Idle || state == OptionState.Muted) 1.dp else 2.dp, border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = state == OptionState.Selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Option ${LETTERS.getOrElse(index) { "${index + 1}" }}: $text"
                if (stateText.isNotEmpty()) stateDescription = stateText
            },
    ) {
        Row(
            Modifier
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                when (state) {
                    OptionState.Correct -> Icon(Icons.Rounded.Check, null, tint = badgeFg, modifier = Modifier.size(20.dp))
                    OptionState.Wrong -> Icon(Icons.Rounded.Close, null, tint = badgeFg, modifier = Modifier.size(20.dp))
                    else -> Text(LETTERS.getOrElse(index) { "${index + 1}" }, color = badgeFg, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.width(14.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, color = content, modifier = Modifier.weight(1f))
        }
    }
}

/** "Why" panel shown after answering. */
@Composable
fun ExplanationCard(correct: Boolean?, correctAnswer: String, explanation: String) {
    val extra = CertTheme.extra
    val scheme = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.medium, color = scheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val (label, color) = when (correct) {
                    true -> "Correct" to extra.success
                    false -> "Not quite" to scheme.error
                    null -> "Answer" to scheme.primary
                }
                Icon(Icons.Rounded.Lightbulb, null, tint = color, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.titleSmall, color = color)
            }
            if (correct == false) {
                Spacer(Modifier.height(8.dp))
                Text("Answer: $correctAnswer", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
            if (explanation.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(explanation, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** One small bar per question, coloured by result. */
@Composable
fun SegmentedProgress(states: List<Color>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        states.forEach { c ->
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(c),
            )
        }
    }
}

fun formatDuration(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}
