package io.github.spike0en.artoptimizer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.spike0en.artoptimizer.CompilerFilter
import io.github.spike0en.artoptimizer.ConnectionPhase
import io.github.spike0en.artoptimizer.OptimizationEvent
import io.github.spike0en.artoptimizer.OptimizationPhase
import io.github.spike0en.artoptimizer.OptimizerViewModel
import io.github.spike0en.artoptimizer.PackageId
import io.github.spike0en.artoptimizer.UiState
import io.github.spike0en.artoptimizer.ValidationLevel
import io.github.spike0en.artoptimizer.pendingPackages
import io.github.spike0en.artoptimizer.updatedSinceOptimization
import io.github.spike0en.artoptimizer.ui.components.CompilerFilterBadge
import io.github.spike0en.artoptimizer.ui.components.ElapsedText
import io.github.spike0en.artoptimizer.ui.components.ExpressiveButton
import io.github.spike0en.artoptimizer.ui.components.ExpressiveFilterChip
import io.github.spike0en.artoptimizer.ui.components.ExpressiveOutlinedButton
import io.github.spike0en.artoptimizer.ui.components.ExpressiveTonalButton
import io.github.spike0en.artoptimizer.ui.components.ExpressiveWavyIndeterminateProgressIndicator
import io.github.spike0en.artoptimizer.ui.components.ExpressiveWavyProgressIndicator
import io.github.spike0en.artoptimizer.ui.components.PackageEntryInput
import io.github.spike0en.artoptimizer.ui.components.SearchInput
import io.github.spike0en.artoptimizer.ui.theme.LocalAdaptiveLayout
import io.github.spike0en.artoptimizer.ui.theme.LocalEmphasizedTypography
import io.github.spike0en.artoptimizer.ui.theme.LocalIsTv
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTokens
import java.text.DateFormat
import java.util.Date

private enum class DiscoveredCategory { USER, SYSTEM }

