package io.github.spike0en.artoptimizer.ui.components

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import io.github.spike0en.artoptimizer.ui.theme.LocalEmphasizedTypography
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Golden amber border on TV remote focus without animating dimensions to prevent layout shifts.
@Composable
fun remoteFocusModifier(
    shape: Shape = M3ExpressiveTokens.CornerFull,
    minHeight: Dp = 48.dp,
): Modifier {
    var isFocused by remember { mutableStateOf(false) }

    return Modifier
        .onFocusChanged { isFocused = it.isFocused }
        .border(3.dp, if (isFocused) Color(0xFFFFD54F) else Color.Transparent, shape)
        .defaultMinSize(minHeight = minHeight)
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
    Button(
        onClick = onClick,
        modifier = modifier.then(remoteFocusModifier(shape)),
        enabled = enabled,
        shape = shape,
        contentPadding = contentPadding,
        content = content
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
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.then(remoteFocusModifier(shape)),
        enabled = enabled,
        shape = shape,
        contentPadding = contentPadding,
        content = content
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
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.then(remoteFocusModifier(shape)),
        enabled = enabled,
        shape = shape,
        contentPadding = contentPadding,
        content = content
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
            .then(remoteFocusModifier(M3ExpressiveTokens.CornerFull, minHeight = 44.dp))
            .size(44.dp),
        enabled = enabled,
        content = content
    )
}

