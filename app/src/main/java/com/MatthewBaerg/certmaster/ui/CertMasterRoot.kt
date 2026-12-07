package com.MatthewBaerg.certmaster.ui

import android.app.Activity
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.MatthewBaerg.certmaster.data.ThemeMode
import com.MatthewBaerg.certmaster.ui.screens.ExamScreen
import com.MatthewBaerg.certmaster.ui.screens.FlashcardsScreen
import com.MatthewBaerg.certmaster.ui.screens.HomeScreen
import com.MatthewBaerg.certmaster.ui.screens.PaywallScreen
import com.MatthewBaerg.certmaster.ui.screens.ProgressScreen
import com.MatthewBaerg.certmaster.ui.screens.QuizScreen
import com.MatthewBaerg.certmaster.ui.screens.ResultsScreen
import com.MatthewBaerg.certmaster.ui.screens.SettingsScreen
import com.MatthewBaerg.certmaster.ui.screens.TradePickerScreen
import com.MatthewBaerg.certmaster.ui.theme.CertMasterTheme
import kotlinx.coroutines.flow.merge

@Composable
fun CertMasterRoot(vm: AppViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dark = when (settings.themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }

    // Status/navigation bar icons follow the app's theme, not just the system's.
    val activity = LocalContext.current as? ComponentActivity
    LaunchedEffect(dark) {
        val style = if (dark) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    CertMasterTheme(darkTheme = dark) {
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(Unit) {
            merge(vm.messages, vm.billing.messages).collect { snackbar.showSnackbar(it) }
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            val screen = vm.screen
            if (screen == null || vm.catalog == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                BackHandler(enabled = vm.backStack.size > 1 || (screen == Screen.Main && vm.tab != Tab.Study)) {
                    when {
                        screen == Screen.Quiz -> vm.abandonQuiz()
                        screen == Screen.Main && vm.tab != Tab.Study -> vm.tab = Tab.Study
                        screen == Screen.Results || screen == Screen.Flashcards -> vm.home()
                        else -> vm.back()
                    }
                }
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                    label = "screen",
                ) { target ->
                    when (target) {
                        Screen.Main -> MainTabs(vm)
                        Screen.TradePicker -> TradePickerScreen(vm)
                        Screen.Quiz -> vm.quiz?.let { QuizScreen(vm, it) }
                        Screen.Exam -> vm.quiz?.let { ExamScreen(vm, it) }
                        Screen.Results -> vm.quiz?.let { ResultsScreen(vm, it) }
                        Screen.Flashcards -> vm.flashcards?.let { FlashcardsScreen(vm, it) }
                        Screen.Paywall -> PaywallScreen(vm)
                    }
                }
            }
            SnackbarHost(
                snackbar,
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 88.dp),
            )
        }
    }
}

@Composable
private fun MainTabs(vm: AppViewModel) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                TabItem(vm, Tab.Study, "Study") { Icon(Icons.Rounded.School, null) }
                TabItem(vm, Tab.Progress, "Progress") { Icon(Icons.Rounded.Insights, null) }
                TabItem(vm, Tab.Settings, "Settings") { Icon(Icons.Rounded.Settings, null) }
            }
        },
    ) { padding ->
        AnimatedContent(
            targetState = vm.tab,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
            label = "tab",
        ) { tab ->
            when (tab) {
                Tab.Study -> HomeScreen(vm, padding)
                Tab.Progress -> ProgressScreen(vm, padding)
                Tab.Settings -> SettingsScreen(vm, padding)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TabItem(
    vm: AppViewModel,
    tab: Tab,
    label: String,
    icon: @Composable () -> Unit,
) {
    NavigationBarItem(
        selected = vm.tab == tab,
        onClick = { vm.tab = tab },
        icon = icon,
        label = { Text(label) },
    )
}

/** The Activity, for things that need one (ads, purchases, consent forms). */
@Composable
fun currentActivity(): Activity? = LocalContext.current as? Activity
