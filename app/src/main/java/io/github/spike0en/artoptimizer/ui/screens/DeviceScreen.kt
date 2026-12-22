package io.github.spike0en.artoptimizer.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.spike0en.artoptimizer.AdbConnectionKind
import io.github.spike0en.artoptimizer.ConnectionPhase
import io.github.spike0en.artoptimizer.OptimizerViewModel
import io.github.spike0en.artoptimizer.PairingMode
import io.github.spike0en.artoptimizer.PairingStatus
import io.github.spike0en.artoptimizer.ShizukuStatus
import io.github.spike0en.artoptimizer.UiState
import io.github.spike0en.artoptimizer.needsOptimization
import io.github.spike0en.artoptimizer.pendingPackages
import io.github.spike0en.artoptimizer.ui.components.ExpressiveButton
import io.github.spike0en.artoptimizer.ui.components.ExpressiveLoadingIndicator
import io.github.spike0en.artoptimizer.ui.components.ExpressiveOutlinedButton
import io.github.spike0en.artoptimizer.ui.components.ExpressiveTonalButton
import io.github.spike0en.artoptimizer.ui.components.PairingQr
import io.github.spike0en.artoptimizer.ui.theme.LocalAdaptiveLayout
import io.github.spike0en.artoptimizer.ui.theme.LocalEmphasizedTypography
import io.github.spike0en.artoptimizer.ui.theme.LocalExpressiveStatusColors
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTokens

