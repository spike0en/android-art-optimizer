package io.github.spike0en.artoptimizer.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.spike0en.artoptimizer.ui.theme.LocalAdaptiveLayout
import io.github.spike0en.artoptimizer.ui.theme.LocalEmphasizedTypography
import io.github.spike0en.artoptimizer.ui.theme.LocalIsTv
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTokens
import kotlin.math.cos
import kotlin.math.sin

enum class NavIconType { DEVICE, APPS, DIAGNOSTICS, CONSOLE }

data class NavDestination(
    val index: Int,
    val label: String,
    val icon: NavIconType,
)

val AppDestinations = listOf(
    NavDestination(0, "Device", NavIconType.DEVICE),
    NavDestination(1, "Apps", NavIconType.APPS),
    NavDestination(2, "Diagnostics", NavIconType.DIAGNOSTICS),
    NavDestination(3, "Console", NavIconType.CONSOLE),
)

@Composable
fun ExpressiveNavigationRail(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    tabFocusRequesters: List<FocusRequester>,
    contentEntryRequester: FocusRequester,
    statusDotColor: Color,
    statusShortLabel: String,
    pendingCount: Int,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = LocalAdaptiveLayout.current
    val expanded = layout.expandRail
    val isTv = LocalIsTv.current
    val railWidth = if (expanded) 208.dp else 96.dp

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
                .width(railWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (expanded) 14.dp else 10.dp, vertical = if (expanded) 18.dp else 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(if (expanded) 12.dp else 6.dp),
                horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                if (expanded) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "ART Optimizer",
                            style = LocalEmphasizedTypography.current.titleLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        ExpressiveStatusPill(
                            statusText = statusShortLabel,
                            statusColor = statusDotColor,
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "ART",
                            style = LocalEmphasizedTypography.current.titleSmallEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                AppDestinations.forEach { dest ->
                    val isSelected = dest.index == selectedTab
                    var isFocused by remember { mutableStateOf(false) }
                    val containerColor by animateColorAsState(
                        targetValue = when {
                            isTv && isFocused && isSelected -> MaterialTheme.colorScheme.primaryContainer
                            isTv && isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            isSelected -> MaterialTheme.colorScheme.secondaryContainer
                            else -> Color.Transparent
                        },
                        animationSpec = M3ExpressiveTokens.effectsFast(),
                        label = "railContainer",
                    )
                    val contentColor by animateColorAsState(
                        targetValue = when {
                            isTv && isFocused && isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                            isTv && isFocused -> MaterialTheme.colorScheme.onSurface
                            isSelected -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = M3ExpressiveTokens.effectsFast(),
                        label = "railContent",
                    )

                    val itemModifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(tabFocusRequesters[dest.index])
                        .focusProperties {
                            if (isTv) right = contentEntryRequester
                        }
                        .tvFocusHighlight(
                            shape = M3ExpressiveTokens.CornerFull,
                            focusedScale = 1.03f,
                        ) { isFocused = it }
                        .defaultMinSize(minHeight = if (expanded) 48.dp else 56.dp)

                    Surface(
                        onClick = { onTabSelected(dest.index) },
                        shape = M3ExpressiveTokens.CornerFull,
                        color = containerColor,
                        modifier = itemModifier,
                    ) {
                        if (expanded) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ExpressiveNavIcon(
                                    type = dest.icon,
                                    tint = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else contentColor,
                                    filled = isSelected,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = dest.label,
                                    style = if (isSelected) {
                                        LocalEmphasizedTypography.current.labelLargeEmphasized
                                    } else {
                                        MaterialTheme.typography.labelLarge
                                    },
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (dest.index == 1 && pendingCount > 0) {
                                    Surface(
                                        shape = M3ExpressiveTokens.CornerFull,
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                    ) {
                                        Text(
                                            text = if (pendingCount > 99) "99+" else pendingCount.toString(),
                                            style = LocalEmphasizedTypography.current.labelSmallEmphasized,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (dest.index == 1 && pendingCount > 0) {
                                            Badge(
                                                modifier = Modifier.offset(x = 6.dp, y = (-4).dp),
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                            ) {
                                                Text(if (pendingCount > 99) "99+" else pendingCount.toString())
                                            }
                                        }
                                    },
                                ) {
                                    ExpressiveNavIcon(
                                        type = dest.icon,
                                        tint = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else contentColor,
                                        filled = isSelected,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Text(
                                    text = dest.label,
                                    style = if (isSelected) {
                                        LocalEmphasizedTypography.current.labelSmallEmphasized
                                    } else {
                                        MaterialTheme.typography.labelSmall
                                    },
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                onClick = onToggleTheme,
                shape = M3ExpressiveTokens.CornerFull,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusHighlight(shape = M3ExpressiveTokens.CornerFull, focusedScale = 1.03f)
                    .defaultMinSize(minHeight = 44.dp),
            ) {
                if (expanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ThemeToggleIcon(
                            isDark = isDark,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (isDark) "Light theme" else "Dark theme",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ThemeToggleIcon(
                            isDark = isDark,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExpressiveBottomNavBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    pendingCount: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppDestinations.forEach { dest ->
                val isSelected = dest.index == selectedTab
                val indicatorColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    animationSpec = M3ExpressiveTokens.effectsFast(),
                    label = "navBarIndicator",
                )
                val iconColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = M3ExpressiveTokens.effectsFast(),
                    label = "navBarIcon",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = M3ExpressiveTokens.effectsFast(),
                    label = "navBarLabel",
                )

                Surface(
                    onClick = { onTabSelected(dest.index) },
                    color = Color.Transparent,
                    shape = M3ExpressiveTokens.CornerLarge,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 56.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .background(indicatorColor, M3ExpressiveTokens.CornerFull)
                                .padding(horizontal = 18.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            BadgedBox(
                                badge = {
                                    if (dest.index == 1 && pendingCount > 0) {
                                        Badge(
                                            modifier = Modifier.offset(x = 6.dp, y = (-4).dp),
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        ) {
                                            Text(if (pendingCount > 99) "99+" else pendingCount.toString())
                                        }
                                    }
                                },
                            ) {
                                ExpressiveNavIcon(
                                    type = dest.icon,
                                    tint = iconColor,
                                    filled = isSelected,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Text(
                            text = dest.label,
                            style = if (isSelected) {
                                LocalEmphasizedTypography.current.labelSmallEmphasized
                            } else {
                                MaterialTheme.typography.labelSmall
                            },
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExpressiveNavIcon(
    type: NavIconType,
    tint: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val bodyStyle = if (filled) Fill else Stroke(width = stroke)

        when (type) {
            NavIconType.DEVICE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(0f, h * 0.05f),
                    size = Size(w, h * 0.68f),
                    cornerRadius = CornerRadius(2.5.dp.toPx()),
                    style = bodyStyle,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.5f, h * 0.73f),
                    end = Offset(w * 0.5f, h * 0.94f),
                    strokeWidth = stroke,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.28f, h * 0.94f),
                    end = Offset(w * 0.72f, h * 0.94f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            NavIconType.APPS -> {
                val pad = w * 0.14f
                val boxSize = (w - pad) / 2f
                val radius = CornerRadius(2.dp.toPx())
                drawRoundRect(tint, Offset(0f, 0f), Size(boxSize, boxSize), radius, style = bodyStyle)
                drawRoundRect(tint, Offset(boxSize + pad, 0f), Size(boxSize, boxSize), radius, style = bodyStyle)
                drawRoundRect(tint, Offset(0f, boxSize + pad), Size(boxSize, boxSize), radius, style = bodyStyle)
                drawRoundRect(tint, Offset(boxSize + pad, boxSize + pad), Size(boxSize, boxSize), radius, style = bodyStyle)
            }
            NavIconType.DIAGNOSTICS -> {
                val path = Path().apply {
                    moveTo(0f, h * 0.58f)
                    lineTo(w * 0.26f, h * 0.58f)
                    lineTo(w * 0.42f, h * 0.16f)
                    lineTo(w * 0.62f, h * 0.88f)
                    lineTo(w * 0.76f, h * 0.58f)
                    lineTo(w, h * 0.58f)
                }
                drawPath(
                    path = path,
                    color = tint,
                    style = Stroke(
                        width = if (filled) stroke * 1.45f else stroke,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
            NavIconType.CONSOLE -> {
                val promptStroke = if (filled) stroke * 1.45f else stroke
                val path = Path().apply {
                    moveTo(w * 0.14f, h * 0.22f)
                    lineTo(w * 0.48f, h * 0.5f)
                    lineTo(w * 0.14f, h * 0.78f)
                }
                drawPath(
                    path = path,
                    color = tint,
                    style = Stroke(width = promptStroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.56f, h * 0.78f),
                    end = Offset(w * 0.9f, h * 0.78f),
                    strokeWidth = promptStroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
fun ThemeToggleIcon(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val dim = this.size.minDimension
        val center = Offset(dim / 2f, dim / 2f)
        if (isDark) {
            drawCircle(color = tint, radius = dim * 0.22f, center = center)
            for (i in 0 until 8) {
                val angle = (i * Math.PI / 4.0).toFloat()
                val c = cos(angle)
                val s = sin(angle)
                drawLine(
                    color = tint,
                    start = Offset(center.x + c * dim * 0.34f, center.y + s * dim * 0.34f),
                    end = Offset(center.x + c * dim * 0.46f, center.y + s * dim * 0.46f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        } else {
            val mainCircle = Path().apply { addOval(Rect(center = center, radius = dim * 0.42f)) }
            val cutCircle = Path().apply {
                addOval(Rect(center = Offset(center.x + dim * 0.2f, center.y - dim * 0.18f), radius = dim * 0.35f))
            }
            val moon = Path().apply { op(mainCircle, cutCircle, PathOperation.Difference) }
            drawPath(moon, color = tint)
        }
    }
}
