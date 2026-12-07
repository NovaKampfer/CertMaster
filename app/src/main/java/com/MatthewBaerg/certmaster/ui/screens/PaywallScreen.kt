package com.MatthewBaerg.certmaster.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.MatthewBaerg.certmaster.billing.BillingState
import com.MatthewBaerg.certmaster.billing.ProPlan
import com.MatthewBaerg.certmaster.data.StudyRules
import com.MatthewBaerg.certmaster.ui.AppViewModel
import com.MatthewBaerg.certmaster.ui.components.ProEmblem
import com.MatthewBaerg.certmaster.ui.currentActivity

@Composable
fun PaywallScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val billing by vm.billing.state.collectAsStateWithLifecycle()
    val activity = currentActivity()
    var plan by rememberSaveable { mutableStateOf(ProPlan.Yearly) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (settings.isPro) {
                        Button(onClick = { vm.back() }, modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)) { Text("You're Pro. Back to studying") }
                    } else {
                        Button(
                            onClick = { activity?.let { vm.billing.launchPurchase(it, plan) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                        ) {
                            Text(
                                if (plan == ProPlan.Lifetime) "Buy for ${billing.price(plan)}" else "Subscribe for ${billing.price(plan)} ${plan.period}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        TextButton(onClick = { vm.billing.refresh(userAsked = true) }) { Text("Restore purchases") }
                        Text(
                            "Subscriptions renew automatically until cancelled. Cancel any time in Google Play.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.statusBarsPadding(),
        ) {
            item {
                Box(Modifier.fillMaxWidth()) {
                    IconButton(onClick = { vm.back() }, modifier = Modifier.align(Alignment.TopStart)) {
                        Icon(Icons.Rounded.Close, "Close")
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    ProEmblem(size = 56.dp)
                    Spacer(Modifier.height(12.dp))
                    Text("CertMaster Pro", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Get exam-ready with real test conditions and a clear view of what's left to learn.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item {
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Benefit(
                            Icons.Rounded.Timer,
                            "Timed exam simulations",
                            "${StudyRules.EXAM_LENGTH} questions against a ${StudyRules.EXAM_MINUTES}-minute clock, scored at the end like the real thing.",
                        )
                        Benefit(Icons.Rounded.Insights, "Detailed progress", "Mastery for every trade, your toughest questions and session history.")
                        Benefit(Icons.Rounded.Block, "No ads", "Study without interruptions.")
                    }
                }
            }
            if (!settings.isPro) {
                item { Text("Choose a plan", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                ProPlan.entries.forEach { p ->
                    item(key = p.name) { PlanOption(p, billing, selected = plan == p) { plan = p } }
                }
            }
        }
    }
}

@Composable
private fun Benefit(icon: ImageVector, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(40.dp)
                .clip(MaterialTheme.shapes.small),
            contentAlignment = Alignment.Center,
        ) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlanOption(plan: ProPlan, billing: BillingState, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) scheme.primaryContainer.copy(alpha = 0.5f) else scheme.surfaceContainerLow,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(plan.label, style = MaterialTheme.typography.titleSmall)
                    if (plan == ProPlan.Yearly) {
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = MaterialTheme.shapes.extraSmall, color = scheme.primary) {
                            Text(
                                billing.yearlySavingsPercent?.let { "SAVE $it%" } ?: "BEST VALUE",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    when (plan) {
                        ProPlan.Lifetime -> "Pay once, keep Pro forever"
                        ProPlan.Yearly -> "Billed once a year"
                        ProPlan.Monthly -> "Billed monthly"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(billing.price(plan), style = MaterialTheme.typography.titleMedium)
                Text(plan.period, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}