@Composable
fun ExpressiveStatusPill(
    statusText: String,
    statusColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = M3ExpressiveTokens.CornerFull,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Text(
                text = statusText,
                style = LocalEmphasizedTypography.current.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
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
) {
    val (badgeBg, badgeFg, label) = when {
        !isInstalled -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            "Not installed"
        )
        filter == "speed" -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            "\u2713 speed (optimized)"
        )
        filter != null && filter.contains("profile") -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            "\u26A1 $filter"
        )
        filter != null -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            filter
        )
        isScanning -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "Scanning..."
        )
        else -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "unverified"
        )
    }

    Surface(
        shape = M3ExpressiveTokens.CornerSmall,
        color = badgeBg,
        modifier = modifier
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = LocalEmphasizedTypography.current.labelSmallEmphasized,
            color = badgeFg,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun ExpressiveNavBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    tabFocusRequesters: List<FocusRequester>,
    modifier: Modifier = Modifier,
) {
    val isTv = LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK ==
        Configuration.UI_MODE_TYPE_TELEVISION
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val tabs = listOf(
        Pair("Device", NavIconType.DEVICE),
        Pair("Apps", NavIconType.APPS),
        Pair("Diagnostics", NavIconType.DIAGNOSTICS),
        Pair("Console", NavIconType.CONSOLE)
    )

    Surface(
        shape = M3ExpressiveTokens.CornerLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, (label, iconType) ->
                val isSelected = index == selectedTab
                val containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                val contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

                Surface(
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onTabSelected(index)
                    },
                    shape = M3ExpressiveTokens.CornerLarge,
                    color = containerColor,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(tabFocusRequesters[index])
                        .then(remoteFocusModifier(M3ExpressiveTokens.CornerLarge, minHeight = if (isTv) 44.dp else 48.dp))
                ) {
                    if (isTv) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            ExpressiveNavIcon(
                                type = iconType,
                                tint = contentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = if (isSelected)
                                    LocalEmphasizedTypography.current.labelMediumEmphasized
                                else
                                    MaterialTheme.typography.labelMedium,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ExpressiveNavIcon(
                                type = iconType,
                                tint = contentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = label,
                                style = (if (isSelected)
                                    LocalEmphasizedTypography.current.labelSmallEmphasized
                                else
                                    MaterialTheme.typography.labelSmall).copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

enum class NavIconType { DEVICE, APPS, DIAGNOSTICS, CONSOLE }

@Composable
fun ExpressiveNavIcon(
    type: NavIconType,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()

        when (type) {
            NavIconType.DEVICE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(0f, 0f),
                    size = Size(w, h * 0.75f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = Stroke(width = stroke)
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.5f, h * 0.75f),
                    end = Offset(w * 0.5f, h),
                    strokeWidth = stroke
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.3f, h),
                    end = Offset(w * 0.7f, h),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
            NavIconType.APPS -> {
                val pad = w * 0.12f
                val boxSize = w * 0.38f
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(0f, 0f),
                    size = Size(boxSize, boxSize),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                    style = Stroke(width = stroke)
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(boxSize + pad, 0f),
                    size = Size(boxSize, boxSize),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                    style = Stroke(width = stroke)
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(0f, boxSize + pad),
                    size = Size(boxSize, boxSize),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                    style = Stroke(width = stroke)
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(boxSize + pad, boxSize + pad),
                    size = Size(boxSize, boxSize),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                    style = Stroke(width = stroke)
                )
            }
            NavIconType.DIAGNOSTICS -> {
                val path = Path().apply {
                    moveTo(0f, h * 0.6f)
                    lineTo(w * 0.3f, h * 0.6f)
                    lineTo(w * 0.45f, h * 0.15f)
                    lineTo(w * 0.65f, h * 0.9f)
                    lineTo(w * 0.78f, h * 0.6f)
                    lineTo(w, h * 0.6f)
                }
                drawPath(
                    path = path,
                    color = tint,
                    style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            NavIconType.CONSOLE -> {
                val path = Path().apply {
                    moveTo(w * 0.15f, h * 0.2f)
                    lineTo(w * 0.48f, h * 0.5f)
                    lineTo(w * 0.15f, h * 0.8f)
                }
                drawPath(
                    path = path,
                    color = tint,
                    style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.58f, h * 0.8f),
                    end = Offset(w * 0.9f, h * 0.8f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Theme toggle icon: smooth transition between glowing Sun and Crescent Moon.
 */
@Composable
fun ThemeToggleIcon(
    isDark: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) {
        val size = this.size.minDimension
        val center = Offset(size / 2f, size / 2f)
        if (isDark) {
            val r = size * 0.22f
            drawCircle(color = tint, radius = r, center = center)
            for (i in 0 until 8) {
                val angle = (i * Math.PI / 4.0).toFloat()
                val cos = kotlin.math.cos(angle)
                val sin = kotlin.math.sin(angle)
                val start = Offset(center.x + cos * size * 0.34f, center.y + sin * size * 0.34f)
                val end = Offset(center.x + cos * size * 0.46f, center.y + sin * size * 0.46f)
                drawLine(
                    color = tint,
                    start = start,
                    end = end,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        } else {
            val mainCircle = Path().apply {
                addOval(Rect(center = center, radius = size * 0.42f))
            }
            val cutCircle = Path().apply {
                addOval(Rect(center = Offset(center.x + size * 0.22f, center.y - size * 0.18f), radius = size * 0.36f))
            }
            val moon = Path().apply {
                op(mainCircle, cutCircle, PathOperation.Difference)
            }
            drawPath(moon, color = tint)
        }
    }
}

// Android TV uses an explicit modal dialog to avoid IME window resize lag.
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
) {
    val isTv = LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK ==
        Configuration.UI_MODE_TYPE_TELEVISION
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    if (!isTv) {
        val bringIntoViewRequester = remember { BringIntoViewRequester() }
        val coroutineScope = rememberCoroutineScope()

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier
                .fillMaxWidth()
                .bringIntoViewRequester(bringIntoViewRequester)
                .onFocusEvent { focusState ->
                    if (focusState.isFocused) {
                        coroutineScope.launch {
                            delay(200)
                            bringIntoViewRequester.bringIntoView()
                        }
                    }
                },
            label = { Text(label) },
            shape = M3ExpressiveTokens.CornerMedium,
            minLines = minLines,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                focusManager.clearFocus()
                keyboardController?.hide()
            })
        )
        return
    }

    var editing by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf(value) }
    val buttonFocus = remember { FocusRequester() }
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(editing) {
        if (editing) fieldFocus.requestFocus()
        else if (opened) buttonFocus.requestFocus()
    }

    ExpressiveOutlinedButton(
        onClick = { draft = value; opened = true; editing = true },
        modifier = modifier.focusRequester(buttonFocus),
        shape = M3ExpressiveTokens.CornerMedium
    ) {
        Text(
            text = if (value.isBlank()) "Edit $label" else "$label: $value",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    if (editing) {
        fun finish(save: Boolean) {
            if (save) onValueChange(draft)
            keyboard?.hide()
            editing = false
        }

        AlertDialog(
            onDismissRequest = { finish(false) },
            title = {
                Text(
                    text = label,
                    style = LocalEmphasizedTypography.current.titleLargeEmphasized
                )
            },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(fieldFocus),
                    label = { Text(label) },
                    shape = M3ExpressiveTokens.CornerMedium,
                    minLines = minLines,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { finish(true) })
                )
            },
            confirmButton = {
                ExpressiveButton(onClick = { finish(true) }) { Text("Done") }
            },
            dismissButton = {
                ExpressiveOutlinedButton(onClick = { finish(false) }) { Text("Cancel") }
            },
            shape = M3ExpressiveTokens.CornerExtraLarge
        )
    }
}

/**
 * High-contrast QR card with M3 Expressive optical roundness.
 */
@Composable
fun PairingQr(
    url: String,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(url) {
        val matrix = QRCodeWriter().encode(
            url,
            BarcodeFormat.QR_CODE,
            320,
            320,
            mapOf(EncodeHintType.MARGIN to 2)
        )
        Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).apply {
            val pixels = IntArray(matrix.width * matrix.height) { index ->
                if (matrix[index % matrix.width, index / matrix.width]) AndroidColor.BLACK else AndroidColor.WHITE
            }
            setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
        }.asImageBitmap()
    }

    Surface(
        shape = M3ExpressiveTokens.CornerLargeIncreased,
        color = Color.White,
        modifier = modifier.size(240.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = "QR code for pairing page",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(M3ExpressiveTokens.CornerSmall)
            )
        }
    }
}

// M3 Expressive Linear Progress Indicator with rounded capsule geometry and smooth spring response.
@Composable
fun ExpressiveWavyProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    strokeWidth: Dp = 6.dp,
    amplitude: Dp = 0.dp,
    wavelength: Dp = 0.dp,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f),
        label = "expressiveProgressSpring"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
    ) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val strokePx = strokeWidth.toPx()
        val cornerRadius = CornerRadius(strokePx / 2f, strokePx / 2f)

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, cy - strokePx / 2f),
            size = Size(w, strokePx),
            cornerRadius = cornerRadius
        )

        val activeWidth = (w * animatedProgress).coerceAtLeast(0f)
        if (activeWidth > 0f) {
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, cy - strokePx / 2f),
                size = Size(activeWidth, strokePx),
                cornerRadius = cornerRadius
            )
        }

        drawCircle(
            color = color,
            radius = strokePx / 2f,
            center = Offset(w - strokePx / 2f, cy)
        )
    }
}

// M3 Expressive Indeterminate Progress Indicator with smooth dual-phase easing.
@Composable
fun ExpressiveWavyIndeterminateProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    strokeWidth: Dp = 6.dp,
    amplitude: Dp = 0.dp,
    wavelength: Dp = 0.dp,
) {
    val transition = rememberInfiniteTransition(label = "expressiveIndeterminateLoop")
    val headProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "headProgress"
    )
    val tailProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, delayMillis = 180, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tailProgress"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
    ) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val strokePx = strokeWidth.toPx()
        val cornerRadius = CornerRadius(strokePx / 2f, strokePx / 2f)

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, cy - strokePx / 2f),
            size = Size(w, strokePx),
            cornerRadius = cornerRadius
        )

        val startX = (w * tailProgress).coerceIn(0f, w)
        val endX = (w * headProgress).coerceIn(0f, w)
        if (endX > startX) {
            drawRoundRect(
                color = color,
                topLeft = Offset(startX, cy - strokePx / 2f),
                size = Size(endX - startX, strokePx),
                cornerRadius = cornerRadius
            )
        }
    }
}
