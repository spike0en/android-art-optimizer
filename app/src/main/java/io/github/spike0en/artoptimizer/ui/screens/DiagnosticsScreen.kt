package io.github.spike0en.artoptimizer.ui.screens

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.flyfishxu.kadb.mdns.MdnsStatus
import io.github.spike0en.artoptimizer.AdbConnectionKind
import io.github.spike0en.artoptimizer.ConnectionPhase
import io.github.spike0en.artoptimizer.OptimizerViewModel
import io.github.spike0en.artoptimizer.UiState
import io.github.spike0en.artoptimizer.ui.components.ExpressiveOutlinedButton
import io.github.spike0en.artoptimizer.ui.components.tvFocusHighlight
import io.github.spike0en.artoptimizer.ui.theme.LocalAdaptiveLayout
import io.github.spike0en.artoptimizer.ui.theme.LocalEmphasizedTypography
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTokens

@Composable
fun DiagnosticsScreen(
    state: UiState,
    model: OptimizerViewModel,
    contentEntryRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val layout = LocalAdaptiveLayout.current

    val connectionCard: @Composable (Modifier) -> Unit = { cardMod ->
        Card(
            modifier = cardMod
                .fillMaxWidth()
                .tvFocusHighlight(M3ExpressiveTokens.CornerExtraLarge, focusedScale = 1.015f)
                .focusable(),
            shape = M3ExpressiveTokens.CornerExtraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Connection and transport",
                    style = LocalEmphasizedTypography.current.titleMediumEmphasized,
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
                val isShizuku = state.endpoint?.kind == AdbConnectionKind.SHIZUKU
                val discoveryLabel = when {
                    isShizuku -> "Not used (Shizuku)"
                    state.discoveryStatus == MdnsStatus.STARTED -> if (state.connection == ConnectionPhase.CONNECTED) "Running in background" else "Running"
                    state.discoveryStatus == MdnsStatus.STOPPED -> if (state.connection == ConnectionPhase.CONNECTED) "Paused (connected)" else "Stopped"
                    else -> state.discoveryStatus.name.lowercase().replaceFirstChar(Char::uppercase)
                }
                val portsLabel = when {
                    isShizuku -> "Not used (Shizuku)"
                    state.connectEndpoints.isEmpty() && state.pairingEndpoints.isEmpty() ->
                        if (state.endpoint?.kind == AdbConnectionKind.ETHERNET_TCP) "Not used (Ethernet)" else "None found"
                    else -> "${state.connectEndpoints.size} connect, ${state.pairingEndpoints.size} pairing"
                }
                DiagnosticRow("Status", connectionLabel)
                DiagnosticRow(
                    "Network",
                    if (isShizuku && state.network.links.isEmpty()) "Not required (Shizuku)" else state.network.label,
                )
                DiagnosticRow("ADB path", state.endpoint?.kind?.label ?: "Not connected")
                DiagnosticRow("Discovery", discoveryLabel)
                DiagnosticRow("Discovered ports", portsLabel)
                DiagnosticRow("Shell UID", state.shellUid.ifBlank { "Unavailable" })
                DiagnosticRow(
                    "Auto-enable Wi-Fi ADB",
                    when {
                        isShizuku -> "Not needed (Shizuku)"
                        state.secureSettingsGranted -> "Granted"
                        else -> "Not granted"
                    },
                )
            }
        }
    }

    val artCard: @Composable (Modifier) -> Unit = { cardMod ->
        Card(
            modifier = cardMod
                .fillMaxWidth()
                .tvFocusHighlight(M3ExpressiveTokens.CornerExtraLarge, focusedScale = 1.015f)
                .focusable(),
            shape = M3ExpressiveTokens.CornerExtraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "ART capabilities",
                    style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                )
                state.profile?.let {
                    DiagnosticRow("Device", "${it.manufacturer} ${it.model} · Android ${it.release} (API ${it.sdk})")
                    DiagnosticRow(
                        "Identity",
                        if (it.strongIdentity) "Verified (device ID)" else "Basic (model and API only)",
                    )
                }
                DiagnosticRow("Compiler filter", "${state.compilerFilter.flag} (-m ${state.compilerFilter.flag} -f)")
                DiagnosticRow(
                    "Compile command",
                    if (state.compileAvailable) "Ready (cmd package compile)" else "Unavailable",
                )
                DiagnosticRow(
                    "ART inspection",
                    if (state.artAvailable) "Ready (pm art dump)" else "Fallback (command exit code)",
                )
                DiagnosticRow("Configured apps", state.configured.size.toString())
                DiagnosticRow("User apps found", state.installed.size.toString())
                DiagnosticRow("System apps found", state.systemApps.size.toString())
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Diagnostics",
            style = LocalEmphasizedTypography.current.headlineSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (layout.useTwoPane) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Top,
            ) {
                connectionCard(Modifier.weight(1f).fillMaxHeight())
                artCard(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            connectionCard(Modifier)
            artCard(Modifier)
        }

        ExpressiveOutlinedButton(
            onClick = model::retry,
            modifier = Modifier.focusRequester(contentEntryRequester),
        ) {
            Text("Retry connection")
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.44f),
        )
        Text(
            text = value,
            style = LocalEmphasizedTypography.current.bodyMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.56f),
        )
    }
}
