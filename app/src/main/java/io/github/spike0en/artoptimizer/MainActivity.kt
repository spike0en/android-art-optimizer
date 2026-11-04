package io.github.spike0en.artoptimizer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.spike0en.artoptimizer.ui.components.*
import io.github.spike0en.artoptimizer.ui.theme.LocalEmphasizedTypography
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTheme
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTokens
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { OptimizerApp() }
    }
}

@Composable
private fun OptimizerApp(model: OptimizerViewModel = viewModel()) {
    val state by model.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val isTv = LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK ==
        Configuration.UI_MODE_TYPE_TELEVISION
    val tabFocus = remember { List(4) { FocusRequester() } }
    LaunchedEffect(isTv, tab) { if (isTv) tabFocus[tab].requestFocus() }

    val systemDark = isSystemInDarkTheme() || isTv
    val isDark = when (state.darkMode) {
        true -> true
        false -> false
        null -> systemDark
    }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    M3ExpressiveTheme(isDark = isDark, context = context) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    focusManager.clearFocus()
                },
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = if (isTv) 32.dp else 16.dp)
                    .padding(top = if (isTv) 32.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ART Optimizer",
                            style = LocalEmphasizedTypography.current.headlineSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ahead-of-Time Runtime Compiler",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    ExpressiveIconButton(
                        onClick = { model.toggleTheme(isDark) },
                    ) {
                        ThemeToggleIcon(isDark = isDark)
                    }
                }

                val connected = state.connection == ConnectionPhase.CONNECTED && state.endpoint != null
                val searching = state.connection in setOf(ConnectionPhase.SEARCHING_CONNECT, ConnectionPhase.CONNECTING)
                val statusDot = when {
                    connected -> Color(0xFF4CAF50)
                    searching -> Color(0xFFFFB300)
                    else -> MaterialTheme.colorScheme.outline
                }
                val statusText = when {
                    connected -> "Connected over ${LocalConnectionPolicy.connectionLabel(state.endpoint!!, state.network)}"
                    searching -> "Searching for Wireless Debugging"
                    state.connection == ConnectionPhase.NOT_PAIRED -> "Not paired"
                    state.connection == ConnectionPhase.UNAVAILABLE -> "Disconnected"
                    else -> state.connection.name.replace('_', ' ').lowercase()
                }

                ExpressiveStatusPill(
                    statusText = statusText,
                    statusColor = statusDot
                )

                ExpressiveNavBar(
                    selectedTab = tab,
                    onTabSelected = { tab = it },
                    tabFocusRequesters = tabFocus
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(bottom = if (isTv) 32.dp else 16.dp)
                ) {
                    when (tab) {
                        0 -> DevicePage(state, model, isTv)
                        1 -> AppsPage(state, model, isDark)
                        2 -> DiagnosticsPage(state, model)
                        else -> ConsolePage(state, model)
                    }
                }
            }
        }
    }
}

@Composable
private fun Page(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        content()
    }
}

