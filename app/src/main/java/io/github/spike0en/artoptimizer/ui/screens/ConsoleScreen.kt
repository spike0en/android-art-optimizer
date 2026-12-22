package io.github.spike0en.artoptimizer.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.spike0en.artoptimizer.ConnectionPhase
import io.github.spike0en.artoptimizer.OptimizerViewModel
import io.github.spike0en.artoptimizer.UiState
import io.github.spike0en.artoptimizer.ui.components.ConsoleCommandInput
import io.github.spike0en.artoptimizer.ui.components.ElapsedText
import io.github.spike0en.artoptimizer.ui.components.ExpressiveButton
import io.github.spike0en.artoptimizer.ui.components.ExpressiveLoadingIndicator
import io.github.spike0en.artoptimizer.ui.components.ExpressiveOutlinedButton
import io.github.spike0en.artoptimizer.ui.components.tvFocusHighlight
import io.github.spike0en.artoptimizer.ui.theme.LocalAdaptiveLayout
import io.github.spike0en.artoptimizer.ui.theme.LocalEmphasizedTypography
import io.github.spike0en.artoptimizer.ui.theme.LocalIsTv
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTokens

@Composable
fun ConsoleScreen(
    state: UiState,
    model: OptimizerViewModel,
    contentEntryRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val layout = LocalAdaptiveLayout.current
    val isTv = LocalIsTv.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Advanced ADB console",
            style = LocalEmphasizedTypography.current.headlineSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (!state.consoleWarningAccepted) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = M3ExpressiveTokens.CornerExtraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Security warning",
                        style = LocalEmphasizedTypography.current.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = "Shell commands can change device settings or app data. Run only commands you trust. Built-in optimizer actions never use this console.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    ExpressiveButton(
                        onClick = model::acceptConsoleWarning,
                        modifier = Modifier.focusRequester(contentEntryRequester),
                    ) {
                        Text("I understand")
                    }
                }
            }
            return@Column
        }

        var command by rememberSaveable { mutableStateOf("") }
        var copiedNotice by rememberSaveable { mutableStateOf(false) }

        val controlsPane: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ConsoleCommandInput(
                    value = command,
                    onValueChange = { command = it },
                    modifier = Modifier.focusRequester(contentEntryRequester),
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExpressiveButton(
                        onClick = {
                            if (!isTv) focusManager.clearFocus()
                            keyboard?.hide()
                            copiedNotice = false
                            if (!state.consoleRunning && !state.running) {
                                model.runConsole(command)
                            }
                        },
                        enabled = state.connection == ConnectionPhase.CONNECTED && !state.consoleRunning,
                    ) {
                        Text(if (state.consoleRunning) "Running..." else "Run")
                    }
                    ExpressiveOutlinedButton(
                        onClick = model::cancelConsole,
                        enabled = state.consoleRunning,
                    ) {
                        Text("Cancel")
                    }
                    ExpressiveOutlinedButton(
                        onClick = {
                            copiedNotice = false
                            model.clearConsoleOutput()
                        },
                        enabled = state.consoleOutput.isNotEmpty() || state.consoleResult.isNotEmpty(),
                    ) {
                        Text("Clear output")
                    }
                    ExpressiveOutlinedButton(
                        onClick = {
                            val cb = context.getSystemService(ClipboardManager::class.java)
                            cb?.setPrimaryClip(ClipData.newPlainText("ADB output", state.consoleOutput))
                            copiedNotice = true
                        },
                        enabled = state.consoleOutput.isNotEmpty(),
                    ) {
                        Text(if (copiedNotice) "Copied" else "Copy output")
                    }
                }

                if (state.consoleRunning) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExpressiveLoadingIndicator(size = 32.dp)
                        ElapsedText(state.consoleStartedAt, true)
                    }
                }

                if (state.consoleResult.isNotBlank()) {
                    Surface(
                        shape = M3ExpressiveTokens.CornerSmall,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = state.consoleResult,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = M3ExpressiveTokens.CornerExtraLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Recent commands (${state.consoleHistory.size}/20)",
                                style = LocalEmphasizedTypography.current.titleSmallEmphasized,
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(8.dp))
                            ExpressiveOutlinedButton(
                                onClick = model::clearConsoleHistory,
                                enabled = state.consoleHistory.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("Clear history", maxLines = 1, softWrap = false)
                            }
                        }

                        if (state.consoleHistory.isEmpty()) {
                            Text(
                                text = "No recent commands.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                state.consoleHistory.forEach { previous ->
                                    ExpressiveOutlinedButton(
                                        onClick = { command = previous },
                                        shape = M3ExpressiveTokens.CornerMedium,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = previous.take(80),
                                            fontFamily = FontFamily.Monospace,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val outputPane: @Composable () -> Unit = {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (layout.useTwoPane) 280.dp else 160.dp, max = 460.dp)
                    .tvFocusHighlight(M3ExpressiveTokens.CornerLargeIncreased, focusedScale = 1.01f)
                    .focusable(),
                shape = M3ExpressiveTokens.CornerLargeIncreased,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    SelectionContainer {
                        Text(
                            text = state.consoleOutput.ifEmpty { "No output" },
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (layout.useTwoPane) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) { controlsPane() }
                Column(Modifier.weight(1f)) { outputPane() }
            }
        } else {
            controlsPane()
            outputPane()
        }
    }
}