@Composable
fun DeviceScreen(
    state: UiState,
    model: OptimizerViewModel,
    contentEntryRequester: FocusRequester,
    onOpenApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = LocalAdaptiveLayout.current
    val context = LocalContext.current
    var showPairingOptions by rememberSaveable { mutableStateOf(false) }
    var settingsUnavailable by rememberSaveable { mutableStateOf(false) }

    val pendingCount = remember(state.configured, state.allInstalled, state.versions, state.records, state.compilerFilter) {
        pendingPackages(state.configured, state.allInstalled, state.versions, state.records, state.compilerFilter).size
    }

    val primaryPane: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            DeviceHeroCard(state)

            when {
                state.connection == ConnectionPhase.CONNECTED -> {
                    val isShizuku = state.endpoint?.kind == AdbConnectionKind.SHIZUKU
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (!isShizuku) {
                            when (state.shizukuStatus) {
                                ShizukuStatus.PERMISSION_REQUIRED -> {
                                    ExpressiveButton(
                                        onClick = model::requestShizukuPermission,
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    ) {
                                        Text("Authorize Shizuku", maxLines = 1)
                                    }
                                }
                                ShizukuStatus.READY -> {
                                    ExpressiveButton(
                                        onClick = model::retry,
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    ) {
                                        Text("Switch to Shizuku", maxLines = 1)
                                    }
                                }
                                ShizukuStatus.UNAVAILABLE -> Unit
                            }
                        }
                        ExpressiveTonalButton(
                            onClick = model::retry,
                            modifier = Modifier.focusRequester(contentEntryRequester),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text("Reconnect", maxLines = 1)
                        }
                        ExpressiveTonalButton(
                            onClick = model::disconnectAndTurnOffWirelessDebugging,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(if (isShizuku) "Disconnect Shizuku" else "Disconnect ADB", maxLines = 1)
                        }
                        if (!isShizuku) {
                            ExpressiveOutlinedButton(
                                onClick = model::pairAgain,
                                enabled = state.pairingSession.status !in setOf(
                                    PairingStatus.STARTING,
                                    PairingStatus.READY,
                                    PairingStatus.PAIRING,
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text("Pair again", maxLines = 1)
                            }
                        }
                    }
                }
                state.isPaired -> {
                    if (state.connection == ConnectionPhase.SEARCHING_CONNECT ||
                        state.connection == ConnectionPhase.CONNECTING
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = M3ExpressiveTokens.CornerLargeIncreased,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                ExpressiveLoadingIndicator(size = 40.dp)
                                Text(
                                    text = "Reconnecting to Wireless Debugging on this device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Wireless Debugging is off or disconnected. Android can turn it off after sleep or network changes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (state.shizukuStatus) {
                            ShizukuStatus.PERMISSION_REQUIRED -> {
                                ExpressiveButton(
                                    onClick = model::requestShizukuPermission,
                                    modifier = Modifier.focusRequester(contentEntryRequester),
                                ) {
                                    Text("Authorize Shizuku")
                                }
                                ExpressiveOutlinedButton(onClick = model::retry) {
                                    Text("Retry")
                                }
                            }
                            ShizukuStatus.READY -> {
                                ExpressiveButton(
                                    onClick = model::retry,
                                    modifier = Modifier.focusRequester(contentEntryRequester),
                                ) {
                                    Text("Connect via Shizuku")
                                }
                            }
                            ShizukuStatus.UNAVAILABLE -> {
                                ExpressiveButton(
                                    onClick = model::retry,
                                    modifier = Modifier.focusRequester(contentEntryRequester),
                                ) {
                                    Text("Retry")
                                }
                            }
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
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                else -> {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (state.shizukuStatus) {
                            ShizukuStatus.PERMISSION_REQUIRED -> {
                                ExpressiveButton(
                                    onClick = model::requestShizukuPermission,
                                    modifier = Modifier.focusRequester(contentEntryRequester),
                                ) {
                                    Text("Authorize Shizuku")
                                }
                                ExpressiveOutlinedButton(onClick = model::retry) {
                                    Text("Retry")
                                }
                            }
                            ShizukuStatus.READY -> {
                                ExpressiveButton(
                                    onClick = model::retry,
                                    modifier = Modifier.focusRequester(contentEntryRequester),
                                ) {
                                    Text("Connect via Shizuku")
                                }
                            }
                            ShizukuStatus.UNAVAILABLE -> {
                                ExpressiveButton(
                                    onClick = model::retry,
                                    modifier = Modifier.focusRequester(contentEntryRequester),
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val needsPairingPanel = state.connection != ConnectionPhase.CONNECTED &&
        (!state.isPaired || showPairingOptions || state.pairingSession.status != PairingStatus.IDLE)

    val secondaryPane: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (needsPairingPanel) {
                PairingChoicesCard(state, model)
            } else if (state.connection == ConnectionPhase.CONNECTED) {
                QuickOverviewCard(
                    state = state,
                    pendingCount = pendingCount,
                    onOpenApps = onOpenApps,
                )
            }
        }
    }

    if (layout.useTwoPane) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                primaryPane()
            }
            Column(Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                secondaryPane()
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            primaryPane()
            secondaryPane()
        }
    }
}

@Composable
private fun DeviceHeroCard(state: UiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerExtraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = state.profile?.let { "${it.manufacturer} ${it.model}" } ?: "This device",
                        style = LocalEmphasizedTypography.current.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    state.profile?.let {
                        Text(
                            text = "Android ${it.release} · API ${it.sdk}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Surface(
                    shape = M3ExpressiveTokens.nestedCorner(28.dp, 20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = if (state.endpoint?.kind == AdbConnectionKind.SHIZUKU) "Shizuku" else state.network.label,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            state.endpoint?.let {
                Text(
                    text = "ADB transport: ${it.kind.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = state.detail.ifBlank {
                    if (!state.isPaired) {
                        "Compiles selected apps ahead of time with Android ART (speed mode). Pair this device once over Wireless Debugging to start."
                    } else {
                        "Turn on Wireless Debugging in Developer Options."
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (state.networkNotice.isNotBlank()) {
                Surface(
                    shape = M3ExpressiveTokens.CornerMedium,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Text(
                        text = state.networkNotice,
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.network.hasEthernet) {
                val ethernetConnected = state.connection == ConnectionPhase.CONNECTED &&
                    state.endpoint?.kind == AdbConnectionKind.ETHERNET_TCP
                Text(
                    text = if (ethernetConnected) {
                        "Ethernet ADB is not encrypted. Use it only on a trusted local network."
                    } else {
                        "Turn on USB debugging in Developer Options and accept the authorization prompt. Ethernet ADB is not encrypted. Use it only on a trusted local network."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun QuickOverviewCard(
    state: UiState,
    pendingCount: Int,
    onOpenApps: () -> Unit,
) {
    val statusColors = LocalExpressiveStatusColors.current
    val optimizedCount = remember(state.configured, state.allInstalled, state.versions, state.records, state.compilerFilter) {
        state.configured.count { id ->
            id in state.allInstalled && !needsOptimization(state.versions[id], state.records[id], state.compilerFilter)
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerExtraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Runtime overview",
                style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverviewMetricChip("Configured", state.configured.size.toString())
                OverviewMetricChip("Optimized", optimizedCount.toString())
                OverviewMetricChip("Pending", pendingCount.toString())
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = M3ExpressiveTokens.CornerSmall,
                    color = if (state.compileAvailable) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = if (state.compileAvailable) "Compile ready" else "Compile unavailable",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                        color = if (state.compileAvailable) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                Surface(
                    shape = M3ExpressiveTokens.CornerSmall,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = if (state.artAvailable) "ART status check" else "Exit-code check",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                        color = if (state.artAvailable) statusColors.connected else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = M3ExpressiveTokens.CornerSmall,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "Mode: ${state.compilerFilter.flag}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            ExpressiveButton(onClick = onOpenApps) {
                Text(if (pendingCount > 0) "Review pending apps ($pendingCount)" else "Open apps")
            }
        }
    }
}

@Composable
private fun OverviewMetricChip(
    label: String,
    value: String,
) {
    Surface(
        shape = M3ExpressiveTokens.CornerMedium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PairingChoicesCard(state: UiState, model: OptimizerViewModel) {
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerExtraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Pairing setup",
                style = LocalEmphasizedTypography.current.titleMediumEmphasized,
            )
            Text(
                text = "1. Turn on Developer Options and Wireless Debugging.\n2. Start a pairing method below.\n3. Open Pair device with pairing code in Settings and keep it open.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            if (notificationDenied) {
                Text(
                    text = "Allow notifications to reply with the pairing code, or use the web page option below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            ExpressiveOutlinedButton(onClick = { model.startPairing(PairingMode.WEB) }) {
                Text("Enter code on another device")
            }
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
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (session.status != PairingStatus.IDLE) {
                Surface(
                    shape = M3ExpressiveTokens.CornerMedium,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${session.mode?.name?.lowercase()?.replaceFirstChar(Char::uppercase) ?: "Pairing"}: ${session.detail}",
                            style = LocalEmphasizedTypography.current.bodyMediumEmphasized,
                        )
                        if (session.status in setOf(
                                PairingStatus.STARTING,
                                PairingStatus.READY,
                                PairingStatus.PAIRING,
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

    if (webUrl != null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = M3ExpressiveTokens.CornerExtraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Temporary web pairing",
                    style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                )
                PairingQr(webUrl)
                SelectionContainer {
                    Text(
                        text = webUrl,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = "This local HTTP page stays open briefly. Use it only on a trusted local network.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