@Composable
private fun DevicePage(state: UiState, model: OptimizerViewModel, isTv: Boolean) = Page {
    val context = LocalContext.current
    var showPairingOptions by rememberSaveable { mutableStateOf(false) }
    var settingsUnavailable by rememberSaveable { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerExtraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.profile?.displayName ?: "Android Device",
                    style = LocalEmphasizedTypography.current.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(10.dp))
                Surface(
                    shape = M3ExpressiveTokens.CornerSmall,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = state.network.label,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            state.endpoint?.let {
                Text(
                    text = "ADB Transport: ${it.kind.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = state.detail.ifBlank { "Enable Wireless Debugging in Developer Options." },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (state.networkNotice.isNotBlank()) {
                Surface(
                    shape = M3ExpressiveTokens.CornerSmall,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = state.networkNotice,
                        modifier = Modifier.padding(8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.network.hasEthernet) {
                Text(
                    text = "Ethernet is detected automatically. On supported TVs, enable USB debugging in Developer Options and accept Android's authorization prompt for this app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (state.connection == ConnectionPhase.CONNECTED) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExpressiveTonalButton(onClick = model::retry) {
                Text("Reconnect")
            }
            ExpressiveTonalButton(onClick = model::disconnectAndTurnOffWirelessDebugging) {
                Text("Disconnect & Turn off ADB")
            }
            ExpressiveOutlinedButton(
                onClick = model::pairAgain,
                enabled = state.pairingSession.status !in setOf(
                    PairingStatus.STARTING,
                    PairingStatus.READY,
                    PairingStatus.PAIRING
                )
            ) {
                Text("Pair Again")
            }
        }
    } else if (state.isPaired) {
        if (state.connection == ConnectionPhase.SEARCHING_CONNECT || state.connection == ConnectionPhase.CONNECTING) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = M3ExpressiveTokens.CornerLargeIncreased,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    Text(
                        text = "Reconnecting to Wireless Debugging on this device...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            Text(
                text = "Wireless Debugging is disconnected or turned off. Android automatically disables it after device sleep or network changes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExpressiveButton(onClick = model::retry) {
                Text("Retry")
            }
            ExpressiveOutlinedButton(onClick = {
                settingsUnavailable = runCatching {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                }.isFailure
            }) {
                Text("Open Developer Options")
            }
            ExpressiveOutlinedButton(onClick = { showPairingOptions = !showPairingOptions }) {
                Text(if (showPairingOptions) "Hide pairing" else "Pair with new code")
            }
        }

        if (settingsUnavailable) {
            Text(
                text = "Open Developer Options from Android Settings on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (showPairingOptions || state.pairingSession.status != PairingStatus.IDLE) {
            PairingChoices(state, model, isTv)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ExpressiveButton(onClick = model::retry) {
                Text("Retry")
            }
        }
        PairingChoices(state, model, isTv)
    }
}

@Composable
private fun PairingChoices(state: UiState, model: OptimizerViewModel, isTv: Boolean) {
    val context = LocalContext.current
    var notificationDenied by rememberSaveable { mutableStateOf(false) }
    var settingsUnavailable by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationDenied = !granted
        if (granted) model.startPairing(PairingMode.NOTIFICATION)
    }
    val session = state.pairingSession
    val webUrl = session.url?.takeIf {
        session.mode == PairingMode.WEB &&
            session.status in setOf(PairingStatus.READY, PairingStatus.PAIRING, PairingStatus.FAILED)
    }

    @Composable
    fun Actions() {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = M3ExpressiveTokens.CornerExtraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pairing Setup",
                    style = LocalEmphasizedTypography.current.titleMediumEmphasized
                )
                Text(
                    text = "Enable Developer Options and Wireless Debugging. Choose a method below first, then open Wireless Debugging → Pair device with pairing code in Android settings. Leave that dialog open while entering its code.",
                    style = MaterialTheme.typography.bodyMedium
                )

                ExpressiveButton(onClick = {
                    if (Build.VERSION.SDK_INT >= 33 &&
                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else model.startPairing(PairingMode.NOTIFICATION)
                }) {
                    Text("Enter code in notification")
                }
                Text(
                    text = "Keep the Settings pairing dialog open. Pull down the notification shade and reply with its six-digit code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (notificationDenied) {
                    Text(
                        text = "Notification permission is needed for this method. You can use the web page instead.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                ExpressiveOutlinedButton(onClick = { model.startPairing(PairingMode.WEB) }) {
                    Text("Enter code on another device")
                }
                Text(
                    text = "Scan the QR code with another phone, tablet, or computer on the same local network, including an iPhone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ExpressiveOutlinedButton(onClick = {
                    settingsUnavailable = runCatching {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                    }.isFailure
                }) {
                    Text("Open Developer Options")
                }
                if (settingsUnavailable) {
                    Text(
                        text = "Open Developer Options from Android Settings on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (session.status != PairingStatus.IDLE) {
                    Surface(
                        shape = M3ExpressiveTokens.CornerMedium,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${session.mode?.name?.lowercase()?.replaceFirstChar(Char::uppercase) ?: "Pairing"}: ${session.detail}",
                                style = LocalEmphasizedTypography.current.bodyMediumEmphasized
                            )
                            if (session.status in setOf(
                                    PairingStatus.STARTING,
                                    PairingStatus.READY,
                                    PairingStatus.PAIRING
                                ) || (session.status == PairingStatus.FAILED && session.url != null)
                            ) {
                                ExpressiveOutlinedButton(onClick = model::stopPairing) {
                                    Text("Cancel pairing")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun WebDetails(url: String) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = M3ExpressiveTokens.CornerExtraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Temporary Web Pairing",
                    style = LocalEmphasizedTypography.current.titleMediumEmphasized
                )
                PairingQr(url)
                SelectionContainer {
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "This local HTTP page is temporary. Use it only on a trusted home network. The other device needs to reach this device directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (isTv) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) { Actions() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (webUrl != null) WebDetails(webUrl)
            }
        }
    } else {
        Actions()
        if (webUrl != null) WebDetails(webUrl)
    }
}

private enum class DiscoveredCategory { USER, SYSTEM }

@Composable
private fun AppsPage(state: UiState, model: OptimizerViewModel, isDark: Boolean) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val connected = state.connection == ConnectionPhase.CONNECTED
    var entry by rememberSaveable { mutableStateOf("") }
    var configuredSearch by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("") }
    var showDiscovered by rememberSaveable { mutableStateOf(false) }
    var discoveredCategory by rememberSaveable { mutableStateOf(DiscoveredCategory.USER) }

    val needed = remember(state.configured, state.allInstalled, state.records, state.versions) {
        pendingPackages(state.configured, state.allInstalled, state.versions, state.records)
    }
    val installedConfigured = remember(state.configured, state.allInstalled) {
        state.configured.filter { it in state.allInstalled }
    }
    val filteredConfigured = remember(state.configured, configuredSearch, state.appLabels) {
        if (configuredSearch.isBlank()) state.configured
        else {
            val q = configuredSearch.trim()
            state.configured.filter { id ->
                id.value.contains(q, ignoreCase = true) ||
                    (state.appLabels[id]?.contains(q, ignoreCase = true) == true)
            }
        }
    }
    val unconfiguredUser = remember(state.installed, state.configured, filter, state.appLabels) {
        val q = filter.trim()
        state.installed.filter { it !in state.configured && (
            q.isEmpty() || it.value.contains(q, ignoreCase = true) ||
                (state.appLabels[it]?.contains(q, ignoreCase = true) == true)
        ) }
    }
    val unconfiguredSystem = remember(state.systemApps, state.configured, filter, state.appLabels) {
        val q = filter.trim()
        state.systemApps.filter { it !in state.configured && (
            q.isEmpty() || it.value.contains(q, ignoreCase = true) ||
                (state.appLabels[it]?.contains(q, ignoreCase = true) == true)
        ) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "mode_filters") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !showDiscovered,
                    onClick = { showDiscovered = false },
                    label = {
                        Text(
                            "Configured (${state.configured.size})",
                            style = if (!showDiscovered) LocalEmphasizedTypography.current.labelMediumEmphasized else MaterialTheme.typography.labelMedium
                        )
                    },
                    shape = M3ExpressiveTokens.CornerFull
                )
                FilterChip(
                    selected = showDiscovered,
                    onClick = { showDiscovered = true },
                    label = {
                        Text(
                            "Discovered (${state.installed.count { it !in state.configured }})",
                            style = if (showDiscovered) LocalEmphasizedTypography.current.labelMediumEmphasized else MaterialTheme.typography.labelMedium
                        )
                    },
                    shape = M3ExpressiveTokens.CornerFull
                )
            }
        }

        if (!showDiscovered) {
            item(key = "batch_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = M3ExpressiveTokens.CornerExtraLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "Batch Optimization",
                                    style = LocalEmphasizedTypography.current.titleMediumEmphasized
                                )
                                Text(
                                    text = if (needed.isNotEmpty()) "${needed.size} packages pending optimization" else "All configured packages up to date",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (state.scanningArtState) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = M3ExpressiveTokens.CornerSmall,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    val (done, total) = state.scanProgress ?: (0 to state.configured.size)
                                    Text(
                                        text = "Checking $done/$total",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExpressiveButton(
                                onClick = model::optimizeNeeded,
                                enabled = connected && state.compileAvailable && !state.running && !state.scanningArtState && needed.isNotEmpty()
                            ) {
                                if (state.scanningArtState) {
                                    val (done, total) = state.scanProgress ?: (0 to state.configured.size)
                                    Text("Checking status ($done/$total)")
                                } else {
                                    Text("Optimize needed (${needed.size})")
                                }
                            }

                            ExpressiveTonalButton(
                                onClick = { model.optimize(installedConfigured) },
                                enabled = connected && state.compileAvailable && !state.running && !state.scanningArtState && installedConfigured.isNotEmpty()
                            ) {
                                Text("Optimize all (${installedConfigured.size})")
                            }

                            ExpressiveOutlinedButton(
                                onClick = model::refreshApps,
                                enabled = connected && !state.running && !state.scanningArtState
                            ) {
                                Text(if (state.scanningArtState) "Scanning..." else "Refresh")
                            }

                            ExpressiveOutlinedButton(
                                onClick = model::clearConfigured,
                                enabled = state.configured.isNotEmpty() && !state.running && !state.scanningArtState
                            ) {
                                Text("Remove all (${state.configured.size})")
                            }
                        }

                        if (state.scanningArtState) {
                            val (done, total) = state.scanProgress ?: (0 to 1)
                            val progress = if (total > 0) done.toFloat() / total.toFloat() else 0f
                            ExpressiveWavyProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            item(key = "add_package_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = M3ExpressiveTokens.CornerLargeIncreased,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppTextInput(
                                value = entry,
                                onValueChange = { entry = it },
                                label = "Add package ID or CSV",
                                modifier = Modifier.weight(1f)
                            )
                            ExpressiveButton(
                                onClick = {
                                    model.addPackages(entry)
                                    entry = ""
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                },
                                enabled = entry.isNotBlank()
                            ) {
                                Text("Add")
                            }
                        }
                        if (state.entryFeedback.isNotBlank()) {
                            Text(
                                text = state.entryFeedback,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            state.activeEvent?.let { event ->
                item(key = "active_event_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = M3ExpressiveTokens.CornerExtraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${event.completed}/${event.total} completed",
                                    style = LocalEmphasizedTypography.current.titleMediumEmphasized
                                )
                                if (event.phase == OptimizationPhase.COMPILING && state.running) {
                                    ElapsedText(event.atMillis, true)
                                }
                            }

                            Text(
                                text = event.packageId.value,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (event.message.isNotBlank()) {
                                Text(text = event.message, style = MaterialTheme.typography.bodySmall)
                            }

                            if (event.phase == OptimizationPhase.COMPILING && state.running) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(M3ExpressiveTokens.CornerFull),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            }
                        }
                    }
                }
            }

            if (state.configured.isNotEmpty()) {
                item(key = "configured_search") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppTextInput(
                            value = configuredSearch,
                            onValueChange = { configuredSearch = it },
                            label = "Search configured apps (${state.configured.size})",
                            modifier = Modifier.weight(1f)
                        )
                        if (configuredSearch.isNotBlank()) {
                            ExpressiveOutlinedButton(onClick = {
                                configuredSearch = ""
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }

            if (state.configured.isEmpty()) {
                item(key = "empty_configured") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = M3ExpressiveTokens.CornerLargeIncreased,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No packages configured. Switch to the Discovered tab to add apps installed on this device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (filteredConfigured.isEmpty()) {
                item(key = "empty_configured_search") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = M3ExpressiveTokens.CornerLargeIncreased,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No configured packages match \"$configuredSearch\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ExpressiveOutlinedButton(onClick = { configuredSearch = "" }) {
                                Text("Reset filter")
                            }
                        }
                    }
                }
            } else {
                items(
                    items = filteredConfigured,
                    key = { "cfg_${it.value}" }
                ) { id ->
                    ConfiguredPackageCard(
                        id = id,
                        state = state,
                        model = model,
                        isDark = isDark,
                        connected = connected
                    )
                }
            }
        } else {
            item(key = "discovered_category_filters") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = discoveredCategory == DiscoveredCategory.USER,
                        onClick = { discoveredCategory = DiscoveredCategory.USER },
                        label = {
                            val count = state.installed.count { it !in state.configured }
                            Text(
                                "User Apps ($count)",
                                style = if (discoveredCategory == DiscoveredCategory.USER) LocalEmphasizedTypography.current.labelMediumEmphasized else MaterialTheme.typography.labelMedium
                            )
                        },
                        shape = M3ExpressiveTokens.CornerFull
                    )
                    FilterChip(
                        selected = discoveredCategory == DiscoveredCategory.SYSTEM,
                        onClick = { discoveredCategory = DiscoveredCategory.SYSTEM },
                        label = {
                            val count = state.systemApps.count { it !in state.configured }
                            Text(
                                "System Apps ($count)",
                                style = if (discoveredCategory == DiscoveredCategory.SYSTEM) LocalEmphasizedTypography.current.labelMediumEmphasized else MaterialTheme.typography.labelMedium
                            )
                        },
                        shape = M3ExpressiveTokens.CornerFull
                    )
                }
            }

            if (discoveredCategory == DiscoveredCategory.USER) {
                item(key = "discovered_user_header") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = M3ExpressiveTokens.CornerExtraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Installed User Apps",
                                style = LocalEmphasizedTypography.current.titleMediumEmphasized
                            )
                            Text(
                                text = "Found ${unconfiguredUser.size} unconfigured user apps on this device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (unconfiguredUser.isNotEmpty()) {
                                ExpressiveButton(
                                    onClick = { model.addPackages(unconfiguredUser.joinToString(",") { it.value }) }
                                ) {
                                    Text("Add all ${if (filter.isNotBlank()) "filtered" else "user apps"} (${unconfiguredUser.size})")
                                }
                            }
                        }
                    }
                }

                item(key = "discovered_user_filter") {
                    AppTextInput(value = filter, onValueChange = { filter = it }, label = "Search user apps by name or ID")
                }

                items(
                    items = unconfiguredUser.take(100),
                    key = { "disc_user_${it.value}" }
                ) { id ->
                    DiscoveredPackageCard(
                        id = id,
                        label = state.appLabels[id],
                        isSystem = false,
                        model = model,
                        isDark = isDark
                    )
                }

                if (unconfiguredUser.size > 100) {
                    item(key = "discovered_user_overflow") {
                        Text(
                            text = "Showing first 100 results. Use the search to find specific apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                item(key = "discovered_system_header") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = M3ExpressiveTokens.CornerExtraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Discovered System Apps",
                                style = LocalEmphasizedTypography.current.titleMediumEmphasized
                            )
                            Text(
                                text = "Pre-installed vendor and system applications (${unconfiguredSystem.size} unconfigured). Add user-facing apps like Play Store, Chrome, or YouTube individually to compile them.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (filter.isNotBlank() && unconfiguredSystem.isNotEmpty() && unconfiguredSystem.size <= 25) {
                                ExpressiveButton(
                                    onClick = { model.addPackages(unconfiguredSystem.joinToString(",") { it.value }) }
                                ) {
                                    Text("Add all filtered (${unconfiguredSystem.size})")
                                }
                            }
                        }
                    }
                }

                item(key = "discovered_system_filter") {
                    AppTextInput(value = filter, onValueChange = { filter = it }, label = "Search system apps by name or ID")
                }

                items(
                    items = unconfiguredSystem.take(100),
                    key = { "disc_sys_${it.value}" }
                ) { id ->
                    DiscoveredPackageCard(
                        id = id,
                        label = state.appLabels[id],
                        isSystem = true,
                        model = model,
                        isDark = isDark
                    )
                }

                if (unconfiguredSystem.size > 100) {
                    item(key = "discovered_system_overflow") {
                        Text(
                            text = "Showing first 100 results. Use the search to find specific system apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfiguredPackageCard(
    id: PackageId,
    state: UiState,
    model: OptimizerViewModel,
    isDark: Boolean,
    connected: Boolean,
) {
    val installed = state.versions[id]
    val record = state.records[id]
    val label = state.appLabels[id]
    val isInstalled = id in state.allInstalled
    val isSystem = id in state.systemApps

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerLargeIncreased,
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) Color(0xFF141416) else MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (label != null) {
                        Text(
                            text = label,
                            style = LocalEmphasizedTypography.current.titleMediumEmphasized
                        )
                    }
                    Text(
                        text = id.value,
                        style = if (label != null) MaterialTheme.typography.bodySmall else LocalEmphasizedTypography.current.titleMediumEmphasized,
                        color = if (label != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                }

                CompilerFilterBadge(
                    filter = installed?.compilerFilter,
                    isInstalled = isInstalled,
                    isScanning = state.scanningArtState
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isInstalled) "Installed \u2022 v${installed?.versionName ?: "unknown"}" else "Missing from device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isSystem) {
                    Surface(
                        shape = M3ExpressiveTokens.CornerFull,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = "System",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (record != null) {
                Text(
                    text = "Last: ${record.result} \u2022 " +
                        DateFormat.getDateTimeInstance().format(Date(record.timestampMillis)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (record.result == "Success") {
                    val validationDesc = when (record.validationLevel) {
                        ValidationLevel.ART_STATE -> "Verified via ART runtime status"
                        ValidationLevel.COMMAND -> "Verified via package compiler exit status"
                    }
                    Text(
                        text = "Validation: $validationDesc",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (updatedSinceOptimization(installed?.versionCode, record)) {
                    Text(
                        text = "App updated since optimization \u2014 run it again",
                        style = LocalEmphasizedTypography.current.bodySmallEmphasized,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressiveTonalButton(
                    onClick = { model.optimize(listOf(id)) },
                    enabled = connected && state.compileAvailable && !state.running && isInstalled
                ) {
                    Text("Optimize")
                }
                ExpressiveOutlinedButton(onClick = { model.removePackage(id) }) {
                    Text("Remove")
                }
            }
        }
    }
}

@Composable
private fun DiscoveredPackageCard(
    id: PackageId,
    label: String?,
    isSystem: Boolean = false,
    model: OptimizerViewModel,
    isDark: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerLargeIncreased,
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) Color(0xFF141416) else MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (label != null) {
                        Text(
                            text = label,
                            style = LocalEmphasizedTypography.current.titleMediumEmphasized
                        )
                    }
                    if (isSystem) {
                        Surface(
                            shape = M3ExpressiveTokens.CornerFull,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = "System",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Text(
                    text = id.value,
                    style = if (label != null) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = if (label != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
            }
            ExpressiveOutlinedButton(onClick = { model.addPackages(id.value) }) {
                Text("Add")
            }
        }
    }
}

@Composable
private fun ElapsedText(startedAt: Long, active: Boolean) {
    var seconds by remember(startedAt) { mutableIntStateOf(0) }
    LaunchedEffect(startedAt, active) {
        while (active) {
            seconds = ((System.currentTimeMillis() - startedAt) / 1_000).coerceAtLeast(0).toInt()
            delay(1_000)
        }
    }
    Surface(
        shape = M3ExpressiveTokens.CornerSmall,
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Text(
            text = "Elapsed: ${seconds}s",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            softWrap = false,
            style = LocalEmphasizedTypography.current.labelSmallEmphasized,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DiagnosticsPage(state: UiState, model: OptimizerViewModel) = Page {
    Text(
        text = "Diagnostics",
        style = LocalEmphasizedTypography.current.headlineSmallEmphasized
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerExtraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Connection & Transport",
                style = LocalEmphasizedTypography.current.titleMediumEmphasized
            )
            val connectionLabel = when (state.connection) {
                ConnectionPhase.CONNECTED -> "Connected"
                ConnectionPhase.CONNECTING -> "Connecting"
                ConnectionPhase.SEARCHING_CONNECT -> "Searching for connection"
                ConnectionPhase.SEARCHING_PAIR -> "Searching for pairing"
                ConnectionPhase.PAIRING -> "Pairing"
                ConnectionPhase.NOT_PAIRED -> "Not paired"
                ConnectionPhase.UNAVAILABLE -> "Disconnected"
                ConnectionPhase.AUTH_FAILED -> "Authorization failed"
                ConnectionPhase.WRONG_DEVICE -> "Wrong device"
                ConnectionPhase.ERROR -> "Connection error"
            }
            DiagnosticRow("Status", connectionLabel)
            DiagnosticRow("Network", state.network.label)
            DiagnosticRow("ADB path", state.endpoint?.kind?.label ?: "not connected")
            DiagnosticRow(
                "Discovery",
                "${state.discoveryStatus}${if (state.connection == ConnectionPhase.CONNECTED) " (runs in background)" else ""}"
            )
            DiagnosticRow("Discovered ports", "${state.connectEndpoints.size} connection, ${state.pairingEndpoints.size} pairing")
            DiagnosticRow("Shell UID", state.shellUid.ifBlank { "unavailable" })
            DiagnosticRow(
                "Auto-enable Wireless ADB",
                if (state.secureSettingsGranted) "Granted (automatic background enable active)"
                else "Not granted (connect once via Wireless Debugging to activate)"
            )
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerExtraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "ART Capabilities",
                style = LocalEmphasizedTypography.current.titleMediumEmphasized
            )
            state.profile?.let {
                DiagnosticRow("Device", "${it.displayName} (SDK ${it.sdk})")
                DiagnosticRow(
                    "Identity",
                    if (it.strongIdentity) "stable shell identifier verified" else "model/SDK fingerprint"
                )
            }
            DiagnosticRow(
                "Compile command",
                if (state.compileAvailable) "Available (cmd package compile)" else "Unavailable"
            )
            DiagnosticRow(
                "ART inspection",
                if (state.artAvailable) "Available (pm art dump)" else "Unavailable (fallback to exit status)"
            )
        }
    }

    ExpressiveOutlinedButton(onClick = model::retry) {
        Text("Retry connection")
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = LocalEmphasizedTypography.current.bodyMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.55f)
        )
    }
}

@Composable
private fun ConsolePage(state: UiState, model: OptimizerViewModel) = Page {
    Text(
        text = "Advanced \u2022 ADB Console",
        style = LocalEmphasizedTypography.current.headlineSmallEmphasized
    )

    if (!state.consoleWarningAccepted) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = M3ExpressiveTokens.CornerExtraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Security Warning",
                    style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = "Expert feature: shell commands can change device settings or packages. Run only commands you understand.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                ExpressiveButton(
                    onClick = model::acceptConsoleWarning,
                    shape = M3ExpressiveTokens.CornerFull
                ) {
                    Text("I understand")
                }
            }
        }
        return@Page
    }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var command by rememberSaveable { mutableStateOf("") }
    AppTextInput(
        value = command,
        onValueChange = { command = it },
        label = "Command after adb shell",
        minLines = 3
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ExpressiveButton(
            onClick = {
                focusManager.clearFocus()
                keyboardController?.hide()
                model.runConsole(command)
            },
            enabled = !state.consoleRunning && !state.running && state.connection == ConnectionPhase.CONNECTED
        ) {
            Text("Run")
        }
        ExpressiveOutlinedButton(onClick = model::cancelConsole, enabled = state.consoleRunning) {
            Text("Cancel")
        }
        ExpressiveOutlinedButton(onClick = model::clearConsoleOutput) {
            Text("Clear output")
        }
    }

    if (state.consoleRunning) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
            ElapsedText(state.consoleStartedAt, true)
        }
    }

    if (state.consoleResult.isNotBlank()) {
        Surface(
            shape = M3ExpressiveTokens.CornerSmall,
            color = MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            Text(
                text = state.consoleResult,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = LocalEmphasizedTypography.current.labelSmallEmphasized
            )
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerLargeIncreased,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Box(modifier = Modifier.padding(14.dp)) {
            SelectionContainer {
                Text(
                    text = state.consoleOutput.ifEmpty { "No output" },
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerExtraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Local history (up to 20 commands)",
                    style = LocalEmphasizedTypography.current.titleSmallEmphasized,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                ExpressiveOutlinedButton(
                    onClick = model::clearConsoleHistory,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Clear history",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.consoleHistory.forEach { previous ->
                    ExpressiveOutlinedButton(
                        onClick = { command = previous },
                        shape = M3ExpressiveTokens.CornerMedium
                    ) {
                        Text(
                            text = previous.take(80),
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
