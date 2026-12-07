package com.MatthewBaerg.certmaster.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.MatthewBaerg.certmaster.ui.AppViewModel
import com.MatthewBaerg.certmaster.ui.FlashcardSession
import com.MatthewBaerg.certmaster.ui.components.ProgressRing
import com.MatthewBaerg.certmaster.ui.components.SlimBar
import com.MatthewBaerg.certmaster.ui.currentActivity
import com.MatthewBaerg.certmaster.ui.theme.CertTheme
import com.MatthewBaerg.certmaster.ui.theme.QuestionTextStyle

@Composable
fun FlashcardsScreen(vm: AppViewModel, f: FlashcardSession) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val activity = currentActivity()

    fun grade(knew: Boolean) {
        val adBreak = vm.gradeFlashcard(knew)
        if (adBreak && activity != null) vm.ads.showIfReady(activity, settings.isPro) { }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            QuizTopBar(
                title = "Flashcards",
                subtitle = if (f.done) f.course.title else "${f.course.title} · ${f.index + 1} of ${f.cards.size}",
                onClose = { vm.home() },
            )
        },
        bottomBar = {
            if (!f.done) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Row(
                        Modifier
                            .navigationBarsPadding()
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!f.flipped) {
                            Button(
                                onClick = { f.flipped = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp),
                            ) { Text("Show answer") }
                        } else {
                            OutlinedButton(
                                onClick = { grade(false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Still learning")
                            }
                            Button(
                                onClick = { grade(true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CertTheme.extra.success,
                                    contentColor = CertTheme.extra.onSuccess,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp),
                            ) {
                                Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Got it")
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
                .padding(horizontal = 20.dp),
        ) {
            if (f.done) {
                FlashcardSummary(f, onDone = { vm.home() }, onAgain = { vm.home(); vm.startFlashcards() })
            } else {
                SlimBar((f.index).toFloat() / f.cards.size, height = 6.dp)
                Spacer(Modifier.height(16.dp))
                FlipCard(f, Modifier.weight(1f))
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun FlipCard(f: FlashcardSession, modifier: Modifier) {
    val rotation by animateFloatAsState(if (f.flipped) 180f else 0f, tween(450), label = "flip")
    val density = LocalDensity.current.density
    val q = f.current
    Surface(
        onClick = { f.flipped = !f.flipped },
        shape = MaterialTheme.shapes.large,
        color = if (rotation <= 90f) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .semantics {
                onClick(label = if (f.flipped) "Show question" else "Show answer") { f.flipped = !f.flipped; true }
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { if (rotation > 90f) rotationY = 180f },
            contentAlignment = Alignment.Center,
        ) {
            if (rotation <= 90f) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("QUESTION", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(16.dp))
                    Text(q.text, style = QuestionTextStyle, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(24.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TouchApp, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tap to flip", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        q.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Text("ANSWER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        q.correctAnswer,
                        style = QuestionTextStyle,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                    )
                    if (q.explanation.isNotBlank()) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            q.explanation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardSummary(f: FlashcardSession, onDone: () -> Unit, onAgain: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ProgressRing(
            progress = if (f.reviewed == 0) 0f else f.knew.toFloat() / f.reviewed,
            size = 140.dp,
            color = CertTheme.extra.success,
        ) {
            Icon(Icons.Rounded.Style, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("Deck complete", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            "You knew ${f.knew} of ${f.reviewed} cards. The ones you're still learning come up first next time.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = onAgain, modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)) { Text("Go again") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onDone, modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)) { Text("Done") }
    }
}
