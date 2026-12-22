package io.github.spike0en.artoptimizer

import android.app.Activity
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.spike0en.artoptimizer.ui.components.ExpressiveBottomNavBar
import io.github.spike0en.artoptimizer.ui.components.ExpressiveIconButton
import io.github.spike0en.artoptimizer.ui.components.ExpressiveNavigationRail
import io.github.spike0en.artoptimizer.ui.components.ExpressiveStatusPill
import io.github.spike0en.artoptimizer.ui.components.ThemeToggleIcon
import io.github.spike0en.artoptimizer.ui.screens.AppsScreen
import io.github.spike0en.artoptimizer.ui.screens.ConsoleScreen
import io.github.spike0en.artoptimizer.ui.screens.DeviceScreen
import io.github.spike0en.artoptimizer.ui.screens.DiagnosticsScreen
import io.github.spike0en.artoptimizer.ui.theme.AdaptiveLayoutInfo
import io.github.spike0en.artoptimizer.ui.theme.LocalAdaptiveLayout
import io.github.spike0en.artoptimizer.ui.theme.LocalEmphasizedTypography
import io.github.spike0en.artoptimizer.ui.theme.LocalExpressiveStatusColors
import io.github.spike0en.artoptimizer.ui.theme.LocalIsTv
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OptimizerApp(
                onSyncSystemBars = { isDark ->
                    val style = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                },
            )
        }
    }
}

@Composable
private fun OptimizerApp(
    onSyncSystemBars: (Boolean) -> Unit,
    model: OptimizerViewModel = viewModel(),
) {
    val state by model.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val isTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) ==
        Configuration.UI_MODE_TYPE_TELEVISION
    val systemDark = isSystemInDarkTheme() || isTv
    val isDark = state.darkMode ?: systemDark

    SideEffect { onSyncSystemBars(isDark) }

    val tabFocus = remember { List(4) { FocusRequester() } }
    val contentEntryRequester = remember { FocusRequester() }
    var contentHasFocus by remember { mutableStateOf(false) }
    var focusContentOnTabChange by remember { mutableStateOf(false) }

    LaunchedEffect(isTv) {
        if (isTv) runCatching { tabFocus[tab].requestFocus() }
    }

    LaunchedEffect(tab, focusContentOnTabChange) {
        if (isTv && focusContentOnTabChange) {
            focusContentOnTabChange = false
            kotlinx.coroutines.delay(64)
            val moved = runCatching { contentEntryRequester.requestFocus() }.isSuccess
            if (!moved) runCatching { tabFocus[tab].requestFocus() }
        }
    }

    val pendingCount = remember(state.configured, state.allInstalled, state.versions, state.records, state.compilerFilter) {
        pendingPackages(state.configured, state.allInstalled, state.versions, state.records, state.compilerFilter).size
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current

    DisposableEffect(lifecycleOwner, context, model) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if ((context as? Activity)?.isChangingConfigurations != true) {
                        model.onAppBackgrounded()
                    }
                }
                Lifecycle.Event.ON_START -> model.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    M3ExpressiveTheme(isDark = isDark, context = context) {
        val statusColors = LocalExpressiveStatusColors.current
        val connected = state.connection == ConnectionPhase.CONNECTED && state.endpoint != null
        val searching = state.connection in setOf(ConnectionPhase.SEARCHING_CONNECT, ConnectionPhase.CONNECTING)
        val statusDot = when {
            connected -> statusColors.connected
            searching -> statusColors.searching
            state.connection in setOf(ConnectionPhase.AUTH_FAILED, ConnectionPhase.WRONG_DEVICE, ConnectionPhase.ERROR) -> statusColors.error
            else -> statusColors.muted
        }
        val statusText = when {
            connected -> "Connected · ${LocalConnectionPolicy.connectionLabel(state.endpoint!!, state.network)}"
            searching -> "Searching"
            state.connection == ConnectionPhase.NOT_PAIRED -> "Not paired"
            state.connection == ConnectionPhase.UNAVAILABLE -> "Disconnected"
            else -> state.connection.name.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase)
        }
        val statusRailText = when {
            connected -> LocalConnectionPolicy.connectionLabel(state.endpoint!!, state.network)
            searching -> "Searching"
            state.connection == ConnectionPhase.NOT_PAIRED -> "Not paired"
            state.connection == ConnectionPhase.UNAVAILABLE -> "Offline"
            else -> "Attention"
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layout = remember(maxWidth, isTv) { AdaptiveLayoutInfo.from(maxWidth, isTv) }

            CompositionLocalProvider(
                LocalIsTv provides isTv,
                LocalAdaptiveLayout provides layout,
                LocalMinimumInteractiveComponentSize provides if (isTv) Dp.Unspecified else 48.dp,
            ) {
                BackHandler(enabled = isTv && layout.useRail && contentHasFocus) {
                    runCatching { tabFocus[tab].requestFocus() }
                }

                val screenContent: @Composable (Modifier) -> Unit = { contentMod ->
                    Box(
                        modifier = contentMod
                            .onFocusChanged { contentHasFocus = it.hasFocus }
                            .focusProperties {
                                if (isTv && layout.useRail) left = tabFocus[tab]
                            },
                    ) {
                        Crossfade(targetState = tab, label = "tabCrossfade") { currentTab ->
                            when (currentTab) {
                                0 -> DeviceScreen(
                                    state = state,
                                    model = model,
                                    contentEntryRequester = contentEntryRequester,
                                    onOpenApps = {
                                        tab = 1
                                        if (isTv) focusContentOnTabChange = true
                                    },
                                )
                                1 -> AppsScreen(
                                    state = state,
                                    model = model,
                                    contentEntryRequester = contentEntryRequester,
                                )
                                2 -> DiagnosticsScreen(
                                    state = state,
                                    model = model,
                                    contentEntryRequester = contentEntryRequester,
                                )
                                else -> ConsoleScreen(
                                    state = state,
                                    model = model,
                                    contentEntryRequester = contentEntryRequester,
                                )
                            }
                        }
                    }
                }

                if (layout.useRail) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            ExpressiveNavigationRail(
                                selectedTab = tab,
                                onTabSelected = { tab = it },
                                tabFocusRequesters = tabFocus,
                                contentEntryRequester = contentEntryRequester,
                                statusDotColor = statusDot,
                                statusShortLabel = statusRailText,
                                pendingCount = pendingCount,
                                isDark = isDark,
                                onToggleTheme = { model.toggleTheme(isDark) },
                            )
                            screenContent(
                                Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Vertical + WindowInsetsSides.End,
                                        ),
                                    )
                                    .padding(horizontal = 24.dp, vertical = 20.dp),
                            )
                        }
                    }
                } else {
                    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.surface,
                        bottomBar = {
                            if (!imeOpen) {
                                ExpressiveBottomNavBar(
                                    selectedTab = tab,
                                    onTabSelected = {
                                        focusManager.clearFocus()
                                        tab = it
                                    },
                                    pendingCount = pendingCount,
                                )
                            }
                        },
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { focusManager.clearFocus() }
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding)
                                .imePadding()
                                .padding(horizontal = 16.dp)
                                .padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "ART Optimizer",
                                        style = LocalEmphasizedTypography.current.headlineSmallEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    ExpressiveStatusPill(
                                        statusText = statusText,
                                        statusColor = statusDot,
                                    )
                                }
                                ExpressiveIconButton(onClick = { model.toggleTheme(isDark) }) {
                                    ThemeToggleIcon(isDark = isDark)
                                }
                            }

                            screenContent(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