@Composable
fun AppsScreen(
    state: UiState,
    model: OptimizerViewModel,
    contentEntryRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val layout = LocalAdaptiveLayout.current
    val isTv = LocalIsTv.current
    val focusManager = LocalFocusManager.current
    val connected = state.connection == ConnectionPhase.CONNECTED

    var configuredSearch by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("") }
    var showDiscovered by rememberSaveable { mutableStateOf(false) }
    var discoveredCategory by rememberSaveable { mutableStateOf(DiscoveredCategory.USER) }
    val batchFallbackFocus = remember { FocusRequester() }
    val discoveredFallbackFocus = remember { FocusRequester() }
    var requestFallbackFocus by remember { mutableStateOf(false) }

    val needed = remember(state.configured, state.allInstalled, state.records, state.versions, state.compilerFilter) {
        pendingPackages(state.configured, state.allInstalled, state.versions, state.records, state.compilerFilter)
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
        state.installed.filter {
            it !in state.configured && (
                q.isEmpty() || it.value.contains(q, ignoreCase = true) ||
                    (state.appLabels[it]?.contains(q, ignoreCase = true) == true)
                )
        }
    }
    val unconfiguredSystem = remember(state.systemApps, state.configured, filter, state.appLabels) {
        val q = filter.trim()
        state.systemApps.filter {
            it !in state.configured && (
                q.isEmpty() || it.value.contains(q, ignoreCase = true) ||
                    (state.appLabels[it]?.contains(q, ignoreCase = true) == true)
                )
        }
    }

    LaunchedEffect(requestFallbackFocus, showDiscovered, filteredConfigured.size, unconfiguredUser.size, unconfiguredSystem.size) {
        if (requestFallbackFocus && isTv) {
            requestFallbackFocus = false
            val target = if (showDiscovered) discoveredFallbackFocus else batchFallbackFocus
            runCatching { target.requestFocus() }
        }
    }

    val activeSearch = if (!showDiscovered) configuredSearch else filter
    val searchCount = when {
        !showDiscovered -> state.configured.size
        discoveredCategory == DiscoveredCategory.USER -> unconfiguredUser.size
        else -> unconfiguredSystem.size
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val filterChips: @Composable () -> Unit = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressiveFilterChip(
                    selected = !showDiscovered,
                    onClick = { showDiscovered = false },
                    modifier = Modifier.focusRequester(contentEntryRequester),
                    label = {
                        Text(
                            text = "Configured (${state.configured.size})",
                            style = if (!showDiscovered) {
                                LocalEmphasizedTypography.current.labelMediumEmphasized
                            } else {
                                MaterialTheme.typography.labelMedium
                            },
                            maxLines = 1,
                        )
                    },
                )
                ExpressiveFilterChip(
                    selected = showDiscovered,
                    onClick = { showDiscovered = true },
                    label = {
                        val total = unconfiguredUser.size + unconfiguredSystem.size
                        Text(
                            text = "Discovered ($total)",
                            style = if (showDiscovered) {
                                LocalEmphasizedTypography.current.labelMediumEmphasized
                            } else {
                                MaterialTheme.typography.labelMedium
                            },
                            maxLines = 1,
                        )
                    },
                )
                if (showDiscovered) {
                    ExpressiveFilterChip(
                        selected = discoveredCategory == DiscoveredCategory.USER,
                        onClick = { discoveredCategory = DiscoveredCategory.USER },
                        label = {
                            val count = state.installed.count { it !in state.configured }
                            Text(
                                text = "User ($count)",
                                style = if (discoveredCategory == DiscoveredCategory.USER) {
                                    LocalEmphasizedTypography.current.labelMediumEmphasized
                                } else {
                                    MaterialTheme.typography.labelMedium
                                },
                                maxLines = 1,
                            )
                        },
                    )
                    ExpressiveFilterChip(
                        selected = discoveredCategory == DiscoveredCategory.SYSTEM,
                        onClick = { discoveredCategory = DiscoveredCategory.SYSTEM },
                        label = {
                            val count = state.systemApps.count { it !in state.configured }
                            Text(
                                text = "System ($count)",
                                style = if (discoveredCategory == DiscoveredCategory.SYSTEM) {
                                    LocalEmphasizedTypography.current.labelMediumEmphasized
                                } else {
                                    MaterialTheme.typography.labelMedium
                                },
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
        }

        val searchControls: @Composable (Modifier) -> Unit = { searchMod ->
            Row(
                modifier = searchMod,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchInput(
                    value = activeSearch,
                    onValueChange = { query ->
                        if (!showDiscovered) configuredSearch = query else filter = query
                    },
                    count = searchCount,
                    modifier = if (layout.isCompact) Modifier.weight(1f) else Modifier.widthIn(max = 260.dp),
                )
                if (isTv && activeSearch.isNotBlank()) {
                    ExpressiveOutlinedButton(
                        onClick = {
                            if (!showDiscovered) configuredSearch = "" else filter = ""
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        if (layout.useTwoPane) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f, fill = false)) { filterChips() }
                searchControls(Modifier.padding(start = 12.dp))
            }
        } else {
            filterChips()
            searchControls(Modifier.fillMaxWidth())
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(layout.gridColumns),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        ) {
            if (!showDiscovered) {
                item(key = "batch_card", span = { GridItemSpan(maxLineSpan) }) {
                    BatchOptimizationCard(
                        state = state,
                        connected = connected,
                        neededCount = needed.size,
                        installedConfiguredCount = installedConfigured.size,
                        fallbackFocus = batchFallbackFocus,
                        onOptimizeNeeded = {
                            if (!state.running && !state.scanningArtState) model.optimizeNeeded()
                        },
                        onOptimizeAll = {
                            if (!state.running && !state.scanningArtState) model.optimize(installedConfigured)
                        },
                        onRefresh = {
                            if (!state.running && !state.scanningArtState) model.refreshApps()
                        },
                        onClearConfigured = {
                            if (isTv) requestFallbackFocus = true
                            if (!state.running && !state.scanningArtState) model.clearConfigured()
                        },
                        onAddPackages = model::addPackages,
                        onSelectFilter = model::setCompilerFilter,
                    )
                }

                state.activeEvent?.let { event ->
                    item(key = "active_event", span = { GridItemSpan(maxLineSpan) }) {
                        ActiveEventCard(event = event, isRunning = state.running)
                    }
                }

                if (state.configured.isEmpty()) {
                    item(key = "empty_configured", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyStateCard(
                            text = "No apps configured yet. Open Discovered to add installed apps, or enter a package ID above.",
                        )
                    }
                } else if (filteredConfigured.isEmpty()) {
                    item(key = "empty_search", span = { GridItemSpan(maxLineSpan) }) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = M3ExpressiveTokens.CornerLargeIncreased,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "No configured packages match \"$configuredSearch\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                ExpressiveOutlinedButton(onClick = { configuredSearch = "" }) {
                                    Text("Reset filter")
                                }
                            }
                        }
                    }
                } else {
                    items(items = filteredConfigured, key = { "cfg_${it.value}" }) { id ->
                        ConfiguredPackageCard(
                            id = id,
                            state = state,
                            model = model,
                            connected = connected,
                            isTv = isTv,
                            onRemoved = {
                                if (isTv) {
                                    val moved = focusManager.moveFocus(FocusDirection.Down) ||
                                        focusManager.moveFocus(FocusDirection.Up) ||
                                        focusManager.moveFocus(FocusDirection.Left)
                                    if (!moved) requestFallbackFocus = true
                                }
                            },
                        )
                    }
                }
            } else {
                val isUser = discoveredCategory == DiscoveredCategory.USER
                val sourceList = if (isUser) unconfiguredUser else unconfiguredSystem

                item(
                    key = if (isUser) "disc_user_hdr" else "disc_sys_hdr",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = M3ExpressiveTokens.CornerExtraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (isUser) "Installed user apps" else "Discovered system apps",
                                style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                            )
                            Text(
                                text = if (isUser) {
                                    if (sourceList.size == 1) "1 user app not yet in your list."
                                    else "${sourceList.size} user apps not yet in your list."
                                } else {
                                    "${sourceList.size} system apps not yet in your list. Add only user-facing apps such as Play Store or YouTube."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val showBulkAdd = sourceList.isNotEmpty() &&
                                (isUser || (filter.isNotBlank() && sourceList.size <= 25))
                            if (showBulkAdd) {
                                ExpressiveButton(
                                    onClick = {
                                        if (isTv) requestFallbackFocus = true
                                        model.addPackages(sourceList.joinToString(",") { it.value })
                                    },
                                    modifier = Modifier.focusRequester(discoveredFallbackFocus),
                                ) {
                                    val scopeText = if (filter.isNotBlank()) "filtered" else "user apps"
                                    Text("Add all $scopeText (${sourceList.size})")
                                }
                            }
                        }
                    }
                }

                items(
                    items = sourceList.take(100),
                    key = { (if (isUser) "disc_u_" else "disc_s_") + it.value },
                ) { id ->
                    DiscoveredPackageCard(
                        id = id,
                        label = state.appLabels[id],
                        isSystem = !isUser,
                        onAdd = {
                            if (isTv) {
                                val moved = focusManager.moveFocus(FocusDirection.Down) ||
                                    focusManager.moveFocus(FocusDirection.Up) ||
                                    focusManager.moveFocus(FocusDirection.Left)
                                if (!moved) requestFallbackFocus = true
                            }
                            model.addPackages(id.value)
                        },
                    )
                }

                if (sourceList.size > 100) {
                    item(key = "disc_overflow", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "Showing first 100 results. Use search to find specific apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchOptimizationCard(
    state: UiState,
    connected: Boolean,
    neededCount: Int,
    installedConfiguredCount: Int,
    fallbackFocus: FocusRequester,
    onOptimizeNeeded: () -> Unit,
    onOptimizeAll: () -> Unit,
    onRefresh: () -> Unit,
    onClearConfigured: () -> Unit,
    onAddPackages: (String) -> Unit,
    onSelectFilter: (CompilerFilter) -> Unit,
) {
    val layout = LocalAdaptiveLayout.current
    val isTv = LocalIsTv.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerExtraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isTv && layout.useTwoPane) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Batch optimization",
                            style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                        )
                        Text(
                            text = when (neededCount) {
                                0 -> "All configured apps meet ${state.compilerFilter.flag}."
                                1 -> "1 app needs ${state.compilerFilter.flag} compilation."
                                else -> "$neededCount apps need ${state.compilerFilter.flag} compilation."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.scanningArtState) {
                            val (done, total) = state.scanProgress ?: (0 to state.configured.size)
                            Surface(
                                shape = M3ExpressiveTokens.CornerSmall,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "Checking $done/$total",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        PackageEntryInput(onSubmit = onAddPackages)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Batch optimization",
                            style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                        )
                        if (state.scanningArtState) {
                            val (done, total) = state.scanProgress ?: (0 to state.configured.size)
                            Surface(
                                shape = M3ExpressiveTokens.CornerSmall,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "$done/$total",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                    Text(
                        text = when (neededCount) {
                            0 -> "All configured apps meet ${state.compilerFilter.flag}."
                            1 -> "1 app needs ${state.compilerFilter.flag} compilation."
                            else -> "$neededCount apps need ${state.compilerFilter.flag} compilation."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PackageEntryInput(onSubmit = onAddPackages)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompilerFilter.entries.forEach { option ->
                        val selected = state.compilerFilter == option
                        ExpressiveFilterChip(
                            selected = selected,
                            onClick = { onSelectFilter(option) },
                            enabled = !state.running,
                            label = {
                                Text(
                                    text = option.flag,
                                    style = if (selected) {
                                        LocalEmphasizedTypography.current.labelMediumEmphasized
                                    } else {
                                        MaterialTheme.typography.labelMedium
                                    },
                                    maxLines = 1,
                                )
                            },
                        )
                    }
                }
                val helperText = when (state.compilerFilter) {
                    CompilerFilter.SPEED -> if (isTv) {
                        "Compiles all code ahead of time. Recommended for Android TV."
                    } else {
                        "Compiles all code ahead of time. Uses more storage on phones."
                    }
                    CompilerFilter.SPEED_PROFILE -> if (isTv) {
                        "Compiles used code paths and saves storage. Skips apps already on speed."
                    } else {
                        "Compiles used code paths and skips apps already on speed. Recommended for phones."
                    }
                }
                Text(
                    text = helperText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressiveButton(
                    onClick = onOptimizeNeeded,
                    enabled = connected && state.compileAvailable && neededCount > 0,
                    modifier = Modifier.focusRequester(fallbackFocus),
                ) {
                    Text(
                        when {
                            state.running -> "Optimizing..."
                            state.scanningArtState -> {
                                val (done, total) = state.scanProgress ?: (0 to state.configured.size)
                                "Checking ($done/$total)"
                            }
                            else -> "Optimize needed ($neededCount)"
                        },
                    )
                }
                ExpressiveTonalButton(
                    onClick = onOptimizeAll,
                    enabled = connected && state.compileAvailable && installedConfiguredCount > 0,
                ) {
                    Text("Optimize all ($installedConfiguredCount)")
                }
                ExpressiveOutlinedButton(
                    onClick = onRefresh,
                    enabled = connected && !state.running && !state.scanningArtState,
                ) {
                    Text(if (state.scanningArtState) "Scanning..." else "Refresh")
                }
                ExpressiveOutlinedButton(
                    onClick = onClearConfigured,
                    enabled = state.configured.isNotEmpty() && !state.running,
                ) {
                    Text("Remove all (${state.configured.size})")
                }
            }

            if (state.entryFeedback.isNotBlank()) {
                Text(
                    text = state.entryFeedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (state.scanningArtState) {
                val (done, total) = state.scanProgress ?: (0 to 1)
                val progress = if (total > 0) done.toFloat() / total.toFloat() else 0f
                ExpressiveWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ActiveEventCard(
    event: OptimizationEvent,
    isRunning: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerExtraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${event.completed}/${event.total} completed",
                    style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                )
                if (event.phase == OptimizationPhase.COMPILING && isRunning) {
                    ElapsedText(event.atMillis, true)
                }
            }
            Text(
                text = "${event.phase.name.lowercase().replaceFirstChar(Char::uppercase)}: ${event.packageId.value}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (event.message.isNotBlank()) {
                Text(text = event.message, style = MaterialTheme.typography.bodySmall)
            }
            if (event.phase == OptimizationPhase.COMPILING && isRunning) {
                ExpressiveWavyIndeterminateProgressIndicator(modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun EmptyStateCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerLargeIncreased,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ConfiguredPackageCard(
    id: PackageId,
    state: UiState,
    model: OptimizerViewModel,
    connected: Boolean,
    isTv: Boolean,
    onRemoved: () -> Unit,
) {
    val installed = state.versions[id]
    val record = state.records[id]
    val label = state.appLabels[id]
    val isInstalled = id in state.allInstalled
    val isSystem = id in state.systemApps
    val formattedTime = remember(record?.timestampMillis) {
        record?.let { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it.timestampMillis)) }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerLargeIncreased,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = label ?: id.value,
                        style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (label != null) {
                        Text(
                            text = id.value,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                CompilerFilterBadge(
                    filter = installed?.compilerFilter,
                    isInstalled = isInstalled,
                    isScanning = state.scanningArtState,
                    targetFilter = state.compilerFilter,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isInstalled) "Installed · v${installed?.versionName ?: "unknown"}" else "Missing from device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isSystem) {
                    Surface(
                        shape = M3ExpressiveTokens.CornerFull,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = "System",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            val uncompiledHint = when (installed?.compilerFilter) {
                null, "speed", "speed-profile" -> null
                "run-from-apk" -> "Not compiled yet. Runs directly from APK."
                "unknown" -> "Compiler state unavailable from Android."
                else -> "Not compiled ahead of time yet."
            }
            if (isInstalled && uncompiledHint != null) {
                Text(
                    text = uncompiledHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (record != null) {
                val validationLabel = when {
                    record.result != "Success" -> record.result
                    record.validationLevel == ValidationLevel.ART_STATE -> "${record.filter} · ART verified"
                    else -> "${record.filter} · command validated"
                }
                Text(
                    text = "$validationLabel · ${formattedTime.orEmpty()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (updatedSinceOptimization(installed?.versionCode, record)) {
                    Text(
                        text = "Updated since optimization. Compile again.",
                        style = LocalEmphasizedTypography.current.bodySmallEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            val isActivelyCompiling = state.activeEvent?.packageId == id && state.running
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressiveTonalButton(
                    onClick = {
                        if (!state.running && isInstalled && connected && state.compileAvailable) {
                            model.optimize(listOf(id))
                        }
                    },
                    enabled = connected && state.compileAvailable && isInstalled && !state.running,
                    contentPadding = PaddingValues(horizontal = if (isTv) 16.dp else 18.dp, vertical = 8.dp),
                ) {
                    Text(
                        when {
                            isActivelyCompiling -> "Compiling..."
                            state.running -> "Busy"
                            else -> "Optimize"
                        },
                    )
                }
                ExpressiveOutlinedButton(
                    onClick = {
                        onRemoved()
                        model.removePackage(id)
                    },
                    enabled = !state.running,
                    contentPadding = PaddingValues(horizontal = if (isTv) 16.dp else 18.dp, vertical = 8.dp),
                ) {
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
    isSystem: Boolean,
    onAdd: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = M3ExpressiveTokens.CornerLargeIncreased,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = label ?: id.value,
                        style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isSystem) {
                        Surface(
                            shape = M3ExpressiveTokens.CornerFull,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                text = "System",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (label != null) {
                    Text(
                        text = id.value,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            ExpressiveOutlinedButton(
                onClick = onAdd,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text("Add")
            }
        }
    }
}
