package io.github.spike0en.artoptimizer.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.spike0en.artoptimizer.ui.theme.LocalIsTv
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTokens

// Draws TV focus ring in drawWithContent so layout never shifts.
fun Modifier.tvFocusHighlight(
    shape: Shape = M3ExpressiveTokens.CornerFull,
    focusedScale: Float = 1.02f,
    onFocusState: ((Boolean) -> Unit)? = null,
): Modifier = composed {
    val isTv = LocalIsTv.current
    if (!isTv) return@composed this

    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "tvFocusScale",
    )
    val ringColor = MaterialTheme.colorScheme.primary

    this
        .onFocusChanged { state ->
            val nowFocused = state.isFocused
            isFocused = nowFocused
            onFocusState?.invoke(nowFocused)
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .zIndex(if (isFocused) 10f else 0f)
        .drawWithContent {
            drawContent()
            if (isFocused) {
                val strokePx = 2.5.dp.toPx()
                val outline = shape.createOutline(this.size, layoutDirection, this)
                drawOutline(outline = outline, color = ringColor, style = Stroke(width = strokePx))
            }
        }
}

@Composable
fun ExpressiveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = M3ExpressiveTokens.CornerFull,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val isTv = LocalIsTv.current
    val minHeight: Dp = if (isTv) 44.dp else 48.dp
    var isFocused by remember { mutableStateOf(false) }
    val containerColor by animateColorAsState(
        targetValue = if (isFocused && isTv) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = M3ExpressiveTokens.effectsFast(),
        label = "primaryBtnContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isFocused && isTv) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimary
        },
        animationSpec = M3ExpressiveTokens.effectsFast(),
        label = "primaryBtnContent",
    )

    Button(
        onClick = onClick,
        modifier = modifier
            .tvFocusHighlight(shape = shape, focusedScale = 1.02f) { isFocused = it }
            .defaultMinSize(minHeight = minHeight),
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun ExpressiveTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = M3ExpressiveTokens.CornerFull,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val isTv = LocalIsTv.current
    val minHeight: Dp = if (isTv) 44.dp else 48.dp
    var isFocused by remember { mutableStateOf(false) }

    FilledTonalButton(
        onClick = onClick,
        modifier = modifier
            .tvFocusHighlight(shape = shape, focusedScale = 1.02f) { isFocused = it }
            .defaultMinSize(minHeight = minHeight),
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (isFocused && isTv) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
            contentColor = if (isFocused && isTv) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
        ),
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun ExpressiveOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = M3ExpressiveTokens.CornerFull,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val isTv = LocalIsTv.current
    val minHeight: Dp = if (isTv) 44.dp else 48.dp
    var isFocused by remember { mutableStateOf(false) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val containerColor by animateColorAsState(
        targetValue = if (isFocused && isTv) primaryColor.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = M3ExpressiveTokens.effectsFast(),
        label = "outlinedBtnFill",
    )

    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .tvFocusHighlight(shape = shape, focusedScale = 1.02f) { isFocused = it }
            .defaultMinSize(minHeight = minHeight),
        enabled = enabled,
        shape = shape,
        border = BorderStroke(
            width = 1.dp,
            color = if (isFocused && isTv) Color.Transparent else MaterialTheme.colorScheme.outline,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
        ),
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun ExpressiveIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .tvFocusHighlight(shape = CircleShape, focusedScale = 1.08f)
            .size(48.dp),
        enabled = enabled,
        content = content,
    )
}

@Composable
fun ExpressiveFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val isTv = LocalIsTv.current
    var isFocused by remember { mutableStateOf(false) }
    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled && selected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            !enabled -> Color.Transparent
            isTv && isFocused && selected -> MaterialTheme.colorScheme.primaryContainer
            isTv && isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
            selected -> MaterialTheme.colorScheme.secondaryContainer
            else -> Color.Transparent
        },
        animationSpec = M3ExpressiveTokens.effectsFast(),
        label = "chipContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            isTv && isFocused && selected -> MaterialTheme.colorScheme.onPrimaryContainer
            isTv && isFocused -> MaterialTheme.colorScheme.onSurface
            selected -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = M3ExpressiveTokens.effectsFast(),
        label = "chipContent",
    )

    Surface(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .tvFocusHighlight(shape = M3ExpressiveTokens.CornerFull, focusedScale = 1.02f) { isFocused = it }
            .defaultMinSize(minHeight = if (isTv) 42.dp else 40.dp),
        shape = M3ExpressiveTokens.CornerFull,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (!selected && !(isTv && isFocused)) {
                MaterialTheme.colorScheme.outlineVariant
            } else {
                Color.Transparent
            },
        ),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            label()
        }
    }
}
