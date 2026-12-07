package com.MatthewBaerg.certmaster.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.MatthewBaerg.certmaster.BuildConfig
import com.MatthewBaerg.certmaster.billing.ProPlan
import com.MatthewBaerg.certmaster.data.StudyRules
import com.MatthewBaerg.certmaster.data.ThemeMode
import com.MatthewBaerg.certmaster.ui.AppViewModel
import com.MatthewBaerg.certmaster.ui.Screen
import com.MatthewBaerg.certmaster.ui.components.ProEmblem
import com.MatthewBaerg.certmaster.ui.components.SectionHeader
import com.MatthewBaerg.certmaster.ui.components.TradeBadge
import com.MatthewBaerg.certmaster.ui.currentActivity

const val PRIVACY_POLICY_URL = "https://github.com/NovaKampfer/CertMaster/blob/main/Privacy_policy"

@Composable
fun SettingsScreen(vm: AppViewModel, outer: PaddingValues) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val billing by vm.billing.state.collectAsStateWithLifecycle()
    val privacyRequired by vm.ads.privacyOptionsRequired.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = currentActivity()
    var confirmReset by remember { mutableStateOf(false) }
    val course = vm.selectedCourse(settings)

    fun openUrl(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = outer.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.statusBarsPadding(),
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineMedium) }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = if (settings.isPro) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProEmblem(size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (settings.isPro) "CertMaster Pro" else "Free plan", style = MaterialTheme.typography.titleMedium)
                            Text(
                                when {
                                    settings.isPro && !settings.premium -> "Debug override (not a real purchase)"
                                    settings.isPro -> settings.planName.removePrefix("Pro · ") + " · managed by Google Play"
                                    billing.pending -> "Purchase pending in Google Play"
                                    else -> "Timed exams, detailed progress and no ads with Pro"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (settings.isPro) {
                            if (billing.activePlan != ProPlan.Lifetime && settings.premium) {
                                OutlinedButton(onClick = { openUrl(vm.billing.manageSubscriptionIntent()) }) {
                                    Text("Manage subscription")
                                }
                            }
                        } else {
                            Button(onClick = { vm.open(Screen.Paywall) }) { Text("Upgrade") }
                        }
                        TextButton(onClick = { vm.billing.refresh(userAsked = true) }) {
                            Icon(Icons.Rounded.Restore, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                }
            }
        }

        item { SectionHeader("Study", Modifier.padding(top = 12.dp)) }
        item {
            SettingRow(
                icon = null,
                title = "Current trade",
                subtitle = course?.title ?: "None",
                leading = { course?.let { TradeBadge(it.iconKey, size = 36.dp) } },
                trailing = { Icon(Icons.Rounded.SwapHoriz, null) },
                onClick = { vm.open(Screen.TradePicker) },
            )
        }
        item {
            Column(Modifier.padding(vertical = 4.dp)) {
                Text("Daily goal", style = MaterialTheme.typography.bodyLarge)
                Text("Questions per day", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val choices = StudyRules.DAILY_GOAL_CHOICES
                    choices.forEachIndexed { i, goal ->
                        SegmentedButton(
                            selected = settings.dailyGoal == goal,
                            onClick = { vm.setDailyGoal(goal) },
                            shape = SegmentedButtonDefaults.itemShape(i, choices.size),
                        ) { Text("$goal") }
                    }
                }
            }
        }

        item { SectionHeader("Appearance", Modifier.padding(top = 12.dp)) }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val modes = ThemeMode.entries
                modes.forEachIndexed { i, mode ->
                    SegmentedButton(
                        selected = settings.themeMode == mode,
                        onClick = { vm.setTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                    ) { Text(mode.label) }
                }
            }
        }

        item { SectionHeader("Privacy & data", Modifier.padding(top = 12.dp)) }
        item {
            SettingRow(
                icon = Icons.Rounded.Policy,
                title = "Privacy policy",
                subtitle = "Opens in your browser",
                trailing = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                onClick = { openUrl(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))) },
            )
        }
        if (privacyRequired && activity != null) {
            item {
                SettingRow(
                    icon = Icons.Rounded.PrivacyTip,
                    title = "Ad privacy choices",
                    subtitle = "Change how ads use your data",
                    onClick = { vm.ads.showPrivacyOptions(activity) },
                )
            }
        }
        item {
            SettingRow(
                icon = Icons.Rounded.DeleteForever,
                title = "Reset progress",
                subtitle = "Clears streaks, mastery and history on this device",
                onClick = { confirmReset = true },
            )
        }

        if (BuildConfig.DEBUG) {
            item { SectionHeader("Developer (debug builds only)", Modifier.padding(top = 12.dp)) }
            item {
                SettingRow(
                    icon = Icons.Rounded.Code,
                    title = "Pretend to be Pro",
                    subtitle = "Unlocks Pro features without a purchase. Not in release builds.",
                    trailing = { Switch(checked = settings.debugPremium, onCheckedChange = { vm.setDebugPremium(it) }) },
                    onClick = { vm.setDebugPremium(!settings.debugPremium) },
                )
            }
        }

        item { SectionHeader("About", Modifier.padding(top = 12.dp)) }
        item {
            SettingRow(
                icon = Icons.Rounded.Info,
                title = "CertMaster ${BuildConfig.VERSION_NAME}",
                subtitle = "${vm.catalog?.courses?.size ?: 0} trades · ${vm.catalog?.questionsByCourse?.values?.sumOf { it.size } ?: 0} questions, all on your device",
                onClick = null,
            )
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            icon = { Icon(Icons.Rounded.DeleteForever, null) },
            title = { Text("Reset all progress?") },
            text = { Text("Your streaks, mastery, mistakes and session history on this device will be erased. This can't be undone. Your Pro purchase isn't affected.") },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; vm.resetProgress() }) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector?,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(subtitle) },
            leadingContent = leading ?: icon?.let { { Icon(it, null, tint = MaterialTheme.colorScheme.primary) } },
            trailingContent = trailing,
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        )
    }
}
