package io.github.spike0en.artoptimizer.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.spike0en.artoptimizer.CompilerFilter
import io.github.spike0en.artoptimizer.ui.theme.LocalEmphasizedTypography
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTokens
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ExpressiveStatusPill(
    statusText: String,
    statusColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = M3ExpressiveTokens.CornerFull,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Box(
                Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Text(
                text = statusText,
                style = LocalEmphasizedTypography.current.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun CompilerFilterBadge(
    filter: String?,
    isInstalled: Boolean,
    isScanning: Boolean,
    modifier: Modifier = Modifier,
    targetFilter: CompilerFilter = CompilerFilter.SPEED,
) {
    val (badgeBg, badgeFg, label) = when {
        !isInstalled -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            "Not installed",
        )
        targetFilter.isSatisfiedBy(filter) -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            filter!!,
        )
        filter != null && filter.contains("profile") -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            filter,
        )
        filter != null -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            filter,
        )
        isScanning -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "Scanning",
        )
        else -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "Unverified",
        )
    }

    Surface(
        shape = M3ExpressiveTokens.CornerSmall,
        color = badgeBg,
        modifier = modifier,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = LocalEmphasizedTypography.current.labelSmallEmphasized,
            color = badgeFg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun ElapsedText(startedAt: Long, active: Boolean, modifier: Modifier = Modifier) {
    var seconds by remember(startedAt) { mutableIntStateOf(0) }
    LaunchedEffect(startedAt, active) {
        while (active) {
            seconds = ((System.currentTimeMillis() - startedAt) / 1_000).coerceAtLeast(0).toInt()
            delay(1_000)
        }
    }
    Surface(
        shape = M3ExpressiveTokens.CornerSmall,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier,
    ) {
        Text(
            text = "${seconds}s",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            softWrap = false,
            style = LocalEmphasizedTypography.current.labelSmallEmphasized,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun ExpressiveWavyProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    strokeWidth: Dp = 4.dp,
    amplitude: Dp = 3.dp,
    wavelength: Dp = 28.dp,
) {
    val target = progress().coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = target,
        animationSpec = M3ExpressiveTokens.spatialDefault(),
        label = "wavyProgress",
    )
    val infinite = rememberInfiniteTransition(label = "wavyPhase")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "waveOffset",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f) },
    ) {
        val w = size.width
        val cy = size.height / 2f
        val strokePx = strokeWidth.toPx()
        val ampPx = amplitude.toPx().coerceAtMost((size.height - strokePx) / 2f)
        val waveLenPx = wavelength.toPx().coerceAtLeast(8f)
        val gapPx = strokePx + 4.dp.toPx()
        val taperPx = 4.dp.toPx()
        val activeEnd = (w * animatedProgress).coerceIn(0f, w)
        val trackStart = (activeEnd + gapPx).coerceAtMost(w)

        if (w - trackStart > strokePx) {
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(trackStart, cy - strokePx / 2f),
                size = Size(w - trackStart, strokePx),
                cornerRadius = CornerRadius(strokePx / 2f, strokePx / 2f),
            )
        }

        if (activeEnd > strokePx * 0.5f) {
            val path = Path()
            val step = 1.dp.toPx().coerceAtLeast(1f)
            var x = 0f
            while (x <= activeEnd) {
                val endDist = activeEnd - x
                val env = if (endDist < taperPx) sin((endDist / taperPx) * (PI / 2f)).toFloat() else 1f
                val y = cy + sin((x / waveLenPx) * (2f * PI) - phase).toFloat() * ampPx * env
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += step
            }
            path.lineTo(activeEnd, cy)
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        drawCircle(
            color = color,
            radius = strokePx / 2f,
            center = Offset(w - strokePx / 2f, cy),
        )
    }
}

@Composable
fun ExpressiveWavyIndeterminateProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    strokeWidth: Dp = 4.dp,
    amplitude: Dp = 3.dp,
    wavelength: Dp = 28.dp,
) {
    val headEasing = remember { CubicBezierEasing(0.2f, 0f, 0.8f, 1f) }
    val tailEasing = remember { CubicBezierEasing(0.4f, 0f, 1f, 1f) }
    val infinite = rememberInfiniteTransition(label = "wavyIndeterminate")
    val cycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "waveCycle",
    )
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "waveIndeterminatePhase",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
    ) {
        val w = size.width
        val cy = size.height / 2f
        val strokePx = strokeWidth.toPx()
        val ampPx = amplitude.toPx().coerceAtMost((size.height - strokePx) / 2f)
        val waveLenPx = wavelength.toPx().coerceAtLeast(8f)
        val gapPx = strokePx + 4.dp.toPx()
        val taperPx = 4.dp.toPx()
        val corner = CornerRadius(strokePx / 2f, strokePx / 2f)

        val headFraction = headEasing.transform((cycle / 0.65f).coerceIn(0f, 1f))
        val tailFraction = tailEasing.transform(((cycle - 0.25f) / 0.70f).coerceIn(0f, 1f))
        val segStart = (tailFraction * w).coerceIn(0f, w)
        val segEnd = (headFraction * w).coerceIn(segStart, w)

        val leftTrackEnd = segStart - gapPx
        if (leftTrackEnd > strokePx) {
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, cy - strokePx / 2f),
                size = Size(leftTrackEnd, strokePx),
                cornerRadius = corner,
            )
        }

        val rightTrackStart = segEnd + gapPx
        if (w - rightTrackStart > strokePx) {
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(rightTrackStart, cy - strokePx / 2f),
                size = Size(w - rightTrackStart, strokePx),
                cornerRadius = corner,
            )
        }

        if (segEnd - segStart > strokePx * 0.5f) {
            val path = Path()
            val step = 1.dp.toPx().coerceAtLeast(1f)
            var x = segStart
            while (x <= segEnd) {
                val startDist = x - segStart
                val endDist = segEnd - x
                val edgeDist = minOf(startDist, endDist)
                val env = if (edgeDist < taperPx) sin((edgeDist / taperPx) * (PI / 2f)).toFloat() else 1f
                val y = cy + sin((x / waveLenPx) * (2f * PI) - phase).toFloat() * ampPx * env
                if (x == segStart) path.moveTo(x, y) else path.lineTo(x, y)
                x += step
            }
            path.lineTo(segEnd, cy)
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun ExpressiveLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    indicatorColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    val infinite = rememberInfiniteTransition(label = "loadingMorph")
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "morphRotate",
    )
    val morph by infinite.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "morphDepth",
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
    ) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(color = containerColor, radius = radius, center = center)

        val lobes = 7
        val baseRadius = radius * 0.54f
        val waveRadius = radius * morph
        val path = Path()
        val steps = 72
        rotate(degrees = rotation, pivot = center) {
            for (i in 0..steps) {
                val theta = (i.toFloat() / steps) * (2f * PI).toFloat()
                val r = baseRadius + sin(theta * lobes) * waveRadius * 0.5f
                val x = center.x + cos(theta) * r
                val y = center.y + sin(theta) * r
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path = path, color = indicatorColor)
        }
    }
}
